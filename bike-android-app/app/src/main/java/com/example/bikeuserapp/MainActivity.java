package com.example.bikeuserapp;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.ui.BottomNav;
import com.example.bikeuserapp.ui.CampusAuthActivity;
import com.example.bikeuserapp.ui.LoginActivity;
import com.example.bikeuserapp.ui.RideActivity;
import com.example.bikeuserapp.ui.ScanActivity;
import com.example.bikeuserapp.ui.StationDetailActivity;
import com.example.bikeuserapp.ui.StationAdapter;
import com.example.bikeuserapp.ui.UnlockActivity;
import com.example.bikeuserapp.ui.WalletActivity;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.BikeInfo;
import com.example.bikeuserapp.util.LocationUtil;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.StationInfo;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 首页（地图）：地图打点 + 搜索 + 附近车辆面板 + 站点列表 + 扫码主按钮 + 骑行悬浮条
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQ_LOCATION = 2001;

    private WebView webMap;
    private EditText etSearch;
    private LinearLayout bikesContainer;
    private LinearLayout cardRiding;
    private HorizontalScrollView bikesPanel;
    private ListView lvStations;
    private TextView tabBikes;
    private TextView tabStations;
    private TextView tvStationCount;
    private TextView tvPanelEmpty;
    private TextView tvRidingStatus;

    private StationAdapter stationAdapter;

    private final List<StationInfo> stations = new ArrayList<>();
    private final List<StationInfo> filteredStations = new ArrayList<>();
    private final List<BikeInfo> bikes = new ArrayList<>();
    private final List<BikeInfo> filteredBikes = new ArrayList<>();
    private final List<String> pendingJs = new ArrayList<>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ridingTicker;

    private double myLng = 108.2913;
    private double myLat = 22.8437;
    private boolean hasLocation;
    private StationInfo pendingNavStation;
    private boolean webReady;
    private boolean showBikes = true;
    private boolean showBikeTab = true;
    private String keyword = "";

    private long ridingOrderId;
    private long ridingStartMs;

    private final androidx.activity.result.ActivityResultLauncher<Intent> scanLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                            return;
                        }
                        String number = result.getData().getStringExtra("bikeNumber");
                        if (number != null && !number.isEmpty()) {
                            openUnlock(number, 0, 0, UnlockActivity.UNLOCK_SCAN);
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        if (!Session.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        if (!Session.isCampusVerified()) {
            routeToCampusAuth();
            return;
        }
        setContentView(R.layout.activity_main);

        webMap = findViewById(R.id.web_map);
        etSearch = findViewById(R.id.et_search);
        bikesContainer = findViewById(R.id.bikes_container);
        cardRiding = findViewById(R.id.card_riding);
        bikesPanel = findViewById(R.id.bikes_panel);
        lvStations = findViewById(R.id.lv_stations);
        tabBikes = findViewById(R.id.tab_bikes);
        tabStations = findViewById(R.id.tab_stations);
        tvStationCount = findViewById(R.id.tv_station_count);
        tvPanelEmpty = findViewById(R.id.tv_panel_empty);
        tvRidingStatus = findViewById(R.id.tv_riding_status);

        BottomNav.bind(this, BottomNav.TAB_HOME);

        stationAdapter = new StationAdapter(this, filteredStations, new StationAdapter.Listener() {
            @Override
            public void onClick(StationInfo station) {
                openStation(station);
            }

            @Override
            public void onNavigate(StationInfo station) {
                planRouteToStation(station);
            }
        });
        lvStations.setAdapter(stationAdapter);
        lvStations.setOnItemClickListener((parent, view, position, id) -> {
            if (position < filteredStations.size()) {
                openStation(filteredStations.get(position));
            }
        });

        setupWebView();
        bindActions();
        showTab(true);
    }

    private void bindActions() {
        tabBikes.setOnClickListener(v -> showTab(true));
        tabStations.setOnClickListener(v -> showTab(false));

        findViewById(R.id.btn_scan).setOnClickListener(v ->
                scanLauncher.launch(new Intent(this, ScanActivity.class)));

        findViewById(R.id.iv_scan_in_search).setOnClickListener(v ->
                scanLauncher.launch(new Intent(this, ScanActivity.class)));

        ImageView btnLayers = findViewById(R.id.btn_layers);
        btnLayers.setOnClickListener(v -> {
            showBikes = !showBikes;
            runJs("setShowBikes(" + showBikes + ")");
            toast(showBikes ? "已显示车辆标记" : "已隐藏车辆标记");
        });

        findViewById(R.id.btn_refresh).setOnClickListener(v -> {
            loadStations();
            loadBikes();
            toast("正在刷新车辆状态…");
        });

        findViewById(R.id.btn_locate).setOnClickListener(v -> {
            runJs("clearRoute()");
            locate();
            if (hasLocation) {
                runJs("center(" + myLng + "," + myLat + ",17)");
                runJs("setRider(" + myLng + "," + myLat + ")");
            }
        });

        findViewById(R.id.iv_message).setOnClickListener(v ->
                toast("暂无新消息，报修进度可在「我的报修」查看"));

        cardRiding.setOnClickListener(v -> {
            if (ridingOrderId > 0) {
                Intent intent = new Intent(this, RideActivity.class);
                intent.putExtra("orderId", ridingOrderId);
                startActivity(intent);
            }
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                keyword = s == null ? "" : s.toString().trim().toLowerCase(Locale.CHINA);
                refreshBikes();
                refreshStations();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void setupWebView() {
        WebSettings settings = webMap.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        webMap.setBackgroundColor(ContextCompat.getColor(this, android.R.color.transparent));
        webMap.addJavascriptInterface(new Bridge(), "AndroidBridge");
        webMap.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                webReady = true;
                view.evaluateJavascript("initMap('" + getString(R.string.amap_js_key) + "','"
                        + getString(R.string.amap_js_secret) + "'," + myLng + "," + myLat + ")", null);
                pushStationsToMap();
                pushBikesToMap();
                if (hasLocation) {
                    view.evaluateJavascript("setRider(" + myLng + "," + myLat + ")", null);
                    view.evaluateJavascript("center(" + myLng + "," + myLat + ",16)", null);
                }
                for (String js : pendingJs) {
                    view.evaluateJavascript(js, null);
                }
                pendingJs.clear();
            }
        });
        webMap.loadUrl("file:///android_asset/map.html");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Session.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        if (!Session.isCampusVerified()) {
            routeToCampusAuth();
            return;
        }
        loadProfile();
        loadStations();
        loadBikes();
        locate();
        loadRiding();
    }

    @Override
    protected void onPause() {
        stopRidingTicker();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopRidingTicker();
        if (webMap != null) {
            webMap.removeJavascriptInterface("AndroidBridge");
            webMap.destroy();
        }
        super.onDestroy();
    }

    /** 所有角色都按服务端校园身份状态守卫个人用车 */
    private void loadProfile() {
        Api.get("/api/users/profile", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    return;
                }
                Session.applyProfile(data);
                if (!Session.isCampusVerified()) {
                    routeToCampusAuth();
                }
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(MainActivity.this);
                }
            }
        });
    }

    private void routeToCampusAuth() {
        startActivity(new Intent(this, CampusAuthActivity.class));
        finish();
    }

    private void loadStations() {
        Api.get("/api/stations/all", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONArray data = res.optJSONArray("data");
                if (data == null) {
                    return;
                }
                stations.clear();
                for (int i = 0; i < data.length(); i++) {
                    StationInfo info = StationInfo.from(data.optJSONObject(i));
                    if (info.id > 0) {
                        stations.add(info);
                    }
                }
                applyDistanceToStations();
                refreshStations();
                pushStationsToMap();
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(MainActivity.this);
                    return;
                }
                toast(message);
            }
        });
    }

    private void loadBikes() {
        Api.get("/api/bikes?pageNum=1&pageSize=200&status=1", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                if (records == null) {
                    return;
                }
                bikes.clear();
                for (int i = 0; i < records.length(); i++) {
                    BikeInfo info = BikeInfo.from(records.optJSONObject(i));
                    if (info.id > 0 && info.validCoordinate()) {
                        bikes.add(info);
                    }
                }
                applyDistanceToBikes();
                refreshBikes();
                pushBikesToMap();
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(MainActivity.this);
                    return;
                }
                toast(message);
            }
        });
    }

    private void locate() {
        if (!LocationUtil.hasPermission(this)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            return;
        }
        LocationUtil.locate(this, new LocationUtil.Callback() {
            @Override
            public void onLocated(double lng, double lat, boolean injected) {
                myLng = lng;
                myLat = lat;
                hasLocation = true;
                applyDistanceToStations();
                applyDistanceToBikes();
                refreshStations();
                refreshBikes();
                runJs("setRider(" + lng + "," + lat + ")");
                runJs("center(" + lng + "," + lat + ",16)");
                if (pendingNavStation != null) {
                    StationInfo target = pendingNavStation;
                    pendingNavStation = null;
                    runJs("planRoute(" + myLng + "," + myLat + "," + target.lng + "," + target.lat + ")");
                }
            }

            @Override
            public void onFailed(String msg) {
                hasLocation = false;
                if (!stations.isEmpty()) {
                    StationInfo first = stations.get(0);
                    if (first.validCoordinate()) {
                        runJs("center(" + first.lng + "," + first.lat + ",15)");
                    }
                }
                toast(msg + "，站点距离和路线暂不可用");
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                locate();
            } else {
                toast("未授予定位权限，将按站点数据展示距离");
            }
        }
    }

    private void applyDistanceToStations() {
        if (!hasLocation) {
            return;
        }
        for (StationInfo station : stations) {
            station.distance = station.distanceTo(myLng, myLat);
        }
        Collections.sort(stations, Comparator.comparingDouble(s -> s.distance));
    }

    private void applyDistanceToBikes() {
        if (!hasLocation) {
            return;
        }
        for (BikeInfo bike : bikes) {
            bike.distance = bike.distanceTo(myLng, myLat);
        }
        Collections.sort(bikes, Comparator.comparingDouble(b -> b.distance));
    }

    private void refreshStations() {
        filteredStations.clear();
        for (StationInfo station : stations) {
            if (keyword.isEmpty()
                    || station.name.toLowerCase(Locale.CHINA).contains(keyword)
                    || station.area.toLowerCase(Locale.CHINA).contains(keyword)) {
                filteredStations.add(station);
            }
        }
        stationAdapter.notifyDataSetChanged();

        if (showBikeTab) {
            return;
        }
        tvStationCount.setText(filteredStations.size() + " 个站点");
        tvPanelEmpty.setText(keyword.isEmpty() ? "附近暂无站点" : "没有匹配的站点");
        tvPanelEmpty.setVisibility(filteredStations.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refreshBikes() {
        filteredBikes.clear();
        for (BikeInfo bike : bikes) {
            if (keyword.isEmpty() || bike.number.toLowerCase(Locale.CHINA).contains(keyword)) {
                filteredBikes.add(bike);
            }
        }
        if (showBikeTab) {
            tvStationCount.setText(filteredBikes.size() + " 辆可用");
            tvPanelEmpty.setText(keyword.isEmpty() ? "附近暂无可用车辆" : "没有匹配的车辆编号");
            tvPanelEmpty.setVisibility(filteredBikes.isEmpty() ? View.VISIBLE : View.GONE);
        }
        rebuildBikeCards();
    }

    private void rebuildBikeCards() {
        bikesContainer.removeAllViews();
        int max = Math.min(filteredBikes.size(), 20);
        for (int i = 0; i < max; i++) {
            BikeInfo bike = filteredBikes.get(i);
            View card = LayoutInflater.from(this).inflate(R.layout.item_bike, bikesContainer, false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(158),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginEnd(dp(8));
            card.setLayoutParams(params);

            TextView number = card.findViewById(R.id.tv_bike_number);
            TextView distance = card.findViewById(R.id.tv_bike_distance);
            TextView battery = card.findViewById(R.id.tv_bike_battery);
            TextView walk = card.findViewById(R.id.tv_bike_walk);

            number.setText(bike.number.isEmpty() ? "车辆 #" + bike.id : bike.number);
            distance.setText(hasLocation ? "距离 " + TimeUtil.distance(bike.distance) : "距离 --");
            battery.setText("电量 " + bike.battery + "%");
            battery.setTextColor(ContextCompat.getColor(this,
                    bike.level() == 1 ? R.color.warning : R.color.primary_dark));
            if (hasLocation) {
                int minutes = Math.max(1, (int) Math.ceil(bike.distance / 80.0));
                walk.setText("步行约 " + minutes + " 分钟");
            } else {
                walk.setText("位置未知");
            }

            card.setOnClickListener(v -> openUnlock(bike.number, bike.id, bike.stationId, UnlockActivity.UNLOCK_MANUAL));
            bikesContainer.addView(card);
        }
    }

    private void showTab(boolean bikeTab) {
        showBikeTab = bikeTab;
        bikesPanel.setVisibility(bikeTab ? View.VISIBLE : View.GONE);
        lvStations.setVisibility(bikeTab ? View.GONE : View.VISIBLE);

        tabBikes.setBackgroundResource(bikeTab ? R.drawable.bg_chip_primary : 0);
        tabStations.setBackgroundResource(bikeTab ? 0 : R.drawable.bg_chip_primary);
        tabBikes.setTextColor(getColor(bikeTab ? R.color.primary_dark : R.color.text_hint));
        tabStations.setTextColor(getColor(bikeTab ? R.color.text_hint : R.color.primary_dark));
        tabBikes.setTypeface(null, bikeTab ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        tabStations.setTypeface(null, bikeTab ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);

        if (bikeTab) {
            refreshBikes();
        } else {
            refreshStations();
        }
    }

    private void loadRiding() {
        Api.get("/api/orders?pageNum=1&pageSize=1&status=0", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                if (records == null || records.length() == 0) {
                    ridingOrderId = 0;
                    ridingStartMs = 0;
                    cardRiding.setVisibility(View.GONE);
                    stopRidingTicker();
                    return;
                }
                JSONObject order = records.optJSONObject(0);
                if (order == null) {
                    return;
                }
                ridingOrderId = order.optLong("id", 0);
                ridingStartMs = TimeUtil.parse(order.optString("startTime", ""));
                cardRiding.setVisibility(ridingOrderId > 0 ? View.VISIBLE : View.GONE);
                if (ridingOrderId > 0) {
                    startRidingTicker();
                }
            }

            @Override
            public void onFail(String message, int code) {
                cardRiding.setVisibility(View.GONE);
            }
        });
    }

    private void startRidingTicker() {
        stopRidingTicker();
        ridingTicker = new Runnable() {
            @Override
            public void run() {
                if (ridingStartMs > 0) {
                    long elapsed = Math.max(0, System.currentTimeMillis() - ridingStartMs);
                    tvRidingStatus.setText("骑行中 · " + TimeUtil.clock(elapsed));
                }
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(ridingTicker);
    }

    private void stopRidingTicker() {
        if (ridingTicker != null) {
            handler.removeCallbacks(ridingTicker);
            ridingTicker = null;
        }
    }

    private void planRouteToStation(StationInfo station) {
        if (hasLocation) {
            runJs("planRoute(" + myLng + "," + myLat + "," + station.lng + "," + station.lat + ")");
            toast("正在规划到「" + station.name + "」的路线…");
        } else {
            pendingNavStation = station;
            toast("正在定位，定位后自动规划路线…");
            locate();
        }
    }

    private void openStation(StationInfo station) {
        Intent intent = new Intent(this, StationDetailActivity.class);
        intent.putExtra("stationId", station.id);
        intent.putExtra("name", station.name);
        intent.putExtra("area", station.area);
        intent.putExtra("lng", station.lng);
        intent.putExtra("lat", station.lat);
        intent.putExtra("current", station.current);
        intent.putExtra("capacity", station.capacity);
        startActivity(intent);
    }

    private void openUnlock(String bikeNumber, long bikeId, long stationId, int unlockType) {
        if (!Session.isCampusVerified()) {
            routeToCampusAuth();
            return;
        }
        // 开锁前确认：展示车辆编号、计费规则与当前余额，用户确认后才真正开锁
        Api.get("/api/pricing/rules", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject rule = res.optJSONObject("data");
                if (rule == null) {
                    doStartUnlock(bikeNumber, bikeId, stationId, unlockType);
                    return;
                }
                Api.get("/api/users/profile", new Api.Resp() {
                    @Override
                    public void onOk(JSONObject res2, String msg2) {
                        JSONObject profile = res2.optJSONObject("data");
                        if (profile == null) {
                            showUnlockConfirm(bikeNumber, bikeId, stationId, unlockType, rule, 0);
                            return;
                        }
                        Session.applyProfile(profile);
                        if (!Session.isCampusVerified()) {
                            routeToCampusAuth();
                            return;
                        }
                        double balance = profile.optDouble("balance", 0);
                        showUnlockConfirm(bikeNumber, bikeId, stationId, unlockType, rule, balance);
                    }

                    @Override
                    public void onFail(String msg2, int code) {
                        if (code == 401) {
                            Session.logout(MainActivity.this);
                            return;
                        }
                        showUnlockConfirm(bikeNumber, bikeId, stationId, unlockType, rule, 0);
                    }
                });
            }

            @Override
            public void onFail(String msg, int code) {
                // 计费规则加载失败时直接开锁，避免阻断正常用车
                doStartUnlock(bikeNumber, bikeId, stationId, unlockType);
            }
        });
    }

    private void showUnlockConfirm(String bikeNumber, long bikeId, long stationId, int unlockType,
                                   JSONObject rule, double balance) {
        String display = bikeNumber == null || bikeNumber.isEmpty() ? "车辆 #" + bikeId : bikeNumber;
        double basePrice = rule.optDouble("basePrice", 0);
        double dispatchFee = rule.optDouble("dispatchFee", 0);
        String ruleText = rule.optString("ruleText", "");

        StringBuilder sb = new StringBuilder();
        sb.append("车辆 ").append(display);
        if (!ruleText.isEmpty()) {
            sb.append("\n计费：").append(ruleText);
        }
        if (dispatchFee > 0) {
            sb.append("\n禁停区还车另收调度费 ").append(TimeUtil.money(dispatchFee)).append(" 元");
        }
        sb.append("\n当前余额 ¥").append(TimeUtil.money(balance));

        boolean enough = balance >= basePrice;
        new AlertDialog.Builder(this)
                .setTitle(enough ? "确认开锁" : "余额不足")
                .setMessage(sb.toString())
                .setPositiveButton(enough ? "确认开锁" : "去充值", (dialog, which) -> {
                    if (enough) {
                        doStartUnlock(bikeNumber, bikeId, stationId, unlockType);
                    } else {
                        startActivity(new Intent(this, WalletActivity.class));
                    }
                })
                .setNegativeButton("再想想", null)
                .show();
    }

    private void doStartUnlock(String bikeNumber, long bikeId, long stationId, int unlockType) {
        Intent intent = new Intent(this, UnlockActivity.class);
        intent.putExtra("bikeNumber", bikeNumber);
        intent.putExtra("bikeId", bikeId);
        intent.putExtra("stationId", stationId);
        intent.putExtra("unlockType", unlockType);
        startActivity(intent);
    }

    private void pushStationsToMap() {
        JSONArray array = new JSONArray();
        for (StationInfo station : stations) {
            if (!station.validCoordinate()) {
                continue;
            }
            JSONObject json = new JSONObject();
            try {
                json.put("id", station.id);
                json.put("name", station.name);
                json.put("lng", station.lng);
                json.put("lat", station.lat);
                json.put("currentCount", station.current);
                json.put("capacity", station.capacity);
            } catch (Exception ignored) {
            }
            array.put(json);
        }
        runJs("setStations(" + array + ")");
    }

    private void pushBikesToMap() {
        JSONArray array = new JSONArray();
        for (BikeInfo bike : bikes) {
            if (!bike.validCoordinate()) {
                continue;
            }
            JSONObject json = new JSONObject();
            try {
                json.put("id", bike.id);
                json.put("number", bike.number);
                json.put("lng", bike.lng);
                json.put("lat", bike.lat);
                json.put("stationId", bike.stationId);
                json.put("color", bike.htmlColor());
            } catch (Exception ignored) {
            }
            array.put(json);
        }
        runJs("setBikes(" + array + ")");
    }

    private void runJs(String js) {
        if (webMap == null) {
            return;
        }
        if (webReady) {
            webMap.evaluateJavascript(js, null);
        } else {
            pendingJs.add(js);
            if (pendingJs.size() > 60) {
                pendingJs.remove(0);
            }
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    /** WebView 地图标记点击回调 */
    private class Bridge {
        @JavascriptInterface
        public void openStation(String id) {
            runOnUiThread(() -> {
                long stationId = parseLong(id);
                for (StationInfo station : stations) {
                    if (station.id == stationId) {
                        MainActivity.this.openStation(station);
                        return;
                    }
                }
            });
        }

        @JavascriptInterface
        public void openBike(String number, String id, String stationId) {
            runOnUiThread(() -> {
                if (number == null || number.isEmpty()) {
                    return;
                }
                openUnlock(number, parseLong(id), parseLong(stationId), UnlockActivity.UNLOCK_MANUAL);
            });
        }

        @JavascriptInterface
        public void onRouteResult(boolean ok, int distanceMeters, int durationSeconds, String mode, String message) {
            runOnUiThread(() -> {
                if (ok) {
                    int minutes = Math.max(1, (int) Math.ceil(durationSeconds / 60.0));
                    String modeText = (mode == null || mode.isEmpty()) ? "" : mode;
                    toast("已规划" + modeText + "路线：" + TimeUtil.distance(distanceMeters)
                            + " · 约 " + minutes + " 分钟");
                } else {
                    toast((message == null || message.isEmpty()) ? "路线规划失败" : message);
                }
            });
        }
    }

    private long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return 0;
        }
    }
}

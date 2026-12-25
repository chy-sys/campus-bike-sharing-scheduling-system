package com.example.bikeuserapp.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.BikeInfo;
import com.example.bikeuserapp.util.LocationUtil;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.StationInfo;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 站点详情：余量、容量、距离、导航入口，以及站点内可用车辆
 */
public class StationDetailActivity extends AppCompatActivity {

    private long stationId;
    private StationInfo station = new StationInfo();
    private boolean hasLocation;
    private double myLng;
    private double myLat;
    private WebView webMap;
    private boolean webReady;
    private final List<String> pendingJs = new ArrayList<>();
    private static final int REQ_LOCATION = 2002;

    private TextView tvName;
    private TextView tvArea;
    private TextView tvTag;
    private TextView tvRemain;
    private TextView tvDistance;
    private ProgressBar progress;
    private ListView lvBikes;
    private TextView tvBikesEmpty;
    private BikeAdapter bikeAdapter;

    private final List<BikeInfo> bikes = new ArrayList<>();

    private final androidx.activity.result.ActivityResultLauncher<Intent> scanLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            String number = result.getData().getStringExtra("bikeNumber");
                            if (number != null && !number.isEmpty()) {
                                Intent intent = new Intent(this, UnlockActivity.class);
                                intent.putExtra("bikeNumber", number);
                                intent.putExtra("stationId", stationId);
                                intent.putExtra("unlockType", UnlockActivity.UNLOCK_SCAN);
                                startActivity(intent);
                            }
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_station_detail);

        stationId = getIntent().getLongExtra("stationId", 0);
        station.id = stationId;
        station.name = getIntent().getStringExtra("name");
        station.area = getIntent().getStringExtra("area");
        station.lng = getIntent().getDoubleExtra("lng", 0);
        station.lat = getIntent().getDoubleExtra("lat", 0);
        station.current = getIntent().getIntExtra("current", 0);
        station.capacity = getIntent().getIntExtra("capacity", 0);

        tvName = findViewById(R.id.tv_station_name);
        tvArea = findViewById(R.id.tv_station_area);
        tvTag = findViewById(R.id.tv_station_tag);
        tvRemain = findViewById(R.id.tv_station_remain);
        tvDistance = findViewById(R.id.tv_station_distance);
        progress = findViewById(R.id.pb_station_detail);
        lvBikes = findViewById(R.id.lv_station_bikes);
        tvBikesEmpty = findViewById(R.id.tv_station_bikes_empty);

        bikeAdapter = new BikeAdapter();
        lvBikes.setAdapter(bikeAdapter);
        lvBikes.setOnItemClickListener((parent, view, position, id) -> {
            if (position < bikes.size()) {
                openUnlock(bikes.get(position));
            }
        });

        webMap = findViewById(R.id.web_map);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_nav).setOnClickListener(v -> planRoute());
        findViewById(R.id.btn_scan_station).setOnClickListener(v ->
                scanLauncher.launch(new Intent(this, ScanActivity.class)));

        setupMap();
        bindStation();
        locate();
        loadStation();
        loadBikes();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadStation();
        loadBikes();
    }

    private void bindStation() {
        tvName.setText(station.name == null ? "站点" : station.name);
        tvArea.setText(station.area == null ? "" : station.area);
        tvTag.setText(station.levelText());
        int colorRes = station.level() == 2 ? R.color.danger
                : station.level() == 1 ? R.color.warning : R.color.primary_dark;
        int bgRes = station.level() == 2 ? R.drawable.bg_tag_red
                : station.level() == 1 ? R.drawable.bg_tag_orange : R.drawable.bg_tag_green;
        tvTag.setTextColor(ContextCompat.getColor(this, colorRes));
        tvTag.setBackgroundResource(bgRes);

        progress.setProgress(station.percent());
        progress.setProgressTintList(ColorStateList.valueOf(
                ContextCompat.getColor(this, station.level() == 2 ? R.color.danger
                        : station.level() == 1 ? R.color.warning : R.color.primary)));
        tvRemain.setText("已停 " + station.current + " 辆 / 容量 " + station.capacity
                + " 辆 · 剩余 " + station.remaining() + " 个车位");
        tvDistance.setText(hasLocation ? "距离你 " + TimeUtil.distance(station.distance) : "距离待定位");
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
                hasLocation = true;
                myLng = lng;
                myLat = lat;
                station.distance = station.distanceTo(lng, lat);
                bindStation();
                loadBikes();
                runJs("setRider(" + lng + "," + lat + ")");
                runJs("planRoute(" + lng + "," + lat + "," + station.lng + "," + station.lat + ")");
            }

            @Override
            public void onFailed(String msg) {
                hasLocation = false;
                bindStation();
                toast(msg + "，暂时无法规划路线");
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_LOCATION) {
            return;
        }
        for (int result : grantResults) {
            if (result == PackageManager.PERMISSION_GRANTED) {
                locate();
                return;
            }
        }
        toast("未授予定位权限，无法显示距离和规划路线");
    }

    private void loadStation() {
        Api.get("/api/stations/" + stationId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    station = StationInfo.from(data);
                    if (hasLocation) {
                        station.distance = station.distanceTo(myLng, myLat);
                    }
                    bindStation();
                }
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(StationDetailActivity.this);
                }
            }
        });
    }

    private void loadBikes() {
        Api.get("/api/bikes?pageNum=1&pageSize=100&status=1&stationId=" + stationId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                bikes.clear();
                if (records != null) {
                    for (int i = 0; i < records.length(); i++) {
                        BikeInfo bike = BikeInfo.from(records.optJSONObject(i));
                        if (hasLocation) {
                            bike.distance = bike.distanceTo(myLng, myLat);
                        }
                        bikes.add(bike);
                    }
                }
                bikeAdapter.notifyDataSetChanged();
                tvBikesEmpty.setVisibility(bikes.isEmpty() ? View.VISIBLE : View.GONE);
                lvBikes.setVisibility(bikes.isEmpty() ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void setupMap() {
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
                        + getString(R.string.amap_js_secret) + "',"
                        + station.lng + "," + station.lat + ")", null);
                for (String js : pendingJs) {
                    view.evaluateJavascript(js, null);
                }
                pendingJs.clear();
                if (hasLocation) {
                    view.evaluateJavascript("setRider(" + myLng + "," + myLat + ")", null);
                    view.evaluateJavascript("planRoute(" + myLng + "," + myLat + ","
                            + station.lng + "," + station.lat + ")", null);
                }
            }
        });
        webMap.loadUrl("file:///android_asset/map.html");
    }

    private void planRoute() {
        if (station.lng == 0 || station.lat == 0) {
            toast("站点位置未知，无法规划路线");
            return;
        }
        if (hasLocation) {
            runJs("planRoute(" + myLng + "," + myLat + "," + station.lng + "," + station.lat + ")");
            toast("正在规划到「" + station.name + "」的路线…");
        } else {
            toast("正在定位，定位后自动规划路线…");
            locate();
        }
    }

    private void runJs(String js) {
        if (webMap == null) {
            return;
        }
        if (webReady) {
            webMap.evaluateJavascript(js, null);
        } else {
            pendingJs.add(js);
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    /** WebView 地图回调 */
    private class Bridge {
        @JavascriptInterface
        public void openStation(String id) {
        }

        @JavascriptInterface
        public void openBike(String number, String id, String stationId) {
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

    @Override
    protected void onDestroy() {
        if (webMap != null) {
            webMap.removeJavascriptInterface("AndroidBridge");
            webMap.destroy();
        }
        super.onDestroy();
    }

    private void openUnlock(BikeInfo bike) {
        Intent intent = new Intent(this, UnlockActivity.class);
        intent.putExtra("bikeNumber", bike.number);
        intent.putExtra("bikeId", bike.id);
        intent.putExtra("stationId", stationId);
        intent.putExtra("unlockType", UnlockActivity.UNLOCK_MANUAL);
        startActivity(intent);
    }

    private class BikeAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return bikes.size();
        }

        @Override
        public Object getItem(int position) {
            return bikes.get(position);
        }

        @Override
        public long getItemId(int position) {
            return bikes.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = getLayoutInflater().inflate(R.layout.item_bike, parent, false);
            }
            BikeInfo bike = bikes.get(position);
            TextView number = view.findViewById(R.id.tv_bike_number);
            TextView distance = view.findViewById(R.id.tv_bike_distance);
            TextView battery = view.findViewById(R.id.tv_bike_battery);
            TextView walk = view.findViewById(R.id.tv_bike_walk);

            number.setText(bike.number);
            distance.setText(hasLocation ? "距离 " + TimeUtil.distance(bike.distance) : "本站可用");
            battery.setText("电量 " + bike.battery + "%");
            battery.setTextColor(ContextCompat.getColor(StationDetailActivity.this,
                    bike.level() == 1 ? R.color.warning : R.color.primary_dark));
            walk.setText(bike.stateText());
            return view;
        }
    }
}

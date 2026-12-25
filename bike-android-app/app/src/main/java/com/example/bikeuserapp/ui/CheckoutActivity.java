package com.example.bikeuserapp.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.service.RideTrackingService;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Fee;
import com.example.bikeuserapp.util.LocationUtil;
import com.example.bikeuserapp.util.Option;
import com.example.bikeuserapp.util.Session;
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
 * 还车结算：还车点确认（电子围栏校验）→ 费用明细 → 虚拟账户支付 → 骑行小结
 */
public class CheckoutActivity extends AppCompatActivity {

    private long orderId;
    private long startMs;
    private double distanceMeters;
    private long manualStationId;

    private final List<StationInfo> stations = new ArrayList<>();
    private StationInfo selected;
    private Fee fee;
    private JSONObject parking;
    private JSONObject order;
    private JSONObject profile;

    private double myLng;
    private double myLat;
    private boolean hasLocation;
    private boolean bindingSpinner;
    private boolean submitting;
    private WebView webMap;
    private boolean webReady;
    private final List<String> pendingJs = new ArrayList<>();
    private static final int REQ_LOCATION = 2001;

    private TextView tvStation;
    private TextView tvParkingTag;
    private TextView tvParkingReason;
    private TextView tvParkingDistance;
    private TextView tvDuration;
    private TextView tvDistance;
    private TextView tvAmount;
    private TextView tvFeeLines;
    private TextView tvTotal;
    private TextView tvBalance;
    private TextView tvBalanceNote;
    private TextView tvRule;
    private Spinner spStation;
    private androidx.appcompat.widget.AppCompatButton btnConfirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);

        orderId = getIntent().getLongExtra("orderId", 0);
        distanceMeters = getIntent().getDoubleExtra("distance", 0);
        manualStationId = getIntent().getLongExtra("stationId", 0);

        tvStation = findViewById(R.id.tv_checkout_station);
        tvParkingTag = findViewById(R.id.tv_parking_tag);
        tvParkingReason = findViewById(R.id.tv_parking_reason);
        tvParkingDistance = findViewById(R.id.tv_parking_distance);
        tvDuration = findViewById(R.id.tv_duration);
        tvDistance = findViewById(R.id.tv_distance);
        tvAmount = findViewById(R.id.tv_amount);
        tvFeeLines = findViewById(R.id.tv_fee_lines);
        tvTotal = findViewById(R.id.tv_total);
        tvBalance = findViewById(R.id.tv_balance);
        tvBalanceNote = findViewById(R.id.tv_balance_note);
        tvRule = findViewById(R.id.tv_rule);
        spStation = findViewById(R.id.sp_end_station);
        btnConfirm = findViewById(R.id.btn_confirm);
        webMap = findViewById(R.id.web_map);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_relocate).setOnClickListener(v -> locate());
        findViewById(R.id.btn_nav).setOnClickListener(v -> navToStation());
        btnConfirm.setOnClickListener(v -> confirm());

        setupMap();

        spStation.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (bindingSpinner || position >= stations.size()) {
                    return;
                }
                selected = stations.get(position);
                bindSelected();
                checkParking();
                planRoute();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        loadOrder();
        loadStations();
        loadFee();
        loadProfile();
        locate();
    }

    private void loadOrder() {
        if (orderId <= 0) {
            toast("缺少订单信息");
            finish();
            return;
        }
        Api.get("/api/orders/" + orderId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    toast("订单加载失败");
                    finish();
                    return;
                }
                if (data.optInt("status", -1) != 0) {
                    toast("订单已结束，无法重复还车");
                    stopService();
                    finish();
                    return;
                }
                order = data;
                startMs = TimeUtil.parse(data.optString("startTime", ""));
                if (startMs <= 0) {
                    startMs = TimeUtil.parse(data.optString("createTime", ""));
                }
                updateUi();
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(CheckoutActivity.this);
                } else {
                    toast(message);
                    finish();
                }
            }
        });
    }

    private void loadStations() {
        Api.get("/api/stations/all", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONArray data = res.optJSONArray("data");
                stations.clear();
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        stations.add(StationInfo.from(data.optJSONObject(i)));
                    }
                }
                rebuildSpinner();
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void loadFee() {
        Api.get("/api/pricing/rules", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                fee = Fee.from(res.optJSONObject("data"));
                tvRule.setText(fee.detailText.isEmpty() ? fee.ruleText : fee.detailText);
                updateUi();
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void loadProfile() {
        Api.get("/api/users/profile", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                profile = res.optJSONObject("data");
                updateUi();
            }

            @Override
            public void onFail(String message, int code) {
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
                hasLocation = true;
                myLng = lng;
                myLat = lat;
                rebuildSpinner();
                runJs("setRider(" + lng + "," + lat + ")");
            }

            @Override
            public void onFailed(String msg) {
                hasLocation = false;
                tvParkingReason.setText("定位不可用，请手动选择还车站点");
                toast(msg);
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
        tvParkingReason.setText("未授予定位权限，可手动选择还车站点；路线规划不可用");
        toast("未授予定位权限，无法按当前位置规划路线");
    }

    private void rebuildSpinner() {
        if (stations.isEmpty()) {
            return;
        }
        if (hasLocation) {
            for (StationInfo station : stations) {
                station.distance = station.distanceTo(myLng, myLat);
            }
            Collections.sort(stations, Comparator.comparingDouble(s -> s.distance));
        }

        Option[] options = new Option[stations.size()];
        for (int i = 0; i < stations.size(); i++) {
            StationInfo station = stations.get(i);
            String label = station.name + (hasLocation ? "（" + TimeUtil.distance(station.distance) + "）" : "");
            options[i] = new Option(station.id, label);
        }
        ArrayAdapter<Option> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

        long wanted = selected != null ? selected.id : manualStationId;
        int index = 0;
        for (int i = 0; i < stations.size(); i++) {
            if (stations.get(i).id == wanted) {
                index = i;
                break;
            }
        }

        bindingSpinner = true;
        spStation.setAdapter(adapter);
        spStation.setSelection(index);
        bindingSpinner = false;

        selected = stations.get(index);
        bindSelected();
        checkParking();
        planRoute();
    }

    private void bindSelected() {
        if (selected == null) {
            return;
        }
        tvStation.setText(selected.name);
    }

    private void checkParking() {
        if (selected == null) {
            return;
        }
        StringBuilder url = new StringBuilder("/api/parking/check?stationId=").append(selected.id);
        if (hasLocation) {
            url.append("&longitude=").append(String.format(Locale.US, "%.6f", myLng))
                    .append("&latitude=").append(String.format(Locale.US, "%.6f", myLat));
        }
        Api.post(url.toString(), null, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                parking = res.optJSONObject("data");
                updateUi();
            }

            @Override
            public void onFail(String message, int code) {
                parking = null;
                updateUi();
            }
        });
    }

    private void updateUi() {
        if (selected != null) {
            tvStation.setText(selected.name);
        }

        if (parking == null) {
            tvParkingTag.setText("待校验");
            tvParkingTag.setTextColor(getColor(R.color.text_hint));
            tvParkingTag.setBackgroundResource(R.drawable.bg_tag_gray);
            if (tvParkingReason.getText().length() == 0) {
                tvParkingReason.setText("正在校验电子围栏…");
            }
            tvParkingDistance.setText("");
        } else {
            boolean allowed = parking.optBoolean("allowed", false);
            double fine = parking.optDouble("fineAmount", 0);
            if (!allowed) {
                tvParkingTag.setText("围栏外");
                tvParkingTag.setTextColor(getColor(R.color.danger));
                tvParkingTag.setBackgroundResource(R.drawable.bg_tag_red);
            } else if (fine > 0) {
                tvParkingTag.setText("需调度费");
                tvParkingTag.setTextColor(getColor(R.color.warning));
                tvParkingTag.setBackgroundResource(R.drawable.bg_tag_orange);
            } else {
                tvParkingTag.setText("围栏内");
                tvParkingTag.setTextColor(getColor(R.color.primary_dark));
                tvParkingTag.setBackgroundResource(R.drawable.bg_tag_green);
            }
            tvParkingReason.setText(parking.optString("reason", ""));
            tvParkingDistance.setText("距站点 " + TimeUtil.distance(parking.optDouble("distanceMeter", 0))
                    + " · 围栏半径 " + (selected == null ? 100 : selected.fenceRadius) + " m");
        }

        int minutes = startMs > 0 ? TimeUtil.minutesSince(startMs) : 1;
        boolean dispatch = parking != null && parking.optDouble("fineAmount", 0) > 0;
        double ride = fee == null ? 0 : fee.rideFee(minutes);
        double dispatchFee = dispatch && fee != null ? fee.dispatchFee : 0;
        double total = ride + dispatchFee;
        double balance = profile == null ? 0 : profile.optDouble("balance", 0);

        tvDuration.setText(minutes + " 分钟");
        tvDistance.setText(TimeUtil.km(distanceMeters) + " km");
        tvAmount.setText(TimeUtil.money(total));
        tvTotal.setText("¥" + TimeUtil.money(total));
        tvBalance.setText("¥" + TimeUtil.money(balance));

        StringBuilder lines = new StringBuilder();
        lines.append("骑行时长 ").append(minutes).append(" 分钟\n");
        if (fee == null) {
            lines.append("骑行费：计费规则加载中…\n");
        } else {
            lines.append("起步价（含前 ").append(fee.baseMinutes).append(" 分钟）¥")
                    .append(TimeUtil.money(fee.basePrice)).append("\n");
            int extraUnits = fee.extraUnits(minutes);
            if (extraUnits > 0) {
                lines.append("超出 ").append(extraUnits).append(" 个计费单元 × ¥")
                        .append(TimeUtil.money(fee.unitPrice)).append(" = ¥")
                        .append(TimeUtil.money(fee.extraAmount(minutes))).append("\n");
            }
            if (fee.capped(minutes)) {
                lines.append("封顶减免 -¥").append(TimeUtil.money(fee.capDiscount(minutes))).append("\n");
            }
        }
        if (dispatch) {
            lines.append("禁停区调度费 ¥").append(TimeUtil.money(dispatchFee)).append("\n");
        }
        tvFeeLines.setText(lines.toString().trim());

        boolean enough = balance >= total;
        if (enough) {
            tvBalanceNote.setText("支付后余额 ¥" + TimeUtil.money(balance - total));
            tvBalanceNote.setTextColor(getColor(R.color.text_hint));
            btnConfirm.setText("确认还车并支付 ¥" + TimeUtil.money(total));
        } else {
            tvBalanceNote.setText("余额不足，还车后将生成待支付账单，可在订单中补缴");
            tvBalanceNote.setTextColor(getColor(R.color.warning));
            btnConfirm.setText("确认还车（生成待支付账单）");
        }

        boolean blocked = parking != null && !parking.optBoolean("allowed", true);
        btnConfirm.setEnabled(!blocked && !submitting);
        if (blocked) {
            btnConfirm.setText("围栏外，请先到站点还车");
        }
    }

    private void confirm() {
        if (submitting) {
            return;
        }
        if (selected == null) {
            toast("请选择还车站点");
            return;
        }
        if (parking != null && !parking.optBoolean("allowed", true)) {
            new AlertDialog.Builder(this)
                    .setTitle("还车位置不合规")
                    .setMessage("当前位置不在 " + selected.name + " 的电子围栏内，是否导航到站点？")
                    .setPositiveButton("导航前往", (dialog, which) -> navToStation())
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }

        submitting = true;
        btnConfirm.setEnabled(false);
        btnConfirm.setText("正在还车…");

        JSONObject body = new JSONObject();
        try {
            body.put("endStationId", selected.id);
            if (hasLocation) {
                body.put("longitude", myLng);
                body.put("latitude", myLat);
            }
        } catch (Exception e) {
            submitting = false;
            updateUi();
            toast("参数无效");
            return;
        }

        Api.put("/api/orders/" + orderId + "/end", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                int status = data == null ? 1 : data.optInt("status", 1);
                stopService();
                toast(msg);
                Intent intent = new Intent(CheckoutActivity.this, SummaryActivity.class);
                intent.putExtra("orderId", orderId);
                intent.putExtra("distance", distanceMeters);
                intent.putExtra("status", status);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFail(String message, int code) {
                submitting = false;
                updateUi();
                if (code == 401) {
                    Session.logout(CheckoutActivity.this);
                    return;
                }
                new AlertDialog.Builder(CheckoutActivity.this)
                        .setTitle("还车失败")
                        .setMessage(message)
                        .setPositiveButton("重新选择站点", (dialog, which) -> {
                            selected = null;
                            rebuildSpinner();
                        })
                        .setNegativeButton("关闭", null)
                        .show();
            }
        });
    }

    private void stopService() {
        try {
            stopService(new Intent(this, RideTrackingService.class));
        } catch (Exception ignored) {
        }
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
                double centerLng = selected != null ? selected.lng : 108.2913;
                double centerLat = selected != null ? selected.lat : 22.8437;
                view.evaluateJavascript("initMap('" + getString(R.string.amap_js_key) + "','"
                        + getString(R.string.amap_js_secret) + "',"
                        + centerLng + "," + centerLat + ")", null);
                for (String js : pendingJs) {
                    view.evaluateJavascript(js, null);
                }
                pendingJs.clear();
                if (hasLocation) {
                    view.evaluateJavascript("setRider(" + myLng + "," + myLat + ")", null);
                    planRoute();
                }
            }
        });
        webMap.loadUrl("file:///android_asset/map.html");
    }

    private void navToStation() {
        if (selected == null) {
            toast("请先选择还车站点");
            return;
        }
        if (!hasLocation) {
            toast("正在定位，定位后自动规划路线…");
            locate();
            return;
        }
        planRoute();
        toast("正在规划到「" + selected.name + "」的路线…");
    }

    private void planRoute() {
        if (selected == null || !hasLocation || selected.lng == 0 || selected.lat == 0) {
            return;
        }
        runJs("planRoute(" + myLng + "," + myLat + "," + selected.lng + "," + selected.lat + ")");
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

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

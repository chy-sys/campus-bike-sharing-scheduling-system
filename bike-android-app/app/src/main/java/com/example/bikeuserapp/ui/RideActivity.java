package com.example.bikeuserapp.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.service.RideTrackingService;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Fee;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.StationInfo;
import com.example.bikeuserapp.util.TimeUtil;
import com.example.bikeuserapp.util.TrackStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 骑行中：全屏地图 + 顶部时长/费用状态条 + 底部三项数据面板。
 * 轨迹由前台服务持续采集，本页每 2 秒读取本地缓存刷新地图与里程。
 */
public class RideActivity extends AppCompatActivity {

    private long orderId;
    private long startMs;
    private int startStationId;
    private String bikeNumber = "";
    private String startStationName = "";
    private Fee fee;
    private double distanceMeters;

    private final List<StationInfo> stations = new ArrayList<>();
    private long manualStationId;
    private long lastTrackLength = -1;

    private WebView webMap;
    private TextView tvElapsed;
    private TextView tvRidingFee;
    private TextView tvDataDuration;
    private TextView tvDataDistance;
    private TextView tvDataFee;
    private TextView tvBikeInfo;
    private TextView tvRideRule;
    private TextView tvManualStation;
    private androidx.appcompat.widget.AppCompatButton btnEnd;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ticker;
    private CountDownTimer countDown;
    private long pressStart;
    private boolean ending;
    private boolean webReady;
    private boolean centered;
    private final List<String> pendingJs = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_ride);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        tvElapsed = findViewById(R.id.tv_elapsed);
        tvRidingFee = findViewById(R.id.tv_riding_fee);
        tvDataDuration = findViewById(R.id.tv_data_duration);
        tvDataDistance = findViewById(R.id.tv_data_distance);
        tvDataFee = findViewById(R.id.tv_data_fee);
        tvBikeInfo = findViewById(R.id.tv_bike_info);
        tvRideRule = findViewById(R.id.tv_ride_rule);
        tvManualStation = findViewById(R.id.tv_manual_station);
        btnEnd = findViewById(R.id.btn_end);
        webMap = findViewById(R.id.web_map);

        setupMap();
        setupEndButton();
        tvManualStation.setOnClickListener(v -> chooseStation());

        orderId = getIntent().getLongExtra("orderId", 0);
        loadFee();
        loadStations();
        if (orderId > 0) {
            loadOrder();
        } else {
            findCurrentOrder();
        }
    }

    private void setupMap() {
        WebSettings settings = webMap.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        webMap.setBackgroundColor(ContextCompat.getColor(this, android.R.color.transparent));
        webMap.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                webReady = true;
                view.evaluateJavascript("initMap('" + getString(R.string.amap_js_key) + "','"
                        + getString(R.string.amap_js_secret) + "'," + centerLng() + "," + centerLat() + ")", null);
                for (String js : pendingJs) {
                    view.evaluateJavascript(js, null);
                }
                pendingJs.clear();
                refreshTrack(true);
            }
        });
        webMap.loadUrl("file:///android_asset/map.html");
    }

    private void setupEndButton() {
        btnEnd.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (ending) {
                        return true;
                    }
                    pressStart = System.currentTimeMillis();
                    if (countDown != null) {
                        countDown.cancel();
                    }
                    countDown = new CountDownTimer(2000, 100) {
                        @Override
                        public void onTick(long millisUntilFinished) {
                            btnEnd.setText(String.format(Locale.CHINA, "继续按住 %.1fs",
                                    millisUntilFinished / 1000.0));
                        }

                        @Override
                        public void onFinish() {
                            btnEnd.setText("正在生成账单…");
                            openCheckout();
                        }
                    };
                    countDown.start();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (countDown != null) {
                        countDown.cancel();
                        countDown = null;
                    }
                    if (!ending) {
                        btnEnd.setText("长按 2 秒结束骑行");
                        if (System.currentTimeMillis() - pressStart < 2000) {
                            toast("长按 2 秒结束骑行");
                        }
                    }
                    return true;
                default:
                    return false;
            }
        });
    }

    private void findCurrentOrder() {
        Api.get("/api/orders?pageNum=1&pageSize=1&status=0", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                if (records == null || records.length() == 0) {
                    toast("当前没有进行中的骑行订单");
                    finish();
                    return;
                }
                orderId = records.optJSONObject(0).optLong("id", 0);
                loadOrder();
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(RideActivity.this);
                } else {
                    toast(message);
                    finish();
                }
            }
        });
    }

    private void loadOrder() {
        Api.get("/api/orders/" + orderId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    toast("订单加载失败");
                    return;
                }
                int status = data.optInt("status", -1);
                if (status != 0) {
                    stopService();
                    toast("订单已结束");
                    finish();
                    return;
                }
                startMs = TimeUtil.parse(data.optString("startTime", ""));
                if (startMs <= 0) {
                    startMs = TimeUtil.parse(data.optString("createTime", ""));
                }
                startStationId = data.optInt("startStationId", 0);
                String startText = TimeUtil.dateTime(startMs);
                tvBikeInfo.setText("取车 " + startText + " · 订单号 " + data.optString("orderNo", "-"));
                loadBikeNumber(data.optLong("bikeId", 0));
                startTrackingService();
                startTicker();
                refreshTrack(true);
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(RideActivity.this);
                } else {
                    toast(message);
                }
            }
        });
    }

    private void loadBikeNumber(long bikeId) {
        if (bikeId <= 0) {
            return;
        }
        Api.get("/api/bikes/" + bikeId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    bikeNumber = data.optString("bikenumber", "");
                    updateInfoLine();
                }
            }

            @Override
            public void onFail(String message, int code) {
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
                for (StationInfo station : stations) {
                    if (station.id == startStationId) {
                        startStationName = station.name;
                        break;
                    }
                }
                updateInfoLine();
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
                tvRideRule.setText(fee.detailText.isEmpty() ? fee.ruleText : fee.detailText);
                tick();
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void startTicker() {
        stopTicker();
        ticker = new Runnable() {
            private int count;

            @Override
            public void run() {
                tick();
                count++;
                if (count % 2 == 0) {
                    refreshTrack(false);
                }
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(ticker);
    }

    private void stopTicker() {
        if (ticker != null) {
            handler.removeCallbacks(ticker);
            ticker = null;
        }
    }

    private void tick() {
        if (startMs <= 0) {
            return;
        }
        long elapsed = Math.max(0, System.currentTimeMillis() - startMs);
        int minutes = Math.max(1, (int) (elapsed / 60000));
        tvElapsed.setText(TimeUtil.clock(elapsed));
        tvDataDuration.setText(String.valueOf(minutes));
        double amount = fee == null ? 0 : fee.rideFee(minutes);
        tvRidingFee.setText("¥" + TimeUtil.money(amount));
        tvDataFee.setText(TimeUtil.money(amount));
        tvDataDistance.setText(TimeUtil.km(distanceMeters));
        updateInfoLine();
    }

    private void updateInfoLine() {
        StringBuilder builder = new StringBuilder();
        if (!bikeNumber.isEmpty()) {
            builder.append("车辆 ").append(bikeNumber);
        } else {
            builder.append("车辆信息加载中");
        }
        if (!startStationName.isEmpty()) {
            builder.append(" · 取车 ").append(startStationName);
        }
        if (startMs > 0) {
            builder.append(" · 开始 ").append(TimeUtil.dateTime(startMs));
        }
        tvBikeInfo.setText(builder.toString());
    }

    private void refreshTrack(boolean forceCenter) {
        if (orderId <= 0) {
            return;
        }
        JSONArray points = TrackStore.load(this, orderId);
        distanceMeters = TrackStore.distanceMeters(this, orderId);

        if (points.length() != lastTrackLength || forceCenter) {
            lastTrackLength = points.length();
            runJs("setTrack(" + TrackStore.mapPoints(points) + ")");
        }

        JSONObject last = TrackStore.lastPoint(points);
        if (last != null) {
            double lng = last.optDouble("lng", 0);
            double lat = last.optDouble("lat", 0);
            if (lng != 0 && lat != 0) {
                runJs("setRider(" + lng + "," + lat + ")");
                if (!centered || forceCenter) {
                    runJs("center(" + lng + "," + lat + ",17)");
                    centered = true;
                }
            }
        } else if (forceCenter) {
            runJs("center(" + centerLng() + "," + centerLat() + ",16)");
        }

        double speed = 0;
        if (last != null) {
            speed = last.optDouble("speed", 0) * 3.6;
        }
        double avg = 0;
        if (startMs > 0 && distanceMeters > 0) {
            double hours = Math.max(1.0 / 60, (System.currentTimeMillis() - startMs) / 3600000.0);
            avg = (distanceMeters / 1000.0) / hours;
        }
        tvDataDistance.setText(TimeUtil.km(distanceMeters));
        if (speed > 0.5) {
            tvRideRule.setText("实时 " + String.format(Locale.CHINA, "%.1f", speed)
                    + " km/h · 均速 " + String.format(Locale.CHINA, "%.1f", avg) + " km/h");
        }
    }

    private double centerLng() {
        JSONArray points = TrackStore.load(this, orderId);
        JSONObject last = TrackStore.lastPoint(points);
        if (last != null && last.optDouble("lng", 0) != 0) {
            return last.optDouble("lng", 108.2913);
        }
        for (StationInfo station : stations) {
            if (station.id == startStationId) {
                return station.lng;
            }
        }
        return 108.2913;
    }

    private double centerLat() {
        JSONArray points = TrackStore.load(this, orderId);
        JSONObject last = TrackStore.lastPoint(points);
        if (last != null && last.optDouble("lat", 0) != 0) {
            return last.optDouble("lat", 22.8437);
        }
        for (StationInfo station : stations) {
            if (station.id == startStationId) {
                return station.lat;
            }
        }
        return 22.8437;
    }

    private void chooseStation() {
        if (stations.isEmpty()) {
            toast("站点数据加载中，请稍后");
            return;
        }
        String[] names = new String[stations.size()];
        for (int i = 0; i < stations.size(); i++) {
            names[i] = stations.get(i).name + "（剩余 " + stations.get(i).remaining() + " 位）";
        }
        new AlertDialog.Builder(this)
                .setTitle("选择还车站点")
                .setItems(names, (dialog, which) -> {
                    manualStationId = stations.get(which).id;
                    tvManualStation.setText("已选择还车站点：" + stations.get(which).name);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openCheckout() {
        if (ending) {
            return;
        }
        ending = true;
        stopTicker();
        refreshTrack(false);
        Intent intent = new Intent(this, CheckoutActivity.class);
        intent.putExtra("orderId", orderId);
        intent.putExtra("distance", distanceMeters);
        if (manualStationId > 0) {
            intent.putExtra("stationId", manualStationId);
        }
        startActivity(intent);
        finish();
    }

    private void startTrackingService() {
        try {
            Intent intent = new Intent(this, RideTrackingService.class);
            intent.putExtra(RideTrackingService.EXTRA_ORDER_ID, orderId);
            ContextCompat.startForegroundService(this, intent);
        } catch (Exception e) {
            try {
                startService(new Intent(this, RideTrackingService.class)
                        .putExtra(RideTrackingService.EXTRA_ORDER_ID, orderId));
            } catch (Exception ignored) {
            }
        }
    }

    private void stopService() {
        try {
            stopService(new Intent(this, RideTrackingService.class));
        } catch (Exception ignored) {
        }
    }

    private void runJs(String js) {
        if (webReady) {
            webMap.evaluateJavascript(js, null);
        } else {
            pendingJs.add(js);
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (startMs > 0 && !ending) {
            startTicker();
        }
    }

    @Override
    protected void onPause() {
        stopTicker();
        if (countDown != null) {
            countDown.cancel();
            countDown = null;
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopTicker();
        if (webMap != null) {
            webMap.destroy();
        }
        super.onDestroy();
    }
}

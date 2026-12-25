package com.example.bikeuserapp.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.BikeInfo;
import com.example.bikeuserapp.util.LocationUtil;
import com.example.bikeuserapp.util.StationInfo;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * 开锁中：车辆校验 → POST /api/orders/start。
 * 弱网策略：单次请求 8 秒超时，失败自动重试两次；余额不足引导充值。
 */
public class UnlockActivity extends AppCompatActivity {

    /** 开锁方式：1扫码 2手选（列表点选） */
    public static final int UNLOCK_SCAN = 1;
    public static final int UNLOCK_MANUAL = 2;

    private static final int MAX_RETRY = 2;
    private static final int REQ_LOCATION = 2004;

    private TextView tvTitle;
    private TextView tvBike;
    private TextView tvTip;
    private TextView tvError;
    private TextView tvCancel;
    private ProgressBar progressBar;
    private androidx.appcompat.widget.AppCompatButton btnRetry;
    private BikeInfo bike;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int retryCount;
    private boolean finished;
    private long stationId;
    private boolean starting;
    private int unlockType = UNLOCK_SCAN;
    private boolean hasLocation;
    private double myLng;
    private double myLat;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_unlock);

        tvTitle = findViewById(R.id.tv_unlock_title);
        tvBike = findViewById(R.id.tv_unlock_bike);
        tvTip = findViewById(R.id.tv_unlock_tip);
        tvError = findViewById(R.id.tv_unlock_error);
        tvCancel = findViewById(R.id.tv_cancel);
        progressBar = findViewById(R.id.pb_unlock);
        btnRetry = findViewById(R.id.btn_retry);

        String bikeNumber = getIntent().getStringExtra("bikeNumber");
        long bikeId = getIntent().getLongExtra("bikeId", 0);
        stationId = getIntent().getLongExtra("stationId", 0);
        unlockType = getIntent().getIntExtra("unlockType", UNLOCK_SCAN);
        tvBike.setText(bikeNumber == null || bikeNumber.isEmpty() ? "车辆校验中" : bikeNumber);

        findViewById(R.id.tv_back).setOnClickListener(v -> cancelUnlock());
        tvCancel.setOnClickListener(v -> cancelUnlock());
        btnRetry.setOnClickListener(v -> retryUnlock());

        if (bikeId > 0) {
            loadBikeById(bikeId);
        } else if (bikeNumber != null && !bikeNumber.isEmpty()) {
            loadBikeByNumber(bikeNumber);
        } else {
            showFailure("缺少车辆编号，请重新扫码");
        }
    }

    private void loadBikeById(long bikeId) {
        tvTip.setText("正在校验车辆状态…");
        Api.get("/api/bikes/" + bikeId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                handleBike(data == null ? null : BikeInfo.from(data));
            }

            @Override
            public void onFail(String message, int code) {
                showFailure(message);
            }
        });
    }

    private void loadBikeByNumber(String bikeNumber) {
        tvTip.setText("正在查找车辆 " + bikeNumber + "…");
        String keyword;
        try {
            keyword = URLEncoder.encode(bikeNumber, "UTF-8");
        } catch (Exception e) {
            keyword = bikeNumber;
        }
        Api.get("/api/bikes?pageNum=1&pageSize=10&keyword=" + keyword, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                if (records == null || records.length() == 0) {
                    showFailure("未找到车辆 " + bikeNumber + "，请核对编号");
                    return;
                }
                BikeInfo matched = null;
                for (int i = 0; i < records.length(); i++) {
                    BikeInfo info = BikeInfo.from(records.optJSONObject(i));
                    if (info.number.equalsIgnoreCase(bikeNumber)) {
                        matched = info;
                        break;
                    }
                }
                if (matched == null) {
                    matched = BikeInfo.from(records.optJSONObject(0));
                }
                handleBike(matched);
            }

            @Override
            public void onFail(String message, int code) {
                showFailure(message);
            }
        });
    }

    private void handleBike(BikeInfo info) {
        if (info == null || info.id <= 0) {
            showFailure("车辆信息异常，请重新扫码");
            return;
        }
        bike = info;
        tvBike.setText(info.number.isEmpty() ? "车辆 #" + info.id : info.number);
        if (info.status != 1) {
            showFailure("该车辆当前" + (info.status == 2 ? "使用中" : "不可用") + "，请换一辆");
            return;
        }
        if (stationId > 0) {
            ensureLocationThenUnlock();
            return;
        }
        if (info.stationId > 0) {
            stationId = info.stationId;
            ensureLocationThenUnlock();
            return;
        }
        resolveStation(info);
    }

    /** 车辆未绑定站点时，按车辆坐标（缺失则按当前定位）选择最近站点作为取车站点 */
    private void resolveStation(BikeInfo info) {
        tvTip.setText("正在匹配最近取车站点…");
        Api.get("/api/stations/all", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONArray data = res.optJSONArray("data");
                List<StationInfo> stations = new ArrayList<>();
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        stations.add(StationInfo.from(data.optJSONObject(i)));
                    }
                }
                if (stations.isEmpty()) {
                    showFailure("暂无可用站点，请稍后重试");
                    return;
                }
                LocationUtil.locate(UnlockActivity.this, new LocationUtil.Callback() {
                    @Override
                    public void onLocated(double lng, double lat, boolean injected) {
                        hasLocation = true;
                        myLng = lng;
                        myLat = lat;
                        double baseLng = info.validCoordinate() ? info.lng : lng;
                        double baseLat = info.validCoordinate() ? info.lat : lat;
                        StationInfo nearest = stations.get(0);
                        double min = Double.MAX_VALUE;
                        for (StationInfo station : stations) {
                            double distance = station.distanceTo(baseLng, baseLat);
                            if (distance < min) {
                                min = distance;
                                nearest = station;
                            }
                        }
                        stationId = nearest.id;
                        ensureLocationThenUnlock();
                    }

                    @Override
                    public void onFailed(String message) {
                        stationId = stations.get(0).id;
                        ensureLocationThenUnlock();
                    }
                });
            }

            @Override
            public void onFail(String message, int code) {
                showFailure(message);
            }
        });
    }

    /** 开锁前确保拿到用户定位：手选必须定位（供后端距离校验），扫码定位失败不阻断 */
    private void ensureLocationThenUnlock() {
        if (hasLocation) {
            doUnlock();
            return;
        }
        if (!LocationUtil.hasPermission(this)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            return;
        }
        tvTip.setText("正在定位，请稍候…");
        LocationUtil.locate(this, new LocationUtil.Callback() {
            @Override
            public void onLocated(double lng, double lat, boolean injected) {
                hasLocation = true;
                myLng = lng;
                myLat = lat;
                doUnlock();
            }

            @Override
            public void onFailed(String msg) {
                if (unlockType == UNLOCK_MANUAL) {
                    showFailure("请靠近车辆后再开锁（" + msg + "）");
                } else {
                    doUnlock();
                }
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
                ensureLocationThenUnlock();
                return;
            }
        }
        if (unlockType == UNLOCK_MANUAL) {
            showFailure("请授予定位权限后再开锁（手选开锁需在车辆100米内）");
        } else {
            doUnlock();
        }
    }

    private void doUnlock() {
        if (starting || finished) {
            return;
        }
        starting = true;
        progressBar.setVisibility(View.VISIBLE);
        btnRetry.setVisibility(View.GONE);
        tvError.setVisibility(View.GONE);
        tvTitle.setText("正在开锁");
        tvTip.setText("正在与智能锁通信，请稍候…");

        JSONObject body = new JSONObject();
        try {
            body.put("bikeId", bike.id);
            body.put("startStationId", stationId);
            body.put("unlockType", unlockType);
            if (hasLocation) {
                body.put("longitude", myLng);
                body.put("latitude", myLat);
            }
        } catch (Exception e) {
            showFailure("参数无效");
            return;
        }

        Api.post("/api/orders/start", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                starting = false;
                long orderId = res.optLong("data", 0);
                showSuccess(orderId);
            }

            @Override
            public void onFail(String message, int code) {
                starting = false;
                if (code == -1 && retryCount < MAX_RETRY) {
                    retryCount++;
                    tvTip.setText("网络较弱，正在重试（" + retryCount + "/" + MAX_RETRY + "）");
                    handler.postDelayed(UnlockActivity.this::doUnlock, 1200);
                    return;
                }
                if (message != null && message.contains("未结束的骑行订单")) {
                    openCurrentRide();
                    return;
                }
                if (message != null && message.contains("余额不足")) {
                    showRecharge(message);
                    return;
                }
                showFailure(message);
            }
        });
    }

    private void showSuccess(long orderId) {
        progressBar.setVisibility(View.GONE);
        tvTitle.setText("开锁成功");
        tvTip.setText("智能锁已开启，正在进入骑行页面…");
        tvError.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);
        tvCancel.setVisibility(View.GONE);
        handler.postDelayed(() -> {
            if (finished) {
                return;
            }
            finished = true;
            Intent intent = new Intent(this, RideActivity.class);
            if (orderId > 0) {
                intent.putExtra("orderId", orderId);
            }
            startActivity(intent);
            finish();
        }, 700);
    }

    private void showFailure(String message) {
        progressBar.setVisibility(View.GONE);
        tvTitle.setText("开锁失败");
        tvError.setText(message == null || message.isEmpty() ? "开锁失败，请稍后重试" : message);
        tvError.setVisibility(View.VISIBLE);
        tvTip.setText("可重试，或返回首页重新扫码");
        btnRetry.setVisibility(View.VISIBLE);
        tvCancel.setVisibility(View.VISIBLE);
    }

    private void retryUnlock() {
        retryCount = 0;
        tvError.setVisibility(View.GONE);
        if (bike != null) {
            doUnlock();
        } else {
            recreate();
        }
    }

    private void showRecharge(String message) {
        progressBar.setVisibility(View.GONE);
        new AlertDialog.Builder(this)
                .setTitle("余额不足")
                .setMessage(message)
                .setPositiveButton("去充值", (dialog, which) -> {
                    startActivity(new Intent(this, WalletActivity.class));
                    finish();
                })
                .setNegativeButton("稍后再说", (dialog, which) -> finish())
                .show();
    }

    /** 已存在进行中的订单：直接进入骑行页，避免重复下单 */
    private void openCurrentRide() {
        Api.get("/api/orders?pageNum=1&pageSize=1&status=0", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                if (records == null || records.length() == 0) {
                    showFailure("您有未结束的骑行订单，请稍后重试");
                    return;
                }
                long orderId = records.optJSONObject(0).optLong("id", 0);
                Intent intent = new Intent(UnlockActivity.this, RideActivity.class);
                intent.putExtra("orderId", orderId);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFail(String message, int code) {
                showFailure(message);
            }
        });
    }

    private void cancelUnlock() {
        if (finished) {
            return;
        }
        finished = true;
        finish();
    }

    @Override
    public void onBackPressed() {
        cancelUnlock();
    }
}

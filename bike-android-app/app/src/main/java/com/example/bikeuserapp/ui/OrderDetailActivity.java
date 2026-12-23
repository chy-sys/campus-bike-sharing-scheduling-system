package com.example.bikeuserapp.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.StatusUtil;
import com.example.bikeuserapp.util.TimeUtil;
import com.example.bikeuserapp.util.TrackStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单详情：地图缩略图 + 轨迹回放 + 费用明细 + 报修入口
 */
public class OrderDetailActivity extends AppCompatActivity {

    private long orderId;
    private JSONObject order;
    private JSONArray trackPoints = new JSONArray();
    private String bikeNumber = "";
    private final Map<Long, String> stationNames = new HashMap<>();
    private final List<String> pendingJs = new ArrayList<>();
    private boolean webReady;
    private double centerLng = 108.2913;
    private double centerLat = 22.8437;

    private WebView webTrack;
    private TextView tvNo;
    private TextView tvRoute;
    private TextView tvTime;
    private TextView tvFeeLines;
    private TextView tvTotal;
    private TextView tvRule;
    private TextView tvTrackEmpty;
    private TextView btnPay;
    private TextView btnAppeal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_detail);

        orderId = getIntent().getLongExtra("orderId", 0);
        webTrack = findViewById(R.id.web_track);
        tvNo = findViewById(R.id.tv_detail_no);
        tvRoute = findViewById(R.id.tv_detail_route);
        tvTime = findViewById(R.id.tv_detail_time);
        tvFeeLines = findViewById(R.id.tv_detail_fee_lines);
        tvTotal = findViewById(R.id.tv_detail_total);
        tvRule = findViewById(R.id.tv_detail_rule);
        tvTrackEmpty = findViewById(R.id.tv_track_empty);
        btnPay = findViewById(R.id.btn_pay);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_play_track).setOnClickListener(v -> runJs("playTrack()"));
        findViewById(R.id.btn_repair).setOnClickListener(v -> openRepair());
        btnAppeal = findViewById(R.id.btn_appeal);
        btnAppeal.setOnClickListener(v -> openAppeal());
        tvTrackEmpty.setOnClickListener(v -> Toast.makeText(this,
                "轨迹仅保存在本机，换机后无法回放", Toast.LENGTH_SHORT).show());

        setupWebView();
        loadOrder();
        loadStations();
    }

    private void setupWebView() {
        WebSettings settings = webTrack.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        webTrack.setBackgroundColor(ContextCompat.getColor(this, android.R.color.transparent));
        webTrack.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                webReady = true;
                view.evaluateJavascript("initMap('" + getString(R.string.amap_js_key) + "','"
                        + getString(R.string.amap_js_secret) + "'," + centerLng + "," + centerLat + ")", null);
                for (String js : pendingJs) {
                    view.evaluateJavascript(js, null);
                }
                pendingJs.clear();
                pushTrack();
            }
        });
        webTrack.loadUrl("file:///android_asset/map.html");
    }

    private void loadOrder() {
        Api.get("/api/orders/" + orderId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    Toast.makeText(OrderDetailActivity.this, "订单不存在", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                order = data;
                int status = data.optInt("status", -1);
                long bikeId = data.optLong("bikeId", 0);

                double startLng = data.optDouble("startLongitude", 0);
                double startLat = data.optDouble("startLatitude", 0);
                double endLng = data.optDouble("endLongitude", 0);
                double endLat = data.optDouble("endLatitude", 0);
                if (startLng != 0 && startLat != 0) {
                    centerLng = startLng;
                    centerLat = startLat;
                }

                trackPoints = TrackStore.load(OrderDetailActivity.this, orderId);
                if (trackPoints.length() == 0) {
                    JSONArray fallback = new JSONArray();
                    try {
                        if (startLng != 0 && startLat != 0) {
                            JSONArray pair = new JSONArray();
                            pair.put(startLng);
                            pair.put(startLat);
                            fallback.put(pair);
                        }
                        if (endLng != 0 && endLat != 0) {
                            JSONArray pair = new JSONArray();
                            pair.put(endLng);
                            pair.put(endLat);
                            fallback.put(pair);
                        }
                    } catch (org.json.JSONException ignored) {
                    }
                    trackPoints = fallback;
                }
                tvTrackEmpty.setVisibility(TrackStore.load(OrderDetailActivity.this, orderId).length() == 0
                        ? View.VISIBLE : View.GONE);
                pushTrack();

                int minutes = data.optInt("duration", 0);
                String statusText = StatusUtil.orderStatus(status);
                tvNo.setText("订单号 " + data.optString("orderNo", "-")
                        + "\n状态 " + statusText
                        + "\n车辆 " + (bikeNumber.isEmpty() ? "#" + bikeId : bikeNumber));

                String startName = stationNames.get(data.optLong("startStationId", 0));
                long endStationId = data.optLong("endStationId", 0);
                String endName = stationNames.get(endStationId);
                tvRoute.setText("起点 " + (startName == null ? "站点" : startName)
                        + "\n终点 " + (endName == null ? (status == 0 ? "骑行中" : "站点") : endName));

                long start = TimeUtil.parse(data.optString("startTime", ""));
                long end = TimeUtil.parse(data.optString("endTime", ""));
                tvTime.setText("开始 " + TimeUtil.fullDateTime(start)
                        + "\n结束 " + (end > 0 ? TimeUtil.fullDateTime(end) : "进行中")
                        + "\n时长 " + (minutes > 0 ? minutes + " 分钟" : "计算中"));

                renderFee(data);

                btnPay.setVisibility(status == 3 ? View.VISIBLE : View.GONE);
                btnPay.setOnClickListener(v -> pay());
                btnAppeal.setVisibility(status == 1 ? View.VISIBLE : View.GONE);

                loadBikeName(bikeId);
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(OrderDetailActivity.this);
                } else {
                    Toast.makeText(OrderDetailActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void renderFee(JSONObject data) {
        double amount = data.optDouble("amount", 0);
        double dispatch = data.optDouble("dispatchAmount", 0);
        double total = amount + dispatch;

        StringBuilder lines = new StringBuilder();
        boolean hasDetail = data.has("baseAmount") && !data.isNull("baseAmount");
        if (hasDetail) {
            lines.append("起步价 ¥").append(TimeUtil.money(data.optDouble("baseAmount", 0))).append("\n");
            double extra = data.optDouble("extraAmount", 0);
            if (extra > 0) {
                lines.append("超时费 ¥").append(TimeUtil.money(extra)).append("\n");
            }
            double cap = data.optDouble("capDiscount", 0);
            if (cap > 0) {
                lines.append("封顶减免 -¥").append(TimeUtil.money(cap)).append("\n");
            }
        }
        lines.append("骑行费 ¥").append(TimeUtil.money(amount));
        if (dispatch > 0) {
            lines.append("\n禁停区调度费 ¥").append(TimeUtil.money(dispatch));
        }
        tvFeeLines.setText(lines.toString());
        tvTotal.setText("¥" + TimeUtil.money(total));

        String rule = data.optString("billingRule", "");
        if (!rule.isEmpty() && rule.length() < 500) {
            tvRule.setText("计费规则快照：" + rule);
        } else {
            tvRule.setText("计费规则：1.5 元 / 30 分钟，超出每 15 分钟加 1 元，单次封顶 20 元");
        }
    }

    private void loadBikeName(long bikeId) {
        if (bikeId <= 0) {
            return;
        }
        Api.get("/api/bikes/" + bikeId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    bikeNumber = data.optString("bikenumber", "");
                    if (order != null) {
                        tvNo.setText("订单号 " + order.optString("orderNo", "-")
                                + "\n状态 " + StatusUtil.orderStatus(order.optInt("status", -1))
                                + "\n车辆 " + bikeNumber);
                    }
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
                stationNames.clear();
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject station = data.optJSONObject(i);
                        if (station != null) {
                            stationNames.put(station.optLong("id", 0), station.optString("name", "站点"));
                        }
                    }
                }
                if (order != null) {
                    long startId = order.optLong("startStationId", 0);
                    long endId = order.optLong("endStationId", 0);
                    tvRoute.setText("起点 " + stationNames.getOrDefault(startId, "站点")
                            + "\n终点 " + (endId > 0 ? stationNames.getOrDefault(endId, "站点")
                            : "骑行中"));
                }
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void pushTrack() {
        if (!webReady) {
            return;
        }
        runJs("setTrack(" + TrackStore.mapPoints(trackPoints) + ")");
    }

    private void runJs(String js) {
        if (webReady) {
            webTrack.evaluateJavascript(js, null);
        } else {
            pendingJs.add(js);
        }
    }

    private void openRepair() {
        if (order == null) {
            return;
        }
        Intent intent = new Intent(this, RepairActivity.class);
        intent.putExtra("bikeId", order.optLong("bikeId", 0));
        intent.putExtra("bikeNumber", bikeNumber);
        startActivity(intent);
    }

    private void openAppeal() {
        if (order == null) {
            return;
        }
        Intent intent = new Intent(this, AppealActivity.class);
        intent.putExtra("orderId", order.optLong("id", 0));
        intent.putExtra("orderNo", order.optString("orderNo", ""));
        startActivity(intent);
    }

    private void pay() {
        if (order == null) {
            return;
        }
        long id = order.optLong("id", 0);
        double amount = order.optDouble("amount", 0) + order.optDouble("dispatchAmount", 0);
        new AlertDialog.Builder(this)
                .setTitle("支付账单")
                .setMessage("本次应付 ¥" + TimeUtil.money(amount) + "，是否确认支付？")
                .setPositiveButton("确认支付", (dialog, which) -> {
                    Api.put("/api/orders/" + id + "/pay", new JSONObject(), new Api.Resp() {
                        @Override
                        public void onOk(JSONObject res, String msg) {
                            Toast.makeText(OrderDetailActivity.this, msg, Toast.LENGTH_SHORT).show();
                            btnPay.setVisibility(View.GONE);
                            loadOrder();
                        }

                        @Override
                        public void onFail(String message, int code) {
                            if (message != null && message.contains("余额不足")) {
                                new AlertDialog.Builder(OrderDetailActivity.this)
                                        .setTitle("余额不足")
                                        .setMessage(message)
                                        .setPositiveButton("去充值", (dialog, which) ->
                                                startActivity(new Intent(OrderDetailActivity.this, WalletActivity.class)))
                                        .setNegativeButton("取消", null)
                                        .show();
                            } else {
                                Toast.makeText(OrderDetailActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (webTrack != null) {
            webTrack.destroy();
        }
        super.onDestroy();
    }
}

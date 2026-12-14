package com.example.bikeuserapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.MainActivity;
import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONObject;

/**
 * 骑行小结：金额、里程、时长、减碳量与评价入口；待支付账单可直接去充值
 */
public class SummaryActivity extends AppCompatActivity {

    private long orderId;
    private double distanceMeters;
    private int status;
    private JSONObject order;
    private int rating;

    private TextView tvStatus;
    private TextView tvAmount;
    private TextView tvDuration;
    private TextView tvDistance;
    private TextView tvCarbon;
    private TextView tvBill;
    private TextView tvHint;
    private androidx.appcompat.widget.AppCompatButton btnRecharge;
    private final TextView[] stars = new TextView[5];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_summary);

        orderId = getIntent().getLongExtra("orderId", 0);
        distanceMeters = getIntent().getDoubleExtra("distance", 0);
        status = getIntent().getIntExtra("status", 1);

        tvStatus = findViewById(R.id.tv_summary_status);
        tvAmount = findViewById(R.id.tv_summary_amount);
        tvDuration = findViewById(R.id.tv_summary_duration);
        tvDistance = findViewById(R.id.tv_summary_distance);
        tvCarbon = findViewById(R.id.tv_summary_carbon);
        tvBill = findViewById(R.id.tv_summary_bill);
        tvHint = findViewById(R.id.tv_summary_hint);
        btnRecharge = findViewById(R.id.btn_recharge);

        stars[0] = findViewById(R.id.rating_1);
        stars[1] = findViewById(R.id.rating_2);
        stars[2] = findViewById(R.id.rating_3);
        stars[3] = findViewById(R.id.rating_4);
        stars[4] = findViewById(R.id.rating_5);
        for (int i = 0; i < stars.length; i++) {
            final int score = i + 1;
            stars[i].setOnClickListener(v -> {
                rating = score;
                renderStars();
                SpUtil.putInt("order_rating_" + orderId, score);
                Toast.makeText(this, "感谢评价", Toast.LENGTH_SHORT).show();
            });
        }

        findViewById(R.id.btn_home).setOnClickListener(v -> goHome());
        btnRecharge.setOnClickListener(v -> startActivity(new Intent(this, WalletActivity.class)));

        loadOrder();
    }

    private void loadOrder() {
        Api.get("/api/orders/" + orderId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    return;
                }
                order = data;
                status = data.optInt("status", status);
                render();
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(SummaryActivity.this);
                } else {
                    tvHint.setText(message);
                }
            }
        });
    }

    private void render() {
        double amount = order.optDouble("amount", 0);
        double dispatch = order.optDouble("dispatchAmount", 0);
        double total = amount + dispatch;
        int minutes = order.optInt("duration", 1);
        double km = distanceMeters / 1000.0;
        double carbon = km * 0.2;

        boolean unpaid = status == 3;
        tvStatus.setText(unpaid ? "还车成功，账单待支付" : "骑行结束，支付成功");
        tvAmount.setText("¥" + TimeUtil.money(total));
        tvDuration.setText(String.valueOf(minutes));
        tvDistance.setText(TimeUtil.km(distanceMeters));
        tvCarbon.setText(TimeUtil.money(carbon));

        StringBuilder bill = new StringBuilder();
        if (order.has("baseAmount") && !order.isNull("baseAmount")) {
            bill.append("起步价 ¥").append(TimeUtil.money(order.optDouble("baseAmount", 0))).append("\n");
            double extra = order.optDouble("extraAmount", 0);
            if (extra > 0) {
                bill.append("超时费 ¥").append(TimeUtil.money(extra)).append("\n");
            }
            double cap = order.optDouble("capDiscount", 0);
            if (cap > 0) {
                bill.append("封顶减免 -¥").append(TimeUtil.money(cap)).append("\n");
            }
        }
        bill.append("骑行费 ¥").append(TimeUtil.money(amount)).append("\n");
        if (dispatch > 0) {
            bill.append("围栏外调度费 ¥").append(TimeUtil.money(dispatch)).append("\n");
        }
        bill.append("合计 ¥").append(TimeUtil.money(total));
        tvBill.setText(bill.toString());

        tvHint.setText("订单号 " + order.optString("orderNo", "-")
                + "\n支付时间 " + TimeUtil.fullDateTime(TimeUtil.parse(order.optString("payTime", ""))));

        btnRecharge.setVisibility(unpaid ? View.VISIBLE : View.GONE);

        int saved = SpUtil.getInt("order_rating_" + orderId, 0);
        if (saved > 0) {
            rating = saved;
        }
        renderStars();
    }

    private void renderStars() {
        for (int i = 0; i < stars.length; i++) {
            stars[i].setText(i < rating ? "★" : "☆");
            stars[i].setTextColor(getColor(rating > 0 && i < rating
                    ? R.color.warning : R.color.disabled));
        }
    }

    private void goHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        goHome();
    }
}

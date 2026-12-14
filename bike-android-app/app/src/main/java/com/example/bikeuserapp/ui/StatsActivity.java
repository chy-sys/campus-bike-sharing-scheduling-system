package com.example.bikeuserapp.ui;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.TimeUtil;
import com.example.bikeuserapp.util.TrackStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.Locale;

/**
 * 骑行统计：本月已完成的骑行次数、里程、减碳量与消费金额
 * 里程来自本机轨迹缓存（换机或清理缓存后不再累计），其余数据来自订单接口
 */
public class StatsActivity extends AppCompatActivity {

    private TextView tvMonth;
    private TextView tvCount;
    private TextView tvDistance;
    private TextView tvCarbon;
    private TextView tvCost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_stats);

        tvMonth = findViewById(R.id.tv_month);
        tvCount = findViewById(R.id.tv_stat_count);
        tvDistance = findViewById(R.id.tv_stat_distance);
        tvCarbon = findViewById(R.id.tv_stat_carbon);
        tvCost = findViewById(R.id.tv_stat_cost);

        LocalDate now = LocalDate.now();
        tvMonth.setText(String.format(Locale.CHINA, "%d 年 %d 月", now.getYear(), now.getMonthValue()));

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        load();
    }

    private void load() {
        // 统计只取已完成订单（status=1），待支付账单在订单页处理
        Api.get("/api/orders?pageNum=1&pageSize=100&status=1", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                int count = 0;
                double meters = 0;
                double cost = 0;
                if (records != null) {
                    for (int i = 0; i < records.length(); i++) {
                        JSONObject order = records.optJSONObject(i);
                        if (order == null) {
                            continue;
                        }
                        long orderTime = TimeUtil.parse(order.optString("payTime", ""));
                        if (orderTime <= 0) {
                            orderTime = TimeUtil.parse(order.optString("endTime", ""));
                        }
                        if (!TimeUtil.inCurrentMonth(orderTime)) {
                            continue;
                        }
                        count++;
                        long orderId = order.optLong("id", 0);
                        meters += TrackStore.distanceMeters(StatsActivity.this, orderId);
                        cost += order.optDouble("amount", 0) + order.optDouble("dispatchAmount", 0);
                    }
                }
                double km = meters / 1000.0;
                tvCount.setText(String.valueOf(count));
                tvDistance.setText(TimeUtil.km(meters));
                // 减碳量：每公里约 0.2kg
                tvCarbon.setText(String.format(Locale.CHINA, "%.2f", km * 0.2));
                tvCost.setText(TimeUtil.money(cost));
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(StatsActivity.this);
                    return;
                }
                Toast.makeText(StatsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}

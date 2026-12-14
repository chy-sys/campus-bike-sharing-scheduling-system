package com.example.bikeuserapp.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.ui.adapter.OrderAdapter;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单列表：全部、进行中、待支付、已完成四组；后端状态 0 骑行中 / 1 已完成 / 2 已取消 / 3 待支付
 */
public class OrdersActivity extends AppCompatActivity {

    private static final int FILTER_ALL = -1;
    private static final int FILTER_RIDING = 0;
    private static final int FILTER_UNPAID = 3;
    private static final int FILTER_DONE = 1;

    private final List<JSONObject> records = new ArrayList<>();
    private final Map<Long, String> stationNames = new HashMap<>();
    private final Map<Long, String> bikeNames = new HashMap<>();
    private OrderAdapter adapter;

    private ListView lvOrders;
    private View layoutEmpty;
    private TextView tvEmpty;

    private int filter = FILTER_ALL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        if (!Session.isLoggedIn()) {
            Session.logout(this);
            return;
        }
        setContentView(R.layout.activity_orders);

        lvOrders = findViewById(R.id.lv_orders);
        layoutEmpty = findViewById(R.id.layout_empty);
        tvEmpty = findViewById(R.id.tv_empty);

        adapter = new OrderAdapter(this, records, stationNames, bikeNames, new OrderAdapter.Listener() {
            @Override
            public void onDetail(JSONObject order) {
                Intent intent = new Intent(OrdersActivity.this, OrderDetailActivity.class);
                intent.putExtra("orderId", order.optLong("id", 0));
                startActivity(intent);
            }

            @Override
            public void onPay(JSONObject order) {
                confirmPay(order);
            }
        });
        lvOrders.setAdapter(adapter);

        findViewById(R.id.tv_wallet).setOnClickListener(v ->
                startActivity(new Intent(this, WalletActivity.class)));
        findViewById(R.id.tab_all).setOnClickListener(v -> selectTab(FILTER_ALL, R.id.tab_all));
        findViewById(R.id.tab_riding).setOnClickListener(v -> selectTab(FILTER_RIDING, R.id.tab_riding));
        findViewById(R.id.tab_unpaid).setOnClickListener(v -> selectTab(FILTER_UNPAID, R.id.tab_unpaid));
        findViewById(R.id.tab_done).setOnClickListener(v -> selectTab(FILTER_DONE, R.id.tab_done));

        BottomNav.bind(this, BottomNav.TAB_ORDERS);
        selectTab(FILTER_ALL, R.id.tab_all);
        loadReference();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Session.isLoggedIn()) {
            loadOrders();
        }
    }

    private void selectTab(int value, int selectedId) {
        filter = value;
        int[] ids = {R.id.tab_all, R.id.tab_riding, R.id.tab_unpaid, R.id.tab_done};
        for (int id : ids) {
            TextView tab = findViewById(id);
            boolean active = id == selectedId;
            tab.setBackgroundResource(active ? R.drawable.bg_tab_selected : 0);
            tab.setTextColor(getColor(active ? R.color.text_primary : R.color.text_hint));
            tab.setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        if (filter == FILTER_ALL) {
            tvEmpty.setText("还没有骑行记录，去首页扫码骑一圈吧");
        } else if (filter == FILTER_RIDING) {
            tvEmpty.setText("当前没有进行中的骑行订单");
        } else if (filter == FILTER_UNPAID) {
            tvEmpty.setText("没有待支付的账单");
        } else {
            tvEmpty.setText("还没有已完成的订单");
        }
        loadOrders();
    }

    private void loadReference() {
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
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onFail(String message, int code) {
            }
        });

        Api.get("/api/bikes?pageNum=1&pageSize=500", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray list = data == null ? null : data.optJSONArray("records");
                bikeNames.clear();
                if (list != null) {
                    for (int i = 0; i < list.length(); i++) {
                        JSONObject bike = list.optJSONObject(i);
                        if (bike != null) {
                            bikeNames.put(bike.optLong("id", 0), bike.optString("bikenumber", ""));
                        }
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void loadOrders() {
        String url = "/api/orders?pageNum=1&pageSize=50";
        if (filter >= 0) {
            url += "&status=" + filter;
        }
        Api.get(url, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray list = data == null ? null : data.optJSONArray("records");
                records.clear();
                if (list != null) {
                    for (int i = 0; i < list.length(); i++) {
                        JSONObject order = list.optJSONObject(i);
                        if (order != null) {
                            records.add(order);
                        }
                    }
                }
                adapter.notifyDataSetChanged();
                layoutEmpty.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(OrdersActivity.this);
                    return;
                }
                Toast.makeText(OrdersActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmPay(JSONObject order) {
        long orderId = order.optLong("id", 0);
        double amount = order.optDouble("amount", 0) + order.optDouble("dispatchAmount", 0);
        new AlertDialog.Builder(this)
                .setTitle("支付账单")
                .setMessage("本次应付 ¥" + com.example.bikeuserapp.util.TimeUtil.money(amount)
                        + "，将从虚拟账户余额中扣除。")
                .setPositiveButton("确认支付", (dialog, which) -> pay(orderId))
                .setNegativeButton("取消", null)
                .show();
    }

    private void pay(long orderId) {
        Api.put("/api/orders/" + orderId + "/pay", new JSONObject(), new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                Toast.makeText(OrdersActivity.this, msg, Toast.LENGTH_SHORT).show();
                loadOrders();
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(OrdersActivity.this);
                    return;
                }
                if (message != null && message.contains("余额不足")) {
                    new AlertDialog.Builder(OrdersActivity.this)
                            .setTitle("余额不足")
                            .setMessage(message)
                            .setPositiveButton("去充值", (dialog, which) ->
                                    startActivity(new Intent(OrdersActivity.this, WalletActivity.class)))
                            .setNegativeButton("取消", null)
                            .show();
                } else {
                    Toast.makeText(OrdersActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}

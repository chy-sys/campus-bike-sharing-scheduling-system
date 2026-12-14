package com.example.bikeuserapp.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * 我的钱包：虚拟账户余额、演示环境充值、收支流水
 * 余额始终以后端 /api/users/profile 为准，充值与支付都会产生流水
 */
public class WalletActivity extends AppCompatActivity {

    private TextView tvBalance;
    private TextView tvRule;
    private TextView tvTransactions;
    private EditText etAmount;
    private android.widget.Button btnRecharge;

    private final int[] chipIds = {R.id.chip_10, R.id.chip_20, R.id.chip_50};
    private final double[] chipValues = {10, 20, 50};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_wallet);

        tvBalance = findViewById(R.id.tv_balance);
        tvRule = findViewById(R.id.tv_rule);
        tvTransactions = findViewById(R.id.tv_transactions);
        etAmount = findViewById(R.id.et_recharge_amount);
        btnRecharge = findViewById(R.id.btn_recharge);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        for (int i = 0; i < chipIds.length; i++) {
            final double value = chipValues[i];
            findViewById(chipIds[i]).setOnClickListener(v -> selectChip(value));
        }
        btnRecharge.setOnClickListener(v -> recharge());

        loadBalance();
        loadRules();
        loadTransactions();
    }

    private void selectChip(double value) {
        etAmount.setText(String.format(Locale.CHINA, "%.0f", value));
        etAmount.setSelection(etAmount.getText().length());
        for (int i = 0; i < chipIds.length; i++) {
            TextView chip = findViewById(chipIds[i]);
            boolean selected = chipValues[i] == value;
            chip.setBackgroundResource(selected ? R.drawable.bg_chip_primary : R.drawable.bg_chip);
            chip.setTextColor(getColor(selected ? R.color.primary_dark : R.color.text_primary));
        }
    }

    private void loadBalance() {
        Api.get("/api/users/profile", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    tvBalance.setText(TimeUtil.money(data.optDouble("balance", 0)));
                }
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(WalletActivity.this);
                    return;
                }
                Toast.makeText(WalletActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadRules() {
        Api.get("/api/pricing/rules", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    return;
                }
                String rule = String.format(Locale.CHINA,
                        "计费规则：%.2f 元/%d 分钟，超出后每 %d 分钟 %.2f 元",
                        data.optDouble("basePrice", 1.5), data.optInt("baseMinutes", 30),
                        data.optInt("unitMinutes", 15), data.optDouble("unitPrice", 1));
                double cap = data.optDouble("capPrice", 0);
                if (cap > 0) {
                    rule += String.format(Locale.CHINA, "，单次封顶 %.2f 元", cap);
                }
                double dispatch = data.optDouble("dispatchFee", 0);
                if (dispatch > 0) {
                    rule += String.format(Locale.CHINA, "；围栏外还车另收调度费 %.2f 元", dispatch);
                }
                tvRule.setText(rule);
            }

            @Override
            public void onFail(String message, int code) {
                // 规则加载失败不影响充值，页面保留默认说明
            }
        });
    }

    private void loadTransactions() {
        Api.get("/api/wallet/transactions", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONArray list = res.optJSONArray("data");
                if (list == null || list.length() == 0) {
                    tvTransactions.setText("暂无收支记录");
                    return;
                }
                StringBuilder builder = new StringBuilder();
                int size = Math.min(list.length(), 20);
                for (int i = 0; i < size; i++) {
                    JSONObject tx = list.optJSONObject(i);
                    if (tx == null) {
                        continue;
                    }
                    if (builder.length() > 0) {
                        builder.append("\n");
                    }
                    builder.append(TimeUtil.dateTime(TimeUtil.parse(tx.optString("createTime", ""))))
                            .append("  ")
                            .append(typeName(tx.optString("type", "")))
                            .append("  ")
                            .append(signedMoney(tx.optDouble("amount", 0)))
                            .append("  余额 ")
                            .append(TimeUtil.money(tx.optDouble("balanceAfter", 0)));
                }
                tvTransactions.setText(builder.toString());
            }

            @Override
            public void onFail(String message, int code) {
                tvTransactions.setText("流水加载失败：" + message);
            }
        });
    }

    private String typeName(String type) {
        switch (type) {
            case "RECHARGE":
                return "充值";
            case "PAY":
                return "骑行支付";
            case "REFUND":
                return "退款";
            case "FINE":
                return "调度费";
            default:
                return "账户变动";
        }
    }

    private String signedMoney(double amount) {
        return (amount >= 0 ? "+" : "-") + TimeUtil.money(Math.abs(amount));
    }

    private void recharge() {
        String text = etAmount.getText().toString().trim();
        double amount;
        try {
            amount = Double.parseDouble(text);
        } catch (Exception e) {
            Toast.makeText(this, "请输入充值金额", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount <= 0) {
            Toast.makeText(this, "充值金额必须大于 0", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount > 500) {
            Toast.makeText(this, "单次充值不超过 500 元", Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("amount", String.format(Locale.CHINA, "%.2f", amount));
            body.put("remark", "Android 学生端虚拟充值");
        } catch (Exception e) {
            Toast.makeText(this, "参数无效", Toast.LENGTH_SHORT).show();
            return;
        }

        btnRecharge.setEnabled(false);
        btnRecharge.setText("充值中…");

        Api.post("/api/wallet/recharge", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                btnRecharge.setEnabled(true);
                btnRecharge.setText("确认充值");
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    tvBalance.setText(TimeUtil.money(data.optDouble("balance", 0)));
                }
                etAmount.setText("");
                for (int i = 0; i < chipIds.length; i++) {
                    TextView chip = findViewById(chipIds[i]);
                    chip.setBackgroundResource(R.drawable.bg_chip);
                    chip.setTextColor(getColor(R.color.text_primary));
                }
                Toast.makeText(WalletActivity.this, "充值成功", Toast.LENGTH_SHORT).show();
                loadTransactions();
            }

            @Override
            public void onFail(String message, int code) {
                btnRecharge.setEnabled(true);
                btnRecharge.setText("确认充值");
                if (code == 401) {
                    Session.logout(WalletActivity.this);
                    return;
                }
                Toast.makeText(WalletActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}

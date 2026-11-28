package com.example.bikeuserapp.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.util.ApiClient;
import com.example.bikeuserapp.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** 虚拟钱包：余额、充值与收支流水 */
public class WalletActivity extends AppCompatActivity {

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView tvBalance;
    private TextView tvTransactions;
    private EditText etAmount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wallet);

        tvBalance = findViewById(R.id.tv_balance);
        tvTransactions = findViewById(R.id.tv_transactions);
        etAmount = findViewById(R.id.et_recharge_amount);

        findViewById(R.id.btn_recharge).setOnClickListener(v -> recharge());
        findViewById(R.id.btn_wallet_refresh).setOnClickListener(v -> load());
        load();
    }

    private void load() {
        get("/api/users/profile", body -> {
            try {
                JSONObject res = new JSONObject(body);
                String balance = res.optJSONObject("data") == null ? "0.00" : res.optJSONObject("data").optString("balance", "0.00");
                handler.post(() -> tvBalance.setText("账户余额：¥" + balance));
            } catch (Exception e) {
                handler.post(() -> Toast.makeText(this, "余额解析失败", Toast.LENGTH_SHORT).show());
            }
        });
        get("/api/wallet/transactions", body -> {
            try {
                JSONObject res = new JSONObject(body);
                JSONArray list = res.optJSONArray("data");
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < list.length(); i++) {
                    JSONObject t = list.getJSONObject(i);
                    sb.append(t.optString("createTime", ""))
                            .append("  ").append(t.optString("type", ""))
                            .append("  ").append(t.optString("amount", ""))
                            .append("  余额 ").append(t.optString("balanceAfter", ""))
                            .append('\n');
                }
                handler.post(() -> tvTransactions.setText(sb.length() == 0 ? "暂无流水" : sb.toString()));
            } catch (Exception e) {
                handler.post(() -> tvTransactions.setText("流水加载失败"));
            }
        });
    }

    private void recharge() {
        String text = etAmount.getText().toString().trim();
        double amount;
        try {
            amount = Double.parseDouble(text);
        } catch (Exception e) {
            Toast.makeText(this, "请输入正确金额", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount <= 0) {
            Toast.makeText(this, "金额必须大于0", Toast.LENGTH_SHORT).show();
            return;
        }
        RequestBody body = RequestBody.create(JSON, "{\"amount\":" + amount + ",\"remark\":\"Android端充值\"}");
        Request request = new Request.Builder().url(ApiClient.url("/api/wallet/recharge"))
                .post(body).build();
        ApiClient.client().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                handler.post(() -> Toast.makeText(WalletActivity.this, "充值失败", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String result = response.body().string();
                handler.post(() -> {
                    try {
                        JSONObject res = new JSONObject(result);
                        Toast.makeText(WalletActivity.this, res.optString("msg", "充值完成"), Toast.LENGTH_SHORT).show();
                        etAmount.setText("");
                        load();
                    } catch (Exception e) {
                        Toast.makeText(WalletActivity.this, "充值响应解析失败", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private interface BodyCallback { void onBody(String body); }

    private void get(String path, BodyCallback callback) {
        Request request = new Request.Builder().url(ApiClient.url(path)).get().build();
        ApiClient.client().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onBody("{\"code\":500,\"msg\":\"网络错误\"}");
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                callback.onBody(response.body().string());
            }
        });
    }
}

package com.example.bikeuserapp.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.BuildConfig;
import com.example.bikeuserapp.MainActivity;
import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.ApiClient;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONObject;

/**
 * 登录页：密码登录与验证码登录双标签，协议勾选，错误提示内联展示。
 * 开发环境验证码固定为 123456，后端 /auth/login/code 校验。
 */
public class LoginActivity extends AppCompatActivity {

    private EditText etPhone;
    private EditText etPassword;
    private EditText etCode;
    private LinearLayout rowCode;
    private TextView tabPassword;
    private TextView tabCode;
    private TextView tvError;
    private TextView tvAgreement;
    private TextView tvToRegister;
    private TextView tvServerHint;
    private CheckBox cbAgree;
    private androidx.appcompat.widget.AppCompatButton btnLogin;
    private androidx.appcompat.widget.AppCompatButton btnSendCode;

    private boolean codeMode;
    private int countdown;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_login);

        etPhone = findViewById(R.id.et_phone);
        etPassword = findViewById(R.id.et_password);
        etCode = findViewById(R.id.et_code);
        rowCode = findViewById(R.id.row_code);
        tabPassword = findViewById(R.id.tab_password);
        tabCode = findViewById(R.id.tab_code);
        tvError = findViewById(R.id.tv_error);
        tvAgreement = findViewById(R.id.tv_agreement);
        tvToRegister = findViewById(R.id.tv_to_register);
        tvServerHint = findViewById(R.id.tv_server_hint);
        cbAgree = findViewById(R.id.cb_agree);
        btnLogin = findViewById(R.id.btn_login);
        btnSendCode = findViewById(R.id.btn_send_code);

        tvServerHint.setText("服务地址：" + ApiClient.BASE_URL);

        tabPassword.setOnClickListener(v -> switchMode(false));
        tabCode.setOnClickListener(v -> switchMode(true));
        btnLogin.setOnClickListener(v -> login());
        btnSendCode.setOnClickListener(v -> sendCode());
        tvAgreement.setOnClickListener(v -> showAgreement());
        tvToRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
        });
    }

    private void switchMode(boolean code) {
        codeMode = code;
        tvError.setVisibility(View.GONE);
        tabPassword.setBackgroundResource(code ? 0 : R.drawable.bg_tab_selected);
        tabCode.setBackgroundResource(code ? R.drawable.bg_tab_selected : 0);
        tabPassword.setTextColor(getColor(code ? R.color.text_hint : R.color.text_primary));
        tabCode.setTextColor(getColor(code ? R.color.text_primary : R.color.text_hint));
        tabPassword.setTypeface(null, code ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
        tabCode.setTypeface(null, code ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        etPassword.setVisibility(code ? View.GONE : View.VISIBLE);
        rowCode.setVisibility(code ? View.VISIBLE : View.GONE);
    }

    private void sendCode() {
        String phone = etPhone.getText().toString().trim();
        if (phone.length() != 11) {
            showError("请先输入 11 位手机号");
            return;
        }
        if (countdown > 0) {
            return;
        }
        // 演示环境不接入短信网关，验证码固定 123456
        Toast.makeText(this, "验证码已发送（开发环境 123456）", Toast.LENGTH_LONG).show();
        countdown = 60;
        btnSendCode.setEnabled(false);
        tickCountdown();
    }

    private void tickCountdown() {
        if (countdown <= 0) {
            btnSendCode.setEnabled(true);
            btnSendCode.setText("获取验证码");
            return;
        }
        btnSendCode.setText(countdown + "s 后重发");
        countdown--;
        handler.postDelayed(this::tickCountdown, 1000);
    }

    private void login() {
        String phone = etPhone.getText().toString().trim();
        if (phone.length() != 11) {
            showError("请输入 11 位手机号");
            return;
        }
        if (!cbAgree.isChecked()) {
            showError("请先阅读并勾选用户协议");
            return;
        }

        JSONObject body = new JSONObject();
        String path;
        if (codeMode) {
            String code = etCode.getText().toString().trim();
            if (code.length() != 6) {
                showError("请输入 6 位验证码");
                return;
            }
            path = "/auth/login/code";
            try {
                body.put("phone", phone);
                body.put("verifyCode", code);
            } catch (Exception e) {
                showError("参数无效");
                return;
            }
        } else {
            String password = etPassword.getText().toString().trim();
            if (password.length() < 6) {
                showError("请输入至少 6 位密码");
                return;
            }
            path = "/auth/login";
            try {
                body.put("phone", phone);
                body.put("password", password);
            } catch (Exception e) {
                showError("参数无效");
                return;
            }
        }

        tvError.setVisibility(View.GONE);
        btnLogin.setEnabled(false);
        btnLogin.setText("登录中…");

        Api.post(path, body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                btnLogin.setEnabled(true);
                btnLogin.setText("登录");
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    showError("登录响应缺少用户信息");
                    return;
                }
                Session.saveLogin(data);
                Toast.makeText(LoginActivity.this, "登录成功", Toast.LENGTH_SHORT).show();
                Session.routeAfterLogin(LoginActivity.this, MainActivity.class, CampusAuthActivity.class);
            }

            @Override
            public void onFail(String error, int code) {
                btnLogin.setEnabled(true);
                btnLogin.setText("登录");
                showError(TextUtils.isEmpty(error) ? "登录失败，请稍后重试" : error);
            }
        });
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }

    private void showAgreement() {
        new AlertDialog.Builder(this)
                .setTitle("用户协议与隐私政策")
                .setMessage("本系统用于校园共享单车调度管理教学演示。登录即表示同意平台按最小必要原则收集手机号、姓名、学号/工号、校园身份类型与骑行定位，仅用于校园身份认证、扫码开锁与电子围栏还车校验。\n\n"
                        + "骑行轨迹仅保存在本机，用于订单详情回放与骑行统计；虚拟账户为演示数据，不涉及真实支付。")
                .setPositiveButton("我知道了", null)
                .show();
    }
}

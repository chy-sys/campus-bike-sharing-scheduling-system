package com.example.bikeuserapp.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONObject;

/**
 * 注册页：手机号 + 用户名 + 密码 + 验证码；开发环境验证码固定 123456
 */
public class RegisterActivity extends AppCompatActivity {

    private EditText etPhone;
    private EditText etUsername;
    private EditText etPassword;
    private EditText etVerifyCode;
    private TextView tvError;
    private androidx.appcompat.widget.AppCompatButton btnRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_register);

        etPhone = findViewById(R.id.et_reg_phone);
        etUsername = findViewById(R.id.et_reg_username);
        etPassword = findViewById(R.id.et_reg_password);
        etVerifyCode = findViewById(R.id.et_reg_verify_code);
        tvError = findViewById(R.id.tv_reg_error);
        btnRegister = findViewById(R.id.btn_register);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.tv_to_login).setOnClickListener(v -> finish());
        btnRegister.setOnClickListener(v -> register());
    }

    private void register() {
        String phone = etPhone.getText().toString().trim();
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String verifyCode = etVerifyCode.getText().toString().trim();

        if (phone.length() != 11) {
            error("请输入 11 位手机号");
            return;
        }
        if (username.isEmpty()) {
            error("请输入用户名");
            return;
        }
        if (password.length() < 6) {
            error("密码至少 6 位");
            return;
        }
        if (verifyCode.length() != 6) {
            error("请输入 6 位验证码（开发环境 123456）");
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("phone", phone);
            body.put("password", password);
            body.put("username", username);
            body.put("verifyCode", verifyCode);
        } catch (Exception e) {
            error("参数无效");
            return;
        }

        tvError.setVisibility(View.GONE);
        btnRegister.setEnabled(false);
        btnRegister.setText("注册中…");

        Api.post("/auth/register", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                Toast.makeText(RegisterActivity.this, "注册成功，请登录", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onFail(String message, int code) {
                btnRegister.setEnabled(true);
                btnRegister.setText("注册");
                error(message);
            }
        });
    }

    private void error(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }
}

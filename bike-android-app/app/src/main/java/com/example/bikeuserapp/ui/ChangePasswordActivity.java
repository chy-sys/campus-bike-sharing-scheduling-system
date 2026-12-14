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

import org.json.JSONObject;

/**
 * 修改密码：修改成功后清除本地登录态，强制使用新密码重新登录
 */
public class ChangePasswordActivity extends AppCompatActivity {

    private EditText etOld;
    private EditText etNew;
    private EditText etConfirm;
    private TextView tvError;
    private android.widget.Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_change_password);

        etOld = findViewById(R.id.et_old_password);
        etNew = findViewById(R.id.et_new_password);
        etConfirm = findViewById(R.id.et_confirm_password);
        tvError = findViewById(R.id.tv_error);
        btnSave = findViewById(R.id.btn_save);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> submit());
    }

    private void submit() {
        String oldPassword = etOld.getText().toString().trim();
        String newPassword = etNew.getText().toString().trim();
        String confirm = etConfirm.getText().toString().trim();

        if (oldPassword.length() < 6) {
            showError("请输入原密码（至少 6 位）");
            return;
        }
        if (newPassword.length() < 6) {
            showError("新密码至少 6 位");
            return;
        }
        if (newPassword.equals(oldPassword)) {
            showError("新密码不能与原密码相同");
            return;
        }
        if (!newPassword.equals(confirm)) {
            showError("两次输入的新密码不一致");
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("oldPassword", oldPassword);
            body.put("newPassword", newPassword);
        } catch (Exception e) {
            showError("参数无效");
            return;
        }

        hideError();
        btnSave.setEnabled(false);
        btnSave.setText("提交中…");

        Api.put("/api/users/password", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                btnSave.setEnabled(true);
                btnSave.setText("确认修改");
                Toast.makeText(ChangePasswordActivity.this, "密码已修改，请重新登录", Toast.LENGTH_LONG).show();
                Session.logout(ChangePasswordActivity.this);
            }

            @Override
            public void onFail(String message, int code) {
                btnSave.setEnabled(true);
                btnSave.setText("确认修改");
                if (code == 401) {
                    Session.logout(ChangePasswordActivity.this);
                    return;
                }
                showError(message);
            }
        });
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        tvError.setVisibility(View.GONE);
    }
}

package com.example.bikeuserapp.ui;

import android.os.Bundle;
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
 * 个人资料：仅支持修改用户名，手机号与校园认证信息只读展示
 */
public class EditProfileActivity extends AppCompatActivity {

    private EditText etUsername;
    private TextView tvPhone;
    private TextView tvCampusInfo;
    private android.widget.Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_edit_profile);

        etUsername = findViewById(R.id.et_username);
        tvPhone = findViewById(R.id.tv_phone);
        tvCampusInfo = findViewById(R.id.tv_campus_info);
        btnSave = findViewById(R.id.btn_save);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> save());

        etUsername.setText(Session.userName());
        tvPhone.setText(Session.maskedPhone());
        tvCampusInfo.setText(Session.campusSummary());
    }

    private void save() {
        String username = etUsername.getText().toString().trim();
        if (username.isEmpty()) {
            Toast.makeText(this, "请输入用户名", Toast.LENGTH_SHORT).show();
            return;
        }
        if (username.length() > 20) {
            Toast.makeText(this, "用户名不超过 20 个字", Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("username", username);
        } catch (Exception e) {
            Toast.makeText(this, "参数无效", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSave.setEnabled(false);
        btnSave.setText("保存中…");

        Api.put("/api/users/profile", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                btnSave.setEnabled(true);
                btnSave.setText("保存资料");
                SpUtil.putString(SpUtil.KEY_USER_NAME, username);
                Toast.makeText(EditProfileActivity.this, "资料已保存", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onFail(String message, int code) {
                btnSave.setEnabled(true);
                btnSave.setText("保存资料");
                if (code == 401) {
                    Session.logout(EditProfileActivity.this);
                    return;
                }
                Toast.makeText(EditProfileActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}

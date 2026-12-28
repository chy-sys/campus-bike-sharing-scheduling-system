package com.example.bikeuserapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.MainActivity;
import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONObject;

/**
 * 校园身份认证页：姓名、学号/工号与身份类型，认证结果完全由服务端返回。
 */
public class CampusAuthActivity extends AppCompatActivity {

    private static final String[] CAMPUS_TYPES = {"学生", "教职工"};

    private EditText etCampusNo;
    private EditText etName;
    private Spinner spCampusType;
    private TextView tvError;
    private TextView tvStatus;
    private androidx.appcompat.widget.AppCompatButton btnSubmit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        if (Session.isCampusVerified()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_campus_auth);

        etName = findViewById(R.id.et_name);
        etCampusNo = findViewById(R.id.et_campus_no);
        spCampusType = findViewById(R.id.sp_campus_type);
        tvError = findViewById(R.id.tv_auth_error);
        tvStatus = findViewById(R.id.tv_auth_status);
        btnSubmit = findViewById(R.id.btn_submit_auth);

        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, CAMPUS_TYPES);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCampusType.setAdapter(typeAdapter);

        findViewById(R.id.tv_back).setOnClickListener(v -> Session.logout(this));
        btnSubmit.setOnClickListener(v -> submit());
    }

    private void submit() {
        String name = etName.getText().toString().trim();
        String campusNo = etCampusNo.getText().toString().trim();
        String campusType = spCampusType.getSelectedItemPosition() == 1 ? "TEACHER" : "STUDENT";

        if (name.length() < 2) {
            error("请输入真实姓名");
            return;
        }
        if (campusNo.isEmpty()) {
            error("请输入学号/工号");
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("name", name);
            body.put("campusNo", campusNo);
            body.put("campusType", campusType);
        } catch (Exception e) {
            error("参数无效");
            return;
        }

        tvError.setVisibility(View.GONE);
        tvStatus.setVisibility(View.GONE);
        btnSubmit.setEnabled(false);
        btnSubmit.setText("认证中…");

        Api.post("/api/users/campus-auth", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    resetSubmit();
                    error("认证响应缺少用户信息");
                    return;
                }
                Session.applyProfile(data);
                if (!Session.isCampusVerified()) {
                    resetSubmit();
                    error("服务端尚未确认校园身份，请稍后重试");
                    return;
                }
                tvStatus.setText("校园身份认证成功\n" + Session.campusSummary());
                tvStatus.setVisibility(View.VISIBLE);
                Toast.makeText(CampusAuthActivity.this, "校园身份认证成功", Toast.LENGTH_SHORT).show();
                Session.routeAfterLogin(CampusAuthActivity.this, MainActivity.class,
                        CampusAuthActivity.class);
            }

            @Override
            public void onFail(String message, int code) {
                resetSubmit();
                if (code == 401) {
                    Session.logout(CampusAuthActivity.this);
                    return;
                }
                error(message);
            }
        });
    }

    private void resetSubmit() {
        btnSubmit.setEnabled(true);
        btnSubmit.setText("提交认证");
        tvStatus.setVisibility(View.GONE);
    }

    private void error(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

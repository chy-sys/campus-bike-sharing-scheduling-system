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
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

/**
 * 校园认证页：学号、姓名、学院；演示环境由后台模拟审核，提交后立即通过。
 */
public class CampusAuthActivity extends AppCompatActivity {

    private static final String[] COLLEGES = {
            "软件与信息安全学院", "计算机与电子信息学院", "机械工程学院", "土木建筑工程学院",
            "商学院", "外国语学院", "数学与统计学院", "其他学院"
    };

    private EditText etStudentNo;
    private EditText etRealName;
    private Spinner spCollege;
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

        etStudentNo = findViewById(R.id.et_student_no);
        etRealName = findViewById(R.id.et_real_name);
        spCollege = findViewById(R.id.sp_college);
        tvError = findViewById(R.id.tv_auth_error);
        tvStatus = findViewById(R.id.tv_auth_status);
        btnSubmit = findViewById(R.id.btn_submit_auth);

        ArrayAdapter<String> collegeAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, COLLEGES);
        collegeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCollege.setAdapter(collegeAdapter);

        findViewById(R.id.tv_back).setOnClickListener(v -> Session.logout(this));
        btnSubmit.setOnClickListener(v -> submit());
    }

    private void submit() {
        String studentNo = etStudentNo.getText().toString().trim();
        String realName = etRealName.getText().toString().trim();
        String college = (String) spCollege.getSelectedItem();

        if (studentNo.length() < 6) {
            error("请输入正确的学号");
            return;
        }
        if (realName.length() < 2) {
            error("请输入真实姓名");
            return;
        }
        if (college == null) {
            error("请选择所在学院");
            return;
        }

        tvError.setVisibility(View.GONE);
        btnSubmit.setEnabled(false);
        btnSubmit.setText("提交审核中…");

        // 演示环境：后台模拟审核，0.8 秒后返回通过
        tvStatus.setText("审核状态：待审核");
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.postDelayed(() -> {
            Session.saveCampus(studentNo, realName, college);
            tvStatus.setText("审核状态：审核通过（模拟）\n学号 " + studentNo + " · " + college
                    + "\n即将进入首页…");
            btnSubmit.setText("审核通过");
            tvStatus.postDelayed(() -> {
                startActivity(new Intent(CampusAuthActivity.this, MainActivity.class));
                finish();
            }, 700);
        }, 800);
    }

    private void error(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

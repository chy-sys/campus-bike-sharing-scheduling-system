package com.example.bikeuserapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONObject;

/**
 * 我的：账号信息、虚拟账户余额、认证状态与各功能入口
 */
public class ProfileActivity extends AppCompatActivity {

    private TextView tvAvatar;
    private TextView tvName;
    private TextView tvCampusTag;
    private TextView tvPhone;
    private TextView tvCampusInfo;
    private TextView tvBalance;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_profile);

        tvAvatar = findViewById(R.id.tv_avatar);
        tvName = findViewById(R.id.tv_name);
        tvCampusTag = findViewById(R.id.tv_campus_tag);
        tvPhone = findViewById(R.id.tv_phone);
        tvCampusInfo = findViewById(R.id.tv_campus_info);
        tvBalance = findViewById(R.id.tv_balance);

        BottomNav.bind(this, BottomNav.TAB_PROFILE);

        findViewById(R.id.btn_recharge).setOnClickListener(v ->
                startActivity(new Intent(this, WalletActivity.class)));
        findViewById(R.id.cell_repairs).setOnClickListener(v ->
                startActivity(new Intent(this, MyRepairsActivity.class)));
        findViewById(R.id.cell_stats).setOnClickListener(v ->
                startActivity(new Intent(this, StatsActivity.class)));
        findViewById(R.id.cell_profile).setOnClickListener(v ->
                startActivity(new Intent(this, EditProfileActivity.class)));
        findViewById(R.id.cell_password).setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));
        findViewById(R.id.cell_settings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.cell_agreement).setOnClickListener(v -> showAgreement());

        // 未完成校园认证时，点击认证信息直接进入认证页
        tvCampusInfo.setOnClickListener(v -> {
            if (!Session.isCampusVerified()) {
                startActivity(new Intent(this, CampusAuthActivity.class));
            }
        });

        findViewById(R.id.btn_logout).setOnClickListener(v -> confirmLogout());

        TextView tvVersion = findViewById(R.id.tv_version);
        tvVersion.setText("校园单车 v" + SettingsActivity.versionName(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderLocal();
        loadProfile();
    }

    /** 先用本地缓存渲染，避免网络慢时页面空白 */
    private void renderLocal() {
        String name = Session.userName();
        tvName.setText(name.isEmpty() ? "同学" : name);
        tvAvatar.setText(name.isEmpty() ? "同" : name.substring(0, 1));
        tvPhone.setText(Session.maskedPhone());

        tvCampusTag.setText(Session.isCampusVerified() ? "已认证" : "待认证");
        tvCampusTag.setBackgroundResource(Session.isCampusVerified()
                ? R.drawable.bg_tag_green : R.drawable.bg_tag_orange);
        tvCampusTag.setTextColor(getColor(Session.isCampusVerified()
                ? R.color.primary_dark : R.color.warning));
        tvCampusInfo.setText(Session.campusSummary());
    }

    private void loadProfile() {
        Api.get("/api/users/profile", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data == null) {
                    return;
                }
                String name = data.optString("username", "");
                String phone = data.optString("phone", "");
                if (!name.isEmpty()) {
                    SpUtil.putString(SpUtil.KEY_USER_NAME, name);
                }
                if (!phone.isEmpty()) {
                    SpUtil.putString(SpUtil.KEY_PHONE, phone);
                }
                tvName.setText(name.isEmpty() ? "同学" : name);
                tvAvatar.setText(name.isEmpty() ? "同" : name.substring(0, 1));
                tvPhone.setText(Session.maskedPhone());
                tvBalance.setText("¥" + TimeUtil.money(data.optDouble("balance", 0)));
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(ProfileActivity.this);
                    return;
                }
                Toast.makeText(ProfileActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showAgreement() {
        new AlertDialog.Builder(this)
                .setTitle("用户协议与隐私政策")
                .setMessage("1. 仅限本校师生骑行，需完成学号认证后使用。\n"
                        + "2. 骑行结束后须将车辆停入校园电子围栏内的站点；在禁停区还车将另收调度费。\n"
                        + "3. 费用按起步价 + 超时计费，单次封顶，明细可在订单详情查看。\n"
                        + "4. 报修与申诉请通过「我的报修」提交，处理结果可在工单详情查看。")
                .setPositiveButton("我知道了", null)
                .show();
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("退出登录")
                .setMessage("退出后需重新登录才能扫码骑行，确定退出吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("退出", (dialog, which) -> Session.logout(this))
                .show();
    }
}

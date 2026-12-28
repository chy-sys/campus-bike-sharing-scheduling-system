package com.example.bikeuserapp.ui;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.TrackStore;

/**
 * 设置：密码、协议、关于、本地轨迹缓存与退出登录
 */
public class SettingsActivity extends AppCompatActivity {

    private TextView tvTrackSize;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_settings);

        tvTrackSize = findViewById(R.id.tv_track_size);
        tvTrackSize.setText(TrackStore.cacheSummary());

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.cell_password).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, ChangePasswordActivity.class)));
        findViewById(R.id.cell_agreement).setOnClickListener(v -> showAgreement());
        findViewById(R.id.cell_about).setOnClickListener(v -> showAbout());
        findViewById(R.id.cell_clear_track).setOnClickListener(v -> confirmClearTrack());
        findViewById(R.id.btn_logout).setOnClickListener(v -> confirmLogout());

        TextView tvVersion = findViewById(R.id.tv_version);
        tvVersion.setText("v" + versionName(this));
        TextView tvAbout = findViewById(R.id.tv_about);
        tvAbout.setText("校园共享单车调度管理系统 · 用户端\nv" + versionName(this));
    }

    static String versionName(android.content.Context context) {
        try {
            return context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }

    private void showAgreement() {
        new AlertDialog.Builder(this)
                .setTitle("用户协议与隐私政策")
                .setMessage("1. 仅限本校师生骑行，所有用户均需完成校园身份认证后使用。\n"
                        + "2. 骑行结束后须将车辆停入校园电子围栏内的站点；在禁停区还车将另收调度费。\n"
                        + "3. 费用按起步价 + 超时计费，单次封顶，明细可在订单详情查看。\n"
                        + "4. 报修与申诉请通过「我的报修」提交，处理结果可在工单详情查看。")
                .setPositiveButton("我知道了", null)
                .show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("关于系统")
                .setMessage("校园共享单车调度管理系统 · 用户端\n版本 v" + versionName(this)
                        + "\n\n提供扫码开锁、骑行计费、站点还车、订单查询与报修申诉等能力。")
                .setPositiveButton("关闭", null)
                .show();
    }

    private void confirmClearTrack() {
        new AlertDialog.Builder(this)
                .setTitle("清除本地轨迹缓存")
                .setMessage("清除后历史订单的轨迹回放与骑行里程将不再显示，确定清除吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清除", (dialog, which) -> {
                    TrackStore.clearAll(this);
                    tvTrackSize.setText(TrackStore.cacheSummary());
                    Toast.makeText(this, "本地轨迹缓存已清除", Toast.LENGTH_SHORT).show();
                })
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

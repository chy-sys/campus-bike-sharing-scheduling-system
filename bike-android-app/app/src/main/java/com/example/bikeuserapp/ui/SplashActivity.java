package com.example.bikeuserapp.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.MainActivity;
import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 启动页：展示标志、申请定位/相机/通知权限，并对本地 JWT 做一次静默校验。
 * 校验通过后按校园认证状态进入首页或认证页；令牌失效回到登录页。
 */
public class SplashActivity extends AppCompatActivity {

    private static final long MIN_DISPLAY_MS = 1100;

    private TextView tvTip;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private long startAt;
    private boolean permissionDone;
    private boolean profileDone;
    private boolean routed;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        permissionDone = true;
                        if (!Session.isLoggedIn()) {
                            routeToLogin();
                        } else {
                            tryRoute();
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_splash);
        tvTip = findViewById(R.id.tv_splash_tip);
        startAt = System.currentTimeMillis();

        requestRuntimePermissions();

        if (!Session.isLoggedIn()) {
            profileDone = true;
            tvTip.setText("准备登录…");
            if (permissionDone) {
                routeToLogin();
            }
            return;
        }

        tvTip.setText("正在校验登录状态…");
        Api.get("/api/users/profile", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    SpUtil.putString(SpUtil.KEY_USER_NAME, data.optString("username", Session.userName()));
                    SpUtil.putString(SpUtil.KEY_PHONE, data.optString("phone", Session.phone()));
                    SpUtil.putInt(SpUtil.KEY_ROLE, data.optInt("role", 0));
                }
                profileDone = true;
                tryRoute();
            }

            @Override
            public void onFail(String msg, int code) {
                profileDone = true;
                if (code == 401) {
                    SpUtil.clear();
                    routeToLogin();
                    return;
                }
                // 后端暂时不可达时允许使用本地登录态进入，页面会提示网络异常
                tvTip.setText("网络不可用，使用本地登录态进入");
                tryRoute();
            }
        });
    }

    private void requestRuntimePermissions() {
        List<String> permissions = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
            permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.CAMERA);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS);
        }

        if (permissions.isEmpty()) {
            permissionDone = true;
            return;
        }
        permissionLauncher.launch(permissions.toArray(new String[0]));
    }

    private void tryRoute() {
        if (!permissionDone || !profileDone || routed) {
            return;
        }
        long wait = Math.max(0, MIN_DISPLAY_MS - (System.currentTimeMillis() - startAt));
        handler.postDelayed(this::route, wait);
        routed = true;
    }

    private void route() {
        if (!Session.isLoggedIn()) {
            routeToLogin();
            return;
        }
        if (!Session.isCampusVerified()) {
            startActivity(new Intent(this, CampusAuthActivity.class));
        } else {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }

    private void routeToLogin() {
        if (routed) {
            return;
        }
        long wait = Math.max(0, MIN_DISPLAY_MS - (System.currentTimeMillis() - startAt));
        handler.postDelayed(() -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        }, wait);
        routed = true;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}

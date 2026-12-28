package com.example.bikeuserapp.util;

import android.app.Activity;
import android.content.Intent;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.ui.LoginActivity;

import org.json.JSONObject;

/**
 * 登录态与校园身份认证信息：JWT、用户资料与校园字段统一从本地读取
 */
public final class Session {

    private Session() {
    }

    public static boolean isLoggedIn() {
        return !SpUtil.getString(SpUtil.KEY_TOKEN, "").isEmpty();
    }

    public static String userName() {
        return SpUtil.getString(SpUtil.KEY_USER_NAME, "同学");
    }

    public static String phone() {
        return SpUtil.getString(SpUtil.KEY_PHONE, "");
    }

    public static int role() {
        return SpUtil.getInt(SpUtil.KEY_ROLE, 0);
    }

    public static void saveLogin(JSONObject data) {
        SpUtil.putString(SpUtil.KEY_TOKEN, data.optString("token", ""));
        applyProfile(data);
    }

    /** 登录与 profile 共用：校园状态以服务端 User JSON 为唯一依据 */
    public static void applyProfile(JSONObject data) {
        if (data == null) {
            return;
        }
        long userId = data.optLong("userId", data.optLong("id", 0));
        if (userId > 0) {
            SpUtil.putString(SpUtil.KEY_USER_ID, String.valueOf(userId));
        }
        String username = data.optString("username", "");
        if (username.isEmpty()) {
            username = data.optString("userName", "");
        }
        if (!username.isEmpty()) {
            SpUtil.putString(SpUtil.KEY_USER_NAME, username);
        }
        if (data.has("phone")) {
            SpUtil.putString(SpUtil.KEY_PHONE, data.optString("phone", ""));
        }
        if (data.has("role")) {
            SpUtil.putInt(SpUtil.KEY_ROLE, data.optInt("role", 0));
        }

        String status = data.optString("campusAuthStatus", "UNVERIFIED");
        SpUtil.putString(SpUtil.KEY_CAMPUS_AUTH_STATUS,
                "VERIFIED".equals(status) ? "VERIFIED" : "UNVERIFIED");
        SpUtil.putString(SpUtil.KEY_CAMPUS_TYPE, data.optString("campusType", ""));
        SpUtil.putString(SpUtil.KEY_CAMPUS_NO_MASKED, data.optString("campusNoMasked", ""));
        SpUtil.putString(SpUtil.KEY_CAMPUS_NAME, data.optString("campusName", ""));
        SpUtil.putString(SpUtil.KEY_CAMPUS_VERIFIED_AT, data.optString("campusVerifiedAt", ""));
    }

    public static boolean isCampusVerified() {
        return "VERIFIED".equals(SpUtil.getString(SpUtil.KEY_CAMPUS_AUTH_STATUS, "UNVERIFIED"));
    }

    public static String campusType() {
        return SpUtil.getString(SpUtil.KEY_CAMPUS_TYPE, "");
    }

    public static String campusNoMasked() {
        return SpUtil.getString(SpUtil.KEY_CAMPUS_NO_MASKED, "");
    }

    public static String campusName() {
        return SpUtil.getString(SpUtil.KEY_CAMPUS_NAME, "");
    }

    public static String campusVerifiedAt() {
        return SpUtil.getString(SpUtil.KEY_CAMPUS_VERIFIED_AT, "");
    }

    /** 认证摘要：仅展示服务端返回的掩码编号与认证资料 */
    public static String campusSummary() {
        if (!isCampusVerified()) {
            return "未完成校园身份认证";
        }
        StringBuilder summary = new StringBuilder();
        if (!campusName().isEmpty()) {
            summary.append(campusName());
        }
        String type = "STUDENT".equals(campusType()) ? "学生"
                : "TEACHER".equals(campusType()) ? "教职工" : "";
        if (!type.isEmpty()) {
            if (summary.length() > 0) {
                summary.append(" · ");
            }
            summary.append(type);
        }
        if (!campusNoMasked().isEmpty()) {
            if (summary.length() > 0) {
                summary.append("\n");
            }
            summary.append("TEACHER".equals(campusType()) ? "工号 " : "学号 ")
                    .append(campusNoMasked());
        }
        if (!campusVerifiedAt().isEmpty()) {
            if (summary.length() > 0) {
                summary.append("\n");
            }
            summary.append("认证时间 ").append(campusVerifiedAt());
        }
        return summary.length() == 0 ? "校园身份已认证" : summary.toString();
    }

    public static String maskedPhone() {
        String phone = phone();
        if (phone.length() >= 7) {
            return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
        }
        return phone;
    }

    public static void logout(Activity activity) {
        SpUtil.clear();
        Intent intent = new Intent(activity, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }

    /** 跳转逻辑：已认证进首页，未认证先补校园身份 */
    public static void routeAfterLogin(Activity activity, Class<?> homeClass, Class<?> campusClass) {
        if (isCampusVerified()) {
            activity.startActivity(new Intent(activity, homeClass));
        } else {
            activity.startActivity(new Intent(activity, campusClass));
        }
        activity.finish();
    }

    public static int avatarColor() {
        return R.color.primary_light;
    }
}

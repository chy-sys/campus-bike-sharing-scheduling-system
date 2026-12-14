package com.example.bikeuserapp.util;

import android.app.Activity;
import android.content.Intent;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.ui.LoginActivity;

import org.json.JSONObject;

/**
 * 登录态与校园认证信息：JWT、用户资料、学号姓名学院统一从本地读取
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
        SpUtil.putString(SpUtil.KEY_USER_ID, String.valueOf(data.optLong("userId", 0)));
        SpUtil.putString(SpUtil.KEY_USER_NAME, data.optString("userName", ""));
        SpUtil.putString(SpUtil.KEY_PHONE, data.optString("phone", ""));
        SpUtil.putInt(SpUtil.KEY_ROLE, data.optInt("role", 0));
    }

    public static boolean isCampusVerified() {
        return SpUtil.getBoolean(SpUtil.KEY_CAMPUS_VERIFIED, false);
    }

    public static void saveCampus(String studentNo, String realName, String college) {
        SpUtil.putString(SpUtil.KEY_STUDENT_NO, studentNo);
        SpUtil.putString(SpUtil.KEY_REAL_NAME, realName);
        SpUtil.putString(SpUtil.KEY_COLLEGE, college);
        SpUtil.putBoolean(SpUtil.KEY_CAMPUS_VERIFIED, true);
    }

    public static String studentNo() {
        return SpUtil.getString(SpUtil.KEY_STUDENT_NO, "");
    }

    public static String realName() {
        return SpUtil.getString(SpUtil.KEY_REAL_NAME, "");
    }

    public static String college() {
        return SpUtil.getString(SpUtil.KEY_COLLEGE, "");
    }

    /** 认证摘要：学号 · 学院；未认证时返回提示文案 */
    public static String campusSummary() {
        if (!isCampusVerified()) {
            return "未完成校园认证";
        }
        String no = studentNo();
        String college = college();
        if (no.isEmpty()) {
            return college;
        }
        return "学号 " + no + (college.isEmpty() ? "" : " · " + college);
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

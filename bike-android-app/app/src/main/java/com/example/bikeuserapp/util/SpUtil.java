package com.example.bikeuserapp.util;

import android.content.Context;
import android.content.SharedPreferences;

public class SpUtil {
    private static final String SP_NAME = "bike_sp";
    private static SharedPreferences sp;

    //初始化
    public static void init(Context context){
        if(sp == null){
            sp = context.getApplicationContext().getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
        }
    }

    //保存字符串
    public static void putString(String key,String value){
        sp.edit().putString(key,value).apply();
    }

    //读取字符串
    public static String getString(String key,String defValue){
        return sp.getString(key,defValue);
    }

    //保存整数
    public static void putInt(String key,int value){
        sp.edit().putInt(key,value).apply();
    }

    //读取整数
    public static int getInt(String key,int defValue){
        return sp.getInt(key,defValue);
    }

    //保存布尔值
    public static void putBoolean(String key,boolean value){
        sp.edit().putBoolean(key,value).apply();
    }

    //读取布尔值
    public static boolean getBoolean(String key,boolean defValue){
        return sp.getBoolean(key,defValue);
    }

    //删除单个键
    public static void remove(String key){
        sp.edit().remove(key).apply();
    }

    //删除指定前缀的全部键（清理本地轨迹缓存）
    public static void removeStartingWith(String prefix){
        SharedPreferences.Editor editor = sp.edit();
        for(String key : sp.getAll().keySet()){
            if(key.startsWith(prefix)){
                editor.remove(key);
            }
        }
        editor.apply();
    }

    //统计指定前缀的缓存：返回 {条数, 字节数}，用于设置页展示轨迹缓存大小
    public static int[] sizeOfStartingWith(String prefix){
        int count = 0;
        int bytes = 0;
        for(java.util.Map.Entry<String, ?> entry : sp.getAll().entrySet()){
            if(entry.getKey().startsWith(prefix) && entry.getValue() instanceof String){
                count++;
                bytes += ((String) entry.getValue()).length();
            }
        }
        return new int[]{count, bytes};
    }

    //清除全部（退出登录的时候调用）
    public static void clear(){
        SharedPreferences.Editor editor = sp.edit(); //拿到编辑器
        editor.clear(); //标记全部清空
        editor.apply(); //提交改动，写到本地
    }
    /*public static void clear(){
        sp.edit().clear().apply();}
*/
    //常量key，统一管理key名字，防止写错
    public static final String KEY_TOKEN = "token";
    public static final String KEY_USER_ID = "userId";
    public static final String KEY_USER_NAME = "userName";
    public static final String KEY_PHONE = "phone";
    public static final String KEY_ROLE = "role";

    // 校园身份认证（状态与资料均来自服务端）
    public static final String KEY_CAMPUS_AUTH_STATUS = "campusAuthStatus";
    public static final String KEY_CAMPUS_TYPE = "campusType";
    public static final String KEY_CAMPUS_NO_MASKED = "campusNoMasked";
    public static final String KEY_CAMPUS_NAME = "campusName";
    public static final String KEY_CAMPUS_VERIFIED_AT = "campusVerifiedAt";

}
package com.example.bikeuserapp.util;

import com.example.bikeuserapp.BuildConfig;

import okhttp3.OkHttpClient;
import okhttp3.Request;

/**
 * 统一的接口访问入口：集中管理后端地址，并自动为请求附加 JWT
 */
public class ApiClient {

    /** 后端地址统一在 bike-android-app/gradle.properties 的 backendBaseUrl 中配置 */
    public static final String BASE_URL = normalizeBaseUrl(BuildConfig.BACKEND_BASE_URL);

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .addInterceptor(chain -> {
                Request original = chain.request();
                String token = SpUtil.getString(SpUtil.KEY_TOKEN, "");
                if (token == null || token.isEmpty()) {
                    return chain.proceed(original);
                }
                Request authorized = original.newBuilder()
                        .header("Authorization", "Bearer " + token)
                        .build();
                return chain.proceed(authorized);
            })
            .build();

    public static OkHttpClient client() {
        return CLIENT;
    }

    public static String url(String path) {
        return BASE_URL + (path.startsWith("/") ? path : "/" + path);
    }

    private static String normalizeBaseUrl(String url) {
        String normalized = url == null ? "" : url.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}

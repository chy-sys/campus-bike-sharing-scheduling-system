package com.example.bikeuserapp.util;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 统一网络请求封装：解析 {code,msg,data}，回调切回主线程。
 * 开锁请求的超时由 ApiClient 统一设为 8 秒，符合弱网处理要求。
 */
public final class Api {

    public interface Resp {
        /** code == 200，res 为完整响应体，data 由调用方按需读取 */
        void onOk(JSONObject res, String msg);

        /** 网络异常、解析失败或业务失败；code == -1 表示网络异常 */
        void onFail(String msg, int code);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private Api() {
    }

    public static void get(String path, Resp resp) {
        send("GET", path, null, resp);
    }

    public static void post(String path, JSONObject body, Resp resp) {
        send("POST", path, body, resp);
    }

    public static void put(String path, JSONObject body, Resp resp) {
        send("PUT", path, body, resp);
    }

    private static void send(String method, String path, JSONObject body, Resp resp) {
        Request.Builder builder = new Request.Builder().url(ApiClient.url(path));
        if ("GET".equals(method)) {
            builder.get();
        } else {
            RequestBody requestBody = RequestBody.create(body == null ? "{}" : body.toString(), JSON);
            builder.method(method, requestBody);
        }

        ApiClient.client().newCall(builder.build()).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                MAIN.post(() -> resp.onFail("网络连接失败，请检查网络后重试", -1));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String text = response.body() == null ? "" : response.body().string();
                response.close();

                JSONObject parsed = null;
                try {
                    parsed = new JSONObject(text);
                } catch (Exception ignored) {
                    // 非 JSON 响应在下面统一提示解析失败
                }

                final JSONObject res = parsed;
                MAIN.post(() -> {
                    if (res == null) {
                        resp.onFail("数据解析失败，请稍后重试", -2);
                        return;
                    }
                    int code = res.optInt("code", -3);
                    String msg = res.optString("msg", "请求失败");
                    if (code == 200) {
                        resp.onOk(res, msg);
                    } else {
                        resp.onFail(msg, code);
                    }
                });
            }
        });
    }
}

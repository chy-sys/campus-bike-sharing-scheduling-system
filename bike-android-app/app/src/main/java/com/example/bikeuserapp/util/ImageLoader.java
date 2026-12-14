package com.example.bikeuserapp.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;

/**
 * 极简图片加载：报修照片、车辆照片直接从后端静态目录读取
 */
public final class ImageLoader {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ImageLoader() {
    }

    public static void load(ImageView view, String path) {
        if (view == null || path == null || path.trim().isEmpty()) {
            return;
        }
        String url = path.startsWith("http") ? path
                : ApiClient.BASE_URL + (path.startsWith("/") ? path : "/" + path);
        Request request = new Request.Builder().url(url).get().build();
        ApiClient.client().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful() || response.body() == null) {
                    return;
                }
                byte[] bytes = response.body().bytes();
                Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                MAIN.post(() -> {
                    if (bitmap != null) {
                        view.setImageBitmap(bitmap);
                    }
                });
            }
        });
    }
}

package com.example.bikeuserapp.ui;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.ApiClient;
import com.example.bikeuserapp.util.ImageLoader;
import com.example.bikeuserapp.util.Option;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 订单申诉：对已完成的骑行订单提交申诉（原因类型 + 说明 + 可选附件图）。
 * 对应后端 POST /api/appeals/order/{orderId}
 */
public class AppealActivity extends AppCompatActivity {

    private long orderId;
    private String orderNo = "";

    private Spinner spReasonType;
    private EditText etReason;
    private LinearLayout llPhotos;
    private TextView tvOrderNo;
    private TextView tvPhotoTip;
    private TextView tvError;
    private androidx.appcompat.widget.AppCompatButton btnSubmit;

    private final List<Option> reasonTypes = new ArrayList<>();
    private final List<String> imageUrls = new ArrayList<>();
    private int uploading;

    private File photoFile;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && photoFile != null) {
                    compressAndUpload(photoFile);
                } else {
                    Toast.makeText(this, "已取消拍照", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_appeal);

        tvOrderNo = findViewById(R.id.tv_order_no);
        spReasonType = findViewById(R.id.sp_reason_type);
        etReason = findViewById(R.id.et_reason);
        llPhotos = findViewById(R.id.ll_photos);
        tvPhotoTip = findViewById(R.id.tv_photo_tip);
        tvError = findViewById(R.id.tv_error);
        btnSubmit = findViewById(R.id.btn_submit);

        orderId = getIntent().getLongExtra("orderId", 0);
        orderNo = getIntent().getStringExtra("orderNo");
        tvOrderNo.setText(orderNo == null || orderNo.isEmpty() ? String.valueOf(orderId) : orderNo);

        reasonTypes.add(new Option(1, "计费异常"));
        reasonTypes.add(new Option(2, "关锁异常"));
        reasonTypes.add(new Option(3, "围栏误判"));
        reasonTypes.add(new Option(4, "车辆故障"));
        reasonTypes.add(new Option(5, "其他"));
        android.widget.ArrayAdapter<Option> adapter = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, reasonTypes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spReasonType.setAdapter(adapter);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        btnSubmit.setOnClickListener(v -> submit());

        rebuildPhotos();
    }

    private void takePhoto() {
        if (imageUrls.size() >= 1) {
            Toast.makeText(this, "最多上传 1 张图片", Toast.LENGTH_SHORT).show();
            return;
        }
        File dir = new File(getCacheDir(), "images");
        if (!dir.exists() && !dir.mkdirs()) {
            Toast.makeText(this, "创建缓存目录失败", Toast.LENGTH_SHORT).show();
            return;
        }
        photoFile = new File(dir, "appeal_" + System.currentTimeMillis() + ".jpg");
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
        takePictureLauncher.launch(uri);
    }

    private void compressAndUpload(File source) {
        uploading++;
        updatePhotoTip();
        new Thread(() -> {
            File target = compress(source);
            if (target == null) {
                handler.post(() -> {
                    uploading--;
                    updatePhotoTip();
                    Toast.makeText(this, "图片压缩失败", Toast.LENGTH_SHORT).show();
                });
                return;
            }
            upload(target);
        }).start();
    }

    private File compress(File source) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(source.getAbsolutePath(), options);
            int sample = 1;
            while (options.outWidth / sample > 1280 || options.outHeight / sample > 1280) {
                sample *= 2;
            }
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            Bitmap bitmap = BitmapFactory.decodeFile(source.getAbsolutePath(), options);
            if (bitmap == null) {
                return null;
            }
            File parent = source.getParentFile();
            File target = new File(parent == null ? getCacheDir() : parent,
                    "c_" + source.getName());
            FileOutputStream output = new FileOutputStream(target);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 75, output);
            output.close();
            bitmap.recycle();
            source.delete();
            return target;
        } catch (Exception e) {
            return null;
        }
    }

    private void upload(File file) {
        try {
            byte[] bytes = readBytes(file);
            MultipartBody body = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("file", file.getName(),
                            RequestBody.create(bytes, MediaType.parse("image/jpeg")))
                    .build();
            Request request = new Request.Builder()
                    .url(ApiClient.url("/api/files/upload"))
                    .post(body)
                    .build();
            ApiClient.client().newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, java.io.IOException e) {
                    handler.post(() -> {
                        uploading--;
                        updatePhotoTip();
                        Toast.makeText(AppealActivity.this, "图片上传失败，请检查网络",
                                Toast.LENGTH_SHORT).show();
                    });
                }

                @Override
                public void onResponse(Call call, Response response) {
                    String result;
                    try {
                        result = response.body() == null ? "" : response.body().string();
                    } catch (Exception e) {
                        result = "";
                    }
                    String path = "";
                    try {
                        JSONObject json = new JSONObject(result);
                        if (json.optInt("code", -1) == 200) {
                            path = json.optString("data", "");
                        }
                    } catch (Exception ignored) {
                    }
                    final String url = path;
                    handler.post(() -> {
                        uploading--;
                        if (!url.isEmpty()) {
                            imageUrls.add(url);
                            rebuildPhotos();
                        } else {
                            updatePhotoTip();
                            Toast.makeText(AppealActivity.this, "图片上传失败", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });
        } catch (Exception e) {
            uploading--;
            updatePhotoTip();
            Toast.makeText(this, "图片处理失败", Toast.LENGTH_SHORT).show();
        }
    }

    private byte[] readBytes(File file) throws Exception {
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int offset = 0;
            while (offset < data.length) {
                int read = input.read(data, offset, data.length - offset);
                if (read <= 0) {
                    break;
                }
                offset += read;
            }
            return data;
        }
    }

    private void rebuildPhotos() {
        llPhotos.removeAllViews();
        int size = dp(78);
        for (String url : imageUrls) {
            ImageView imageView = new ImageView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginEnd(dp(8));
            imageView.setLayoutParams(params);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setBackgroundResource(R.drawable.bg_soft);
            ImageLoader.load(imageView, url);
            imageView.setOnLongClickListener(v -> {
                imageUrls.remove(url);
                rebuildPhotos();
                Toast.makeText(this, "已移除图片", Toast.LENGTH_SHORT).show();
                return true;
            });
            llPhotos.addView(imageView);
        }
        if (imageUrls.size() < 1) {
            TextView add = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginEnd(dp(8));
            add.setLayoutParams(params);
            add.setBackgroundResource(R.drawable.bg_soft);
            add.setGravity(Gravity.CENTER);
            add.setText("＋\n图片");
            add.setTextColor(getColor(R.color.text_secondary));
            add.setTextSize(12);
            add.setOnClickListener(v -> takePhoto());
            llPhotos.addView(add);
        }
        updatePhotoTip();
    }

    private void updatePhotoTip() {
        String text = imageUrls.size() >= 1 ? "已添加图片（长按缩略图可移除）" : "未添加图片（可选）";
        if (uploading > 0) {
            text += " · 正在上传…";
        }
        tvPhotoTip.setText(text);
    }

    private void submit() {
        if (orderId <= 0) {
            error("订单信息无效");
            return;
        }
        if (uploading > 0) {
            error("图片还在上传，请稍候再提交");
            return;
        }
        String reason = etReason.getText().toString().trim();
        if (reason.isEmpty()) {
            error("请填写申诉说明");
            return;
        }
        Option type = (Option) spReasonType.getSelectedItem();
        if (type == null) {
            error("请选择申诉原因类型");
            return;
        }

        tvError.setVisibility(View.GONE);
        btnSubmit.setEnabled(false);
        btnSubmit.setText("提交中…");

        JSONObject body = new JSONObject();
        try {
            body.put("reasonType", (int) type.id);
            body.put("reason", reason);
            if (!imageUrls.isEmpty()) {
                body.put("image", imageUrls.get(0));
            }
        } catch (Exception e) {
            error("参数无效");
            btnSubmit.setEnabled(true);
            btnSubmit.setText("提交申诉");
            return;
        }

        Api.post("/api/appeals/order/" + orderId, body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                new AlertDialog.Builder(AppealActivity.this)
                        .setTitle("申诉已提交")
                        .setMessage("申诉已提交，审核结果可在订单详情查看。")
                        .setPositiveButton("完成", (dialog, which) -> finish())
                        .setCancelable(false)
                        .show();
            }

            @Override
            public void onFail(String message, int code) {
                btnSubmit.setEnabled(true);
                btnSubmit.setText("提交申诉");
                if (code == 401) {
                    Session.logout(AppealActivity.this);
                    return;
                }
                error(message);
            }
        });
    }

    private void error(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}

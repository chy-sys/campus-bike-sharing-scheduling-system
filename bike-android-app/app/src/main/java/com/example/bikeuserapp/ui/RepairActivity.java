package com.example.bikeuserapp.ui;

import android.app.AlertDialog;
import android.content.Intent;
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
import com.example.bikeuserapp.util.LocationUtil;
import com.example.bikeuserapp.util.Option;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 故障报修：扫码带出车辆编号、故障类型、最多三张拍照（压缩上传）、自动定位与问题描述
 */
public class RepairActivity extends AppCompatActivity {

    private static final int MAX_PHOTOS = 3;

    private long bikeId;
    private String bikeNumber = "";
    private final List<String> imageUrls = new ArrayList<>();
    private int uploading;

    private double lng;
    private double lat;
    private boolean hasLocation;

    private EditText etBikeNumber;
    private EditText etDescription;
    private Spinner spFaultType;
    private TextView tvPhotoTip;
    private TextView tvLocation;
    private TextView tvError;
    private LinearLayout llPhotos;
    private androidx.appcompat.widget.AppCompatButton btnSubmit;

    private File photoFile;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Option> faultTypes = new ArrayList<>();

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && photoFile != null) {
                    compressAndUpload(photoFile);
                } else {
                    Toast.makeText(this, "已取消拍照", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> scanLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String number = result.getData().getStringExtra("bikeNumber");
                    if (number != null && !number.isEmpty()) {
                        setBikeNumber(number);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_repair);

        etBikeNumber = findViewById(R.id.et_bike_number);
        etDescription = findViewById(R.id.et_description);
        spFaultType = findViewById(R.id.sp_fault_type);
        tvPhotoTip = findViewById(R.id.tv_photo_tip);
        tvLocation = findViewById(R.id.tv_location);
        tvError = findViewById(R.id.tv_repair_error);
        llPhotos = findViewById(R.id.ll_photos);
        btnSubmit = findViewById(R.id.btn_submit);

        bikeId = getIntent().getLongExtra("bikeId", 0);
        bikeNumber = getIntent().getStringExtra("bikeNumber");
        if (bikeNumber != null && !bikeNumber.isEmpty()) {
            etBikeNumber.setText(bikeNumber);
        }
        if (bikeId > 0 && (bikeNumber == null || bikeNumber.isEmpty())) {
            loadBikeById(bikeId);
        }

        faultTypes.add(new Option(1, "刹车失灵"));
        faultTypes.add(new Option(2, "轮胎损坏"));
        faultTypes.add(new Option(3, "链条故障"));
        faultTypes.add(new Option(4, "电量不足"));
        faultTypes.add(new Option(5, "其他问题"));
        android.widget.ArrayAdapter<Option> adapter = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, faultTypes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFaultType.setAdapter(adapter);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_pick_bike).setOnClickListener(v ->
                scanLauncher.launch(new Intent(this, ScanActivity.class)));
        findViewById(R.id.btn_relocate).setOnClickListener(v -> locate());
        etBikeNumber.setOnClickListener(v -> showManualBikeDialog());
        btnSubmit.setOnClickListener(v -> submit());

        rebuildPhotos();
        locate();
    }

    private void loadBikeById(long id) {
        Api.get("/api/bikes/" + id, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    bikeNumber = data.optString("bikenumber", "");
                    etBikeNumber.setText(bikeNumber);
                }
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void showManualBikeDialog() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("例如 BK0187");
        input.setText(bikeNumber);
        new AlertDialog.Builder(this)
                .setTitle("输入车辆编号")
                .setView(input)
                .setPositiveButton("确定", (dialog, which) -> {
                    String number = input.getText().toString().trim();
                    if (number.isEmpty()) {
                        return;
                    }
                    setBikeNumber(number);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void setBikeNumber(String number) {
        bikeNumber = number;
        bikeId = 0;
        etBikeNumber.setText(number);
        tvError.setVisibility(View.GONE);
        lookupBike(number, () -> Toast.makeText(this, "已匹配车辆 " + bikeNumber, Toast.LENGTH_SHORT).show());
    }

    private void lookupBike(String number, Runnable onFound) {
        String keyword;
        try {
            keyword = URLEncoder.encode(number, "UTF-8");
        } catch (Exception e) {
            keyword = number;
        }
        Api.get("/api/bikes?pageNum=1&pageSize=10&keyword=" + keyword, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                if (records == null || records.length() == 0) {
                    error("未找到车辆 " + number + "，请核对编号");
                    return;
                }
                for (int i = 0; i < records.length(); i++) {
                    JSONObject bike = records.optJSONObject(i);
                    if (bike == null) {
                        continue;
                    }
                    if (bike.optString("bikenumber", "").equalsIgnoreCase(number)) {
                        bikeId = bike.optLong("id", 0);
                        bikeNumber = bike.optString("bikenumber", number);
                        break;
                    }
                }
                if (bikeId <= 0) {
                    JSONObject first = records.optJSONObject(0);
                    if (first != null) {
                        bikeId = first.optLong("id", 0);
                        bikeNumber = first.optString("bikenumber", number);
                    }
                }
                etBikeNumber.setText(bikeNumber);
                if (onFound != null) {
                    onFound.run();
                }
            }

            @Override
            public void onFail(String message, int code) {
                error(message);
            }
        });
    }

    private void locate() {
        if (!LocationUtil.hasPermission(this)) {
            tvLocation.setText("未授予定位权限，提交时不上报位置");
            return;
        }
        tvLocation.setText("正在定位…");
        LocationUtil.locate(this, new LocationUtil.Callback() {
            @Override
            public void onLocated(double longitude, double latitude, boolean injected) {
                lng = longitude;
                lat = latitude;
                hasLocation = true;
                tvLocation.setText("已定位" + (injected ? "（演示坐标）" : "")
                        + String.format(Locale.CHINA, " %.4f, %.4f", lng, lat));
            }

            @Override
            public void onFailed(String msg) {
                tvLocation.setText("定位失败，提交时不上报位置：" + msg);
            }
        });
    }

    private void takePhoto() {
        if (imageUrls.size() >= MAX_PHOTOS) {
            Toast.makeText(this, "最多上传 3 张照片", Toast.LENGTH_SHORT).show();
            return;
        }
        File dir = new File(getCacheDir(), "images");
        if (!dir.exists() && !dir.mkdirs()) {
            Toast.makeText(this, "创建缓存目录失败", Toast.LENGTH_SHORT).show();
            return;
        }
        photoFile = new File(dir, "repair_" + System.currentTimeMillis() + ".jpg");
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
                    Toast.makeText(this, "照片压缩失败", Toast.LENGTH_SHORT).show();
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
                        Toast.makeText(RepairActivity.this, "照片上传失败，请检查网络",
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
                            Toast.makeText(RepairActivity.this, "照片上传失败", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });
        } catch (Exception e) {
            uploading--;
            updatePhotoTip();
            Toast.makeText(this, "照片处理失败", Toast.LENGTH_SHORT).show();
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
                Toast.makeText(this, "已移除照片", Toast.LENGTH_SHORT).show();
                return true;
            });
            llPhotos.addView(imageView);
        }
        if (imageUrls.size() < MAX_PHOTOS) {
            TextView add = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginEnd(dp(8));
            add.setLayoutParams(params);
            add.setBackgroundResource(R.drawable.bg_soft);
            add.setGravity(Gravity.CENTER);
            add.setText("＋\n照片");
            add.setTextColor(getColor(R.color.text_secondary));
            add.setTextSize(12);
            add.setOnClickListener(v -> takePhoto());
            llPhotos.addView(add);
        }
        updatePhotoTip();
    }

    private void updatePhotoTip() {
        String text = "已添加 " + imageUrls.size() + "/" + MAX_PHOTOS + " 张（长按缩略图可移除）";
        if (uploading > 0) {
            text += " · 正在上传 " + uploading + " 张…";
        }
        tvPhotoTip.setText(text);
    }

    private void submit() {
        if (bikeId <= 0) {
            String number = etBikeNumber.getText().toString().trim();
            if (number.isEmpty()) {
                error("请先选择或输入报修车辆");
                return;
            }
            lookupBike(number, this::doSubmit);
            return;
        }
        doSubmit();
    }

    private void doSubmit() {
        if (uploading > 0) {
            error("照片还在上传，请稍候再提交");
            return;
        }
        String description = etDescription.getText().toString().trim();
        if (description.isEmpty()) {
            error("请填写故障描述");
            return;
        }
        Option fault = (Option) spFaultType.getSelectedItem();
        if (fault == null) {
            error("请选择故障类型");
            return;
        }

        tvError.setVisibility(View.GONE);
        btnSubmit.setEnabled(false);
        btnSubmit.setText("提交中…");

        JSONObject body = new JSONObject();
        try {
            body.put("bikeId", bikeId);
            body.put("faultType", (int) fault.id);
            body.put("description", description);
            body.put("images", String.join(",", imageUrls));
            if (hasLocation) {
                body.put("longitude", lng);
                body.put("latitude", lat);
            }
        } catch (Exception e) {
            error("参数无效");
            btnSubmit.setEnabled(true);
            btnSubmit.setText("提交报修");
            return;
        }

        Api.post("/api/repairs", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                new AlertDialog.Builder(RepairActivity.this)
                        .setTitle("报修提交成功")
                        .setMessage("工单已提交，可在「我的报修」查看处理进度。")
                        .setPositiveButton("查看我的报修", (dialog, which) -> {
                            startActivity(new Intent(RepairActivity.this, MyRepairsActivity.class));
                            finish();
                        })
                        .setNegativeButton("完成", (dialog, which) -> finish())
                        .setCancelable(false)
                        .show();
            }

            @Override
            public void onFail(String message, int code) {
                btnSubmit.setEnabled(true);
                btnSubmit.setText("提交报修");
                if (code == 401) {
                    Session.logout(RepairActivity.this);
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

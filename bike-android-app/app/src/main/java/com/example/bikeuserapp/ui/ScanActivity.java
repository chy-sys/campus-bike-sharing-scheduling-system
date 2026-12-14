package com.example.bikeuserapp.ui;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

/**
 * 扫码页：全屏取景框 + 扫描线，底部提供手电筒、相册、手动输入编号三个降级入口。
 */
public class ScanActivity extends AppCompatActivity {

    private static final int REQ_CAMERA = 3001;

    private DecoratedBarcodeView barcodeView;
    private TextView btnTorch;
    private boolean torchOn;
    private boolean handled;

    private final ActivityResultLauncher<String> albumLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    decodeFromUri(uri);
                }
            });

    private final BarcodeCallback callback = new BarcodeCallback() {
        @Override
        public void barcodeResult(BarcodeResult result) {
            if (result != null && result.getText() != null && !handled) {
                handleResult(result.getText());
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        barcodeView = findViewById(R.id.barcode_view);
        btnTorch = findViewById(R.id.btn_torch);

        barcodeView.getViewFinder().setVisibility(View.GONE);
        barcodeView.getStatusView().setVisibility(View.GONE);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_manual).setOnClickListener(v -> showManualDialog());
        findViewById(R.id.btn_album).setOnClickListener(v -> albumLauncher.launch("image/*"));
        btnTorch.setOnClickListener(v -> toggleTorch());

        startScanLineAnimation();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startPreview();
        } else {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        }
    }

    private void startPreview() {
        try {
            barcodeView.resume();
            barcodeView.decodeContinuous(callback);
        } catch (Exception e) {
            Toast.makeText(this, "相机启动失败，请手动输入编号", Toast.LENGTH_SHORT).show();
        }
    }

    private void startScanLineAnimation() {
        View line = findViewById(R.id.scan_line);
        if (line == null || !(line.getParent() instanceof View)) {
            return;
        }
        View frame = (View) line.getParent();
        line.post(() -> {
            int travel = Math.max(1, frame.getHeight() - line.getHeight());
            ObjectAnimator animator = ObjectAnimator.ofFloat(line, "translationY", 0, travel);
            animator.setDuration(2200);
            animator.setRepeatMode(ObjectAnimator.REVERSE);
            animator.setRepeatCount(ObjectAnimator.INFINITE);
            animator.start();
        });
    }

    private void toggleTorch() {
        try {
            torchOn = !torchOn;
            if (torchOn) {
                barcodeView.setTorchOn();
                btnTorch.setText("关闭手电筒");
            } else {
                barcodeView.setTorchOff();
                btnTorch.setText("手电筒");
            }
        } catch (Exception e) {
            Toast.makeText(this, "当前设备不支持手电筒", Toast.LENGTH_SHORT).show();
        }
    }

    private void showManualDialog() {
        EditText input = new EditText(this);
        input.setHint("例如 BK0187");
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("输入车辆编号")
                .setView(input)
                .setPositiveButton("确定", (dialog, which) -> {
                    String number = input.getText().toString().trim();
                    if (number.isEmpty()) {
                        Toast.makeText(this, "请输入车辆编号", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    handleResult(number);
                })
                .setNegativeButton("取消", (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }

    private void handleResult(String raw) {
        if (handled) {
            return;
        }
        String bikeNumber = extractBikeNumber(raw);
        if (bikeNumber.isEmpty()) {
            Toast.makeText(this, "未识别到车辆编号", Toast.LENGTH_SHORT).show();
            return;
        }
        handled = true;
        try {
            barcodeView.pause();
        } catch (Exception ignored) {
        }
        vibrate();
        Intent data = new Intent();
        data.putExtra("bikeNumber", bikeNumber);
        setResult(RESULT_OK, data);
        finish();
    }

    private String extractBikeNumber(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim();
        if (text.contains(":")) {
            text = text.substring(text.lastIndexOf(':') + 1).trim();
        }
        if (text.contains("/")) {
            text = text.substring(text.lastIndexOf('/') + 1).trim();
        }
        return text;
    }

    private void vibrate() {
        Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vibrator == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vibrator.vibrate(60);
        }
    }

    private void decodeFromUri(Uri uri) {
        try {
            Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
            if (bitmap == null) {
                Toast.makeText(this, "读取图片失败", Toast.LENGTH_SHORT).show();
                return;
            }
            String text = decodeBitmap(bitmap);
            if (text == null) {
                for (int degree : new int[]{90, 180, 270}) {
                    Matrix matrix = new Matrix();
                    matrix.postRotate(degree);
                    Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0,
                            bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                    text = decodeBitmap(rotated);
                    if (text != null) {
                        break;
                    }
                }
            }
            if (text == null) {
                Toast.makeText(this, "未在图片中识别到二维码", Toast.LENGTH_SHORT).show();
            } else {
                handleResult(text);
            }
        } catch (Exception e) {
            Toast.makeText(this, "图片解析失败", Toast.LENGTH_SHORT).show();
        }
    }

    private String decodeBitmap(Bitmap bitmap) {
        try {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int[] pixels = new int[width * height];
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
            RGBLuminanceSource source = new RGBLuminanceSource(width, height, pixels);
            BinaryBitmap binary = new BinaryBitmap(new HybridBinarizer(source));
            Result result = new MultiFormatReader().decode(binary);
            return result == null ? null : result.getText();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startPreview();
            } else {
                Toast.makeText(this, "相机权限被拒绝，请手动输入车辆编号", Toast.LENGTH_LONG).show();
                showManualDialog();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            try {
                barcodeView.resume();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onPause() {
        try {
            barcodeView.pause();
        } catch (Exception ignored) {
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        try {
            barcodeView.pauseAndWait();
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }
}

package com.example.bikeuserapp.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.ImageLoader;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;
import com.example.bikeuserapp.util.StatusUtil;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONObject;

/**
 * 报修详情：状态、故障信息、现场照片、处理结果与用户评价
 */
public class RepairDetailActivity extends AppCompatActivity {

    private long repairId;
    private JSONObject repair;
    private int rating;

    private TextView tvStatus;
    private TextView tvNo;
    private TextView tvTitle;
    private TextView tvMeta;
    private TextView tvDescription;
    private TextView tvHandleResult;
    private TextView tvHandleTime;
    private TextView tvNoImage;
    private LinearLayout llImages;
    private LinearLayout cardRating;
    private EditText etComment;
    private final TextView[] stars = new TextView[5];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_repair_detail);

        repairId = getIntent().getLongExtra("repairId", 0);
        tvStatus = findViewById(R.id.tv_status);
        tvNo = findViewById(R.id.tv_order_no);
        tvTitle = findViewById(R.id.tv_title);
        tvMeta = findViewById(R.id.tv_meta);
        tvDescription = findViewById(R.id.tv_description);
        tvHandleResult = findViewById(R.id.tv_handle_result);
        tvHandleTime = findViewById(R.id.tv_handle_time);
        tvNoImage = findViewById(R.id.tv_no_image);
        llImages = findViewById(R.id.ll_images);
        cardRating = findViewById(R.id.card_rating);
        etComment = findViewById(R.id.et_rating_comment);

        stars[0] = findViewById(R.id.rating_1);
        stars[1] = findViewById(R.id.rating_2);
        stars[2] = findViewById(R.id.rating_3);
        stars[3] = findViewById(R.id.rating_4);
        stars[4] = findViewById(R.id.rating_5);
        for (int i = 0; i < stars.length; i++) {
            final int score = i + 1;
            stars[i].setOnClickListener(v -> {
                rating = score;
                renderStars();
            });
        }

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_rate).setOnClickListener(v -> submitRating());

        load();
    }

    private void load() {
        Api.get("/api/repairs/" + repairId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                repair = res.optJSONObject("data");
                if (repair == null) {
                    Toast.makeText(RepairDetailActivity.this, "工单不存在", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                render();
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(RepairDetailActivity.this);
                } else {
                    Toast.makeText(RepairDetailActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void render() {
        int status = repair.optInt("status", 0);
        int faultType = repair.optInt("faultType", 5);
        long createTime = TimeUtil.parse(repair.optString("createTime", ""));
        long finishTime = TimeUtil.parse(repair.optString("finishTime", ""));

        tvStatus.setText(StatusUtil.repairStatus(status));
        tvStatus.setBackgroundResource(StatusUtil.repairTagBg(status));
        tvStatus.setTextColor(ContextCompat.getColor(this, StatusUtil.repairTagColor(status)));
        tvNo.setText("工单 #" + repair.optLong("id", 0));
        tvTitle.setText(StatusUtil.faultType(faultType));
        tvMeta.setText("车辆 #" + repair.optLong("bikeId", 0)
                + "\n提交时间 " + TimeUtil.fullDateTime(createTime));
        tvDescription.setText(repair.optString("description", "未填写描述"));

        String handleResult = repair.optString("handleResult", "");
        tvHandleResult.setText(handleResult.isEmpty()
                ? (status >= 2 ? "处理完成" : "运维人员正在处理，请耐心等待")
                : handleResult);
        tvHandleTime.setText(finishTime > 0 ? "办结时间 " + TimeUtil.fullDateTime(finishTime) : "");

        renderImages(repair.optString("images", ""));

        int score = repair.optInt("ratingScore", 0);
        if (status >= 2) {
            cardRating.setVisibility(score > 0 ? View.GONE : View.VISIBLE);
            if (score > 0) {
                tvHandleResult.setText(tvHandleResult.getText() + "\n你的评分：" + score + " 分");
            }
        } else {
            cardRating.setVisibility(View.GONE);
        }
        rating = score;
        renderStars();
    }

    private void renderImages(String images) {
        llImages.removeAllViews();
        if (images == null || images.trim().isEmpty()) {
            tvNoImage.setVisibility(View.VISIBLE);
            return;
        }
        tvNoImage.setVisibility(View.GONE);
        String[] paths = images.split(",");
        for (String path : paths) {
            if (path.trim().isEmpty()) {
                continue;
            }
            ImageView imageView = new ImageView(this);
            int size = dp(92);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginEnd(dp(8));
            imageView.setLayoutParams(params);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setBackgroundResource(R.drawable.bg_soft);
            ImageLoader.load(imageView, path.trim());
            llImages.addView(imageView);
        }
        if (llImages.getChildCount() == 0) {
            tvNoImage.setVisibility(View.VISIBLE);
        }
    }

    private void submitRating() {
        if (rating <= 0) {
            Toast.makeText(this, "请先选择评分", Toast.LENGTH_SHORT).show();
            return;
        }
        JSONObject body = new JSONObject();
        try {
            body.put("score", rating);
            body.put("comment", etComment.getText().toString().trim());
        } catch (Exception e) {
            return;
        }
        Api.post("/api/repairs/" + repairId + "/rate", body, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                Toast.makeText(RepairDetailActivity.this, "评价成功", Toast.LENGTH_SHORT).show();
                load();
            }

            @Override
            public void onFail(String message, int code) {
                Toast.makeText(RepairDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void renderStars() {
        for (int i = 0; i < stars.length; i++) {
            stars[i].setText(i < rating ? "★" : "☆");
            stars[i].setTextColor(ContextCompat.getColor(this,
                    i < rating ? R.color.warning : R.color.disabled));
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}

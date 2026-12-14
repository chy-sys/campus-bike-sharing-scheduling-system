package com.example.bikeuserapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.ui.adapter.RepairAdapter;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.SpUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 我的报修：工单列表与状态流转（待处理、处理中、已修复、无法修复） */
public class MyRepairsActivity extends AppCompatActivity {

    private final List<JSONObject> records = new ArrayList<>();
    private RepairAdapter adapter;
    private View layoutEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SpUtil.init(this);
        setContentView(R.layout.activity_my_repairs);

        ListView listView = findViewById(R.id.lv_repairs);
        layoutEmpty = findViewById(R.id.layout_empty);

        adapter = new RepairAdapter(this, records, repair -> {
            Intent intent = new Intent(this, RepairDetailActivity.class);
            intent.putExtra("repairId", repair.optLong("id", 0));
            startActivity(intent);
        });
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < records.size()) {
                Intent intent = new Intent(this, RepairDetailActivity.class);
                intent.putExtra("repairId", records.get(position).optLong("id", 0));
                startActivity(intent);
            }
        });

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.tv_new_repair).setOnClickListener(v ->
                startActivity(new Intent(this, RepairActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        Api.get("/api/repairs?pageNum=1&pageSize=50&mine=true", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray list = data == null ? null : data.optJSONArray("records");
                records.clear();
                if (list != null) {
                    for (int i = 0; i < list.length(); i++) {
                        JSONObject repair = list.optJSONObject(i);
                        if (repair != null) {
                            records.add(repair);
                        }
                    }
                }
                adapter.notifyDataSetChanged();
                layoutEmpty.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(MyRepairsActivity.this);
                    return;
                }
                Toast.makeText(MyRepairsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}

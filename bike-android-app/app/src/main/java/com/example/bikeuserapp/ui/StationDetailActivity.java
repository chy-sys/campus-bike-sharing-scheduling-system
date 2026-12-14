package com.example.bikeuserapp.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.Api;
import com.example.bikeuserapp.util.BikeInfo;
import com.example.bikeuserapp.util.LocationUtil;
import com.example.bikeuserapp.util.Session;
import com.example.bikeuserapp.util.StationInfo;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 站点详情：余量、容量、距离、导航入口，以及站点内可用车辆
 */
public class StationDetailActivity extends AppCompatActivity {

    private long stationId;
    private StationInfo station = new StationInfo();
    private boolean hasLocation;
    private double myLng;
    private double myLat;

    private TextView tvName;
    private TextView tvArea;
    private TextView tvTag;
    private TextView tvRemain;
    private TextView tvDistance;
    private ProgressBar progress;
    private ListView lvBikes;
    private TextView tvBikesEmpty;
    private BikeAdapter bikeAdapter;

    private final List<BikeInfo> bikes = new ArrayList<>();

    private final androidx.activity.result.ActivityResultLauncher<Intent> scanLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            String number = result.getData().getStringExtra("bikeNumber");
                            if (number != null && !number.isEmpty()) {
                                Intent intent = new Intent(this, UnlockActivity.class);
                                intent.putExtra("bikeNumber", number);
                                intent.putExtra("stationId", stationId);
                                startActivity(intent);
                            }
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_station_detail);

        stationId = getIntent().getLongExtra("stationId", 0);
        station.id = stationId;
        station.name = getIntent().getStringExtra("name");
        station.area = getIntent().getStringExtra("area");
        station.lng = getIntent().getDoubleExtra("lng", 0);
        station.lat = getIntent().getDoubleExtra("lat", 0);
        station.current = getIntent().getIntExtra("current", 0);
        station.capacity = getIntent().getIntExtra("capacity", 0);

        tvName = findViewById(R.id.tv_station_name);
        tvArea = findViewById(R.id.tv_station_area);
        tvTag = findViewById(R.id.tv_station_tag);
        tvRemain = findViewById(R.id.tv_station_remain);
        tvDistance = findViewById(R.id.tv_station_distance);
        progress = findViewById(R.id.pb_station_detail);
        lvBikes = findViewById(R.id.lv_station_bikes);
        tvBikesEmpty = findViewById(R.id.tv_station_bikes_empty);

        bikeAdapter = new BikeAdapter();
        lvBikes.setAdapter(bikeAdapter);
        lvBikes.setOnItemClickListener((parent, view, position, id) -> {
            if (position < bikes.size()) {
                openUnlock(bikes.get(position));
            }
        });

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_nav).setOnClickListener(v ->
                LocationUtil.navigate(this, station.lng, station.lat, station.name));
        findViewById(R.id.btn_scan_station).setOnClickListener(v ->
                scanLauncher.launch(new Intent(this, ScanActivity.class)));

        bindStation();
        locate();
        loadStation();
        loadBikes();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadStation();
        loadBikes();
    }

    private void bindStation() {
        tvName.setText(station.name == null ? "站点" : station.name);
        tvArea.setText(station.area == null ? "" : station.area);
        tvTag.setText(station.levelText());
        int colorRes = station.level() == 2 ? R.color.danger
                : station.level() == 1 ? R.color.warning : R.color.primary_dark;
        int bgRes = station.level() == 2 ? R.drawable.bg_tag_red
                : station.level() == 1 ? R.drawable.bg_tag_orange : R.drawable.bg_tag_green;
        tvTag.setTextColor(ContextCompat.getColor(this, colorRes));
        tvTag.setBackgroundResource(bgRes);

        progress.setProgress(station.percent());
        progress.setProgressTintList(ColorStateList.valueOf(
                ContextCompat.getColor(this, station.level() == 2 ? R.color.danger
                        : station.level() == 1 ? R.color.warning : R.color.primary)));
        tvRemain.setText("已停 " + station.current + " 辆 / 容量 " + station.capacity
                + " 辆 · 剩余 " + station.remaining() + " 个车位");
        tvDistance.setText(hasLocation ? "距离你 " + TimeUtil.distance(station.distance) : "距离待定位");
    }

    private void locate() {
        if (!LocationUtil.hasPermission(this)) {
            return;
        }
        LocationUtil.locate(this, new LocationUtil.Callback() {
            @Override
            public void onLocated(double lng, double lat, boolean injected) {
                hasLocation = true;
                myLng = lng;
                myLat = lat;
                station.distance = station.distanceTo(lng, lat);
                bindStation();
                loadBikes();
            }

            @Override
            public void onFailed(String msg) {
            }
        });
    }

    private void loadStation() {
        Api.get("/api/stations/" + stationId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null) {
                    station = StationInfo.from(data);
                    if (hasLocation) {
                        station.distance = station.distanceTo(myLng, myLat);
                    }
                    bindStation();
                }
            }

            @Override
            public void onFail(String message, int code) {
                if (code == 401) {
                    Session.logout(StationDetailActivity.this);
                }
            }
        });
    }

    private void loadBikes() {
        Api.get("/api/bikes?pageNum=1&pageSize=100&status=1&stationId=" + stationId, new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                JSONArray records = data == null ? null : data.optJSONArray("records");
                bikes.clear();
                if (records != null) {
                    for (int i = 0; i < records.length(); i++) {
                        BikeInfo bike = BikeInfo.from(records.optJSONObject(i));
                        if (hasLocation) {
                            bike.distance = bike.distanceTo(myLng, myLat);
                        }
                        bikes.add(bike);
                    }
                }
                bikeAdapter.notifyDataSetChanged();
                tvBikesEmpty.setVisibility(bikes.isEmpty() ? View.VISIBLE : View.GONE);
                lvBikes.setVisibility(bikes.isEmpty() ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onFail(String message, int code) {
            }
        });
    }

    private void openUnlock(BikeInfo bike) {
        Intent intent = new Intent(this, UnlockActivity.class);
        intent.putExtra("bikeNumber", bike.number);
        intent.putExtra("bikeId", bike.id);
        intent.putExtra("stationId", stationId);
        startActivity(intent);
    }

    private class BikeAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return bikes.size();
        }

        @Override
        public Object getItem(int position) {
            return bikes.get(position);
        }

        @Override
        public long getItemId(int position) {
            return bikes.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = getLayoutInflater().inflate(R.layout.item_bike, parent, false);
            }
            BikeInfo bike = bikes.get(position);
            TextView number = view.findViewById(R.id.tv_bike_number);
            TextView distance = view.findViewById(R.id.tv_bike_distance);
            TextView battery = view.findViewById(R.id.tv_bike_battery);
            TextView walk = view.findViewById(R.id.tv_bike_walk);

            number.setText(bike.number);
            distance.setText(hasLocation ? "距离 " + TimeUtil.distance(bike.distance) : "本站可用");
            battery.setText("电量 " + bike.battery + "%");
            battery.setTextColor(ContextCompat.getColor(StationDetailActivity.this,
                    bike.level() == 1 ? R.color.warning : R.color.primary_dark));
            walk.setText(bike.stateText());
            return view;
        }
    }
}

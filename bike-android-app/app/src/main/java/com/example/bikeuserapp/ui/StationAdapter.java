package com.example.bikeuserapp.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.StationInfo;
import com.example.bikeuserapp.util.TimeUtil;

import java.util.List;

/** 站点列表：余量进度条 + 溢缺配色 + 导航入口 */
public class StationAdapter extends BaseAdapter {

    public interface Listener {
        void onClick(StationInfo station);

        void onNavigate(StationInfo station);
    }

    private final Context context;
    private final List<StationInfo> items;
    private final Listener listener;

    public StationAdapter(Context context, List<StationInfo> items, Listener listener) {
        this.context = context;
        this.items = items;
        this.listener = listener;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_station, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        StationInfo station = items.get(position);
        holder.name.setText(station.name);
        holder.distance.setText(station.distance > 0 ? TimeUtil.distance(station.distance) : "距离 --");
        holder.progress.setProgress(station.percent());

        int colorRes;
        switch (station.level()) {
            case 2:
                colorRes = R.color.danger;
                break;
            case 1:
                colorRes = R.color.warning;
                break;
            default:
                colorRes = R.color.primary;
                break;
        }
        int color = ContextCompat.getColor(context, colorRes);
        holder.progress.setProgressTintList(ColorStateList.valueOf(color));
        holder.meta.setText("在站 " + station.current + " / 容量 " + station.capacity
                + " · " + station.levelText());
        holder.meta.setTextColor(ContextCompat.getColor(context,
                station.level() == 0 ? R.color.text_secondary : colorRes));

        holder.nav.setOnClickListener(v -> {
            if (listener != null) {
                listener.onNavigate(station);
            }
        });
        convertView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onClick(station);
            }
        });
        return convertView;
    }

    private static class ViewHolder {
        final TextView name;
        final TextView distance;
        final TextView meta;
        final TextView nav;
        final ProgressBar progress;

        ViewHolder(View view) {
            name = view.findViewById(R.id.tv_station_name);
            distance = view.findViewById(R.id.tv_station_distance);
            meta = view.findViewById(R.id.tv_station_meta);
            nav = view.findViewById(R.id.btn_station_nav);
            progress = view.findViewById(R.id.pb_station);
        }
    }
}

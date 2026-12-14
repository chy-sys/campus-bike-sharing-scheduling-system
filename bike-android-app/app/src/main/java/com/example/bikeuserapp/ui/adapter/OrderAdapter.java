package com.example.bikeuserapp.ui.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.R;
import com.example.bikeuserapp.util.StatusUtil;
import com.example.bikeuserapp.util.TimeUtil;

import org.json.JSONObject;

import java.util.List;
import java.util.Map;

/** 订单卡片：开锁时间与时长、金额、状态标签、车辆编号 */
public class OrderAdapter extends BaseAdapter {

    public interface Listener {
        void onDetail(JSONObject order);

        void onPay(JSONObject order);
    }

    private final Context context;
    private final List<JSONObject> items;
    private final Map<Long, String> stationNames;
    private final Map<Long, String> bikeNames;
    private final Listener listener;

    public OrderAdapter(Context context, List<JSONObject> items,
                        Map<Long, String> stationNames, Map<Long, String> bikeNames,
                        Listener listener) {
        this.context = context;
        this.items = items;
        this.stationNames = stationNames;
        this.bikeNames = bikeNames;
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
        return items.get(position).optLong("id", position);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_order, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        JSONObject order = items.get(position);
        int status = order.optInt("status", -1);
        long start = TimeUtil.parse(order.optString("startTime", ""));
        int minutes = order.optInt("duration", 0);
        if (status == 0) {
            minutes = TimeUtil.minutesSince(start);
        }

        holder.status.setText(StatusUtil.orderStatus(status));
        holder.status.setBackgroundResource(StatusUtil.orderTagBg(status));
        holder.status.setTextColor(ContextCompat.getColor(context, StatusUtil.orderTagColor(status)));

        double amount = order.optDouble("amount", 0) + order.optDouble("dispatchAmount", 0);
        holder.amount.setText("¥" + TimeUtil.money(amount));

        holder.time.setText(TimeUtil.dateTime(start) + " · "
                + (status == 0 ? "骑行中" : TimeUtil.duration(minutes)));

        String startName = stationNames.get(order.optLong("startStationId", 0));
        long endStationId = order.optLong("endStationId", 0);
        String endName = endStationId > 0 ? stationNames.get(endStationId) : null;
        holder.route.setText((startName == null ? "起点站点" : startName)
                + "  →  " + (endName == null ? (status == 0 ? "骑行中" : "终点站点") : endName));

        long bikeId = order.optLong("bikeId", 0);
        String bikeName = bikeNames.get(bikeId);
        holder.bike.setText(bikeName == null ? "车辆 #" + bikeId : "车辆 " + bikeName);

        holder.pay.setVisibility(status == 3 ? View.VISIBLE : View.GONE);
        holder.detail.setVisibility(status == 3 ? View.GONE : View.VISIBLE);

        holder.pay.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPay(order);
            }
        });
        convertView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDetail(order);
            }
        });
        return convertView;
    }

    private static class ViewHolder {
        final TextView status;
        final TextView amount;
        final TextView time;
        final TextView route;
        final TextView bike;
        final TextView pay;
        final TextView detail;

        ViewHolder(View view) {
            status = view.findViewById(R.id.tv_order_status);
            amount = view.findViewById(R.id.tv_order_amount);
            time = view.findViewById(R.id.tv_order_time);
            route = view.findViewById(R.id.tv_order_route);
            bike = view.findViewById(R.id.tv_order_bike);
            pay = view.findViewById(R.id.btn_order_pay);
            detail = view.findViewById(R.id.tv_order_detail);
        }
    }
}

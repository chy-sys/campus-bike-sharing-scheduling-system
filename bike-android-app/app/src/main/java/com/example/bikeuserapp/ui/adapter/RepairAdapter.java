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

/** 报修工单卡片：状态标签、故障类型、提交时间与描述摘要 */
public class RepairAdapter extends BaseAdapter {

    public interface Listener {
        void onClick(JSONObject repair);
    }

    private final Context context;
    private final List<JSONObject> items;
    private final Listener listener;

    public RepairAdapter(Context context, List<JSONObject> items, Listener listener) {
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
        return items.get(position).optLong("id", position);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_repair, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        JSONObject repair = items.get(position);
        int status = repair.optInt("status", 0);
        int faultType = repair.optInt("faultType", 5);
        long createTime = TimeUtil.parse(repair.optString("createTime", ""));

        holder.status.setText(StatusUtil.repairStatus(status));
        holder.status.setBackgroundResource(StatusUtil.repairTagBg(status));
        holder.status.setTextColor(ContextCompat.getColor(context, StatusUtil.repairTagColor(status)));
        holder.time.setText(TimeUtil.dateTime(createTime));
        holder.title.setText("工单 #" + repair.optLong("id", 0) + " · " + StatusUtil.faultType(faultType));
        holder.desc.setText(repair.optString("description", "未填写描述"));

        convertView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onClick(repair);
            }
        });
        return convertView;
    }

    private static class ViewHolder {
        final TextView status;
        final TextView time;
        final TextView title;
        final TextView desc;

        ViewHolder(View view) {
            status = view.findViewById(R.id.tv_repair_status);
            time = view.findViewById(R.id.tv_repair_time);
            title = view.findViewById(R.id.tv_repair_title);
            desc = view.findViewById(R.id.tv_repair_desc);
        }
    }
}

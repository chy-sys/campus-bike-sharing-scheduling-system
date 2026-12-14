package com.example.bikeuserapp.ui;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.bikeuserapp.MainActivity;
import com.example.bikeuserapp.R;

/**
 * 底部三标签：首页地图 / 订单 / 我的。
 * 标签切换使用 CLEAR_TOP，保证回退栈始终是「首页 + 当前标签」两层。
 */
public final class BottomNav {

    public static final String TAB_HOME = "home";
    public static final String TAB_ORDERS = "orders";
    public static final String TAB_PROFILE = "profile";

    private BottomNav() {
    }

    public static void bind(AppCompatActivity activity, String current) {
        int selected = ContextCompat.getColor(activity, R.color.primary);
        int normal = ContextCompat.getColor(activity, R.color.text_hint);

        View home = activity.findViewById(R.id.nav_home);
        View orders = activity.findViewById(R.id.nav_orders);
        View profile = activity.findViewById(R.id.nav_profile);
        if (home == null || orders == null || profile == null) {
            return;
        }

        tint(activity, R.id.nav_home_icon, R.id.nav_home_text,
                TAB_HOME.equals(current), selected, normal);
        tint(activity, R.id.nav_orders_icon, R.id.nav_orders_text,
                TAB_ORDERS.equals(current), selected, normal);
        tint(activity, R.id.nav_profile_icon, R.id.nav_profile_text,
                TAB_PROFILE.equals(current), selected, normal);

        home.setOnClickListener(v -> openTab(activity, MainActivity.class));
        orders.setOnClickListener(v -> openTab(activity, OrdersActivity.class));
        profile.setOnClickListener(v -> openTab(activity, ProfileActivity.class));
    }

    private static void tint(Activity activity, int iconId, int textId, boolean selected,
                             int selectedColor, int normalColor) {
        ImageView icon = activity.findViewById(iconId);
        TextView text = activity.findViewById(textId);
        int color = selected ? selectedColor : normalColor;
        if (icon != null) {
            icon.setColorFilter(color);
        }
        if (text != null) {
            text.setTextColor(color);
        }
    }

    private static void openTab(Activity activity, Class<?> target) {
        if (activity.getClass() == target) {
            return;
        }
        Intent intent = new Intent(activity, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        activity.startActivity(intent);
        // 标签之间平级切换：离开的是二级标签页时直接关闭，保证回退栈只有「首页 + 当前标签」
        if (target != MainActivity.class && activity.getClass() != MainActivity.class) {
            activity.finish();
        }
    }
}

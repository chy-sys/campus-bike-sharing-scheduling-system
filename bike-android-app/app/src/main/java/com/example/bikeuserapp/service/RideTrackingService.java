package com.example.bikeuserapp.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.example.bikeuserapp.MainActivity;
import com.example.bikeuserapp.R;
import com.example.bikeuserapp.ui.RideActivity;
import com.example.bikeuserapp.util.LocationUtil;
import com.example.bikeuserapp.util.TrackStore;

/**
 * 骑行前台服务：保持进程存活并持续采集轨迹点，息屏或切到后台后轨迹不中断。
 * 轨迹点写入本地缓存，骑行页与订单详情页直接读取。
 */
public class RideTrackingService extends Service {

    private static final String CHANNEL_ID = "ride_tracking";
    private static final int NOTIFICATION_ID = 1001;
    public static final String EXTRA_ORDER_ID = "orderId";

    private long orderId;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            orderId = intent.getLongExtra(EXTRA_ORDER_ID, 0);
        }
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }

        if (orderId > 0) {
            LocationUtil.startTracking(this, (lng, lat, speed) ->
                    TrackStore.append(this, orderId, lng, lat));
        }
        return START_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                "骑行轨迹记录", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("骑行过程中保持定位与计时，确保轨迹连续");
        manager.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        Intent intent = new Intent(this, RideActivity.class);
        intent.putExtra("orderId", orderId);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent homeIntent = PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_bike)
                .setContentTitle("骑行中")
                .setContentText("正在记录轨迹，还车后自动结束")
                .setOngoing(true)
                .setContentIntent(pendingIntent)
                .addAction(0, "返回首页", homeIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    @Override
    public void onDestroy() {
        LocationUtil.stopTracking();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

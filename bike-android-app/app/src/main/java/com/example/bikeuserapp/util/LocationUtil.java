package com.example.bikeuserapp.util;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import org.json.JSONObject;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 定位工具：
 * 1. 优先使用后端位置注入坐标（答辩演示时与围栏判定保持一致）
 * 2. 其次使用本机定位
 * 3. 骑行轨迹由前台服务持续采集
 */
public final class LocationUtil {

    public interface Callback {
        void onLocated(double lng, double lat, boolean injected);

        void onFailed(String msg);
    }

    public interface PointListener {
        void onPoint(double lng, double lat, float speed);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long LOCATION_TIMEOUT = 6000;

    private static LocationManager trackingManager;
    private static LocationListener trackingListener;
    private static PointListener pointListener;

    private LocationUtil() {
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** 解析当前位置：注入优先，其次本机 GPS */
    public static void locate(Context context, Callback callback) {
        Api.get("/api/config/location", new Api.Resp() {
            @Override
            public void onOk(JSONObject res, String msg) {
                JSONObject data = res.optJSONObject("data");
                if (data != null && data.optBoolean("enabled", false)) {
                    double lng = data.optDouble("longitude", 0);
                    double lat = data.optDouble("latitude", 0);
                    if (lng != 0 && lat != 0) {
                        callback.onLocated(lng, lat, true);
                        return;
                    }
                }
                fromDevice(context, callback);
            }

            @Override
            public void onFail(String msg, int code) {
                fromDevice(context, callback);
            }
        });
    }

    private static void fromDevice(Context context, Callback callback) {
        if (!hasPermission(context)) {
            callback.onFailed("未授予定位权限，请在系统设置中开启");
            return;
        }

        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) {
            callback.onFailed("定位服务不可用");
            return;
        }

        Location best = bestLastKnown(manager);
        if (best != null) {
            callback.onLocated(best.getLongitude(), best.getLatitude(), false);
            return;
        }

        AtomicBoolean delivered = new AtomicBoolean(false);
        MAIN.postDelayed(() -> {
            if (delivered.compareAndSet(false, true)) {
                callback.onFailed("定位超时，请到空旷处重试");
            }
        }, LOCATION_TIMEOUT);

        try {
            manager.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null,
                    context.getMainExecutor(), location -> {
                        if (location != null && delivered.compareAndSet(false, true)) {
                            callback.onLocated(location.getLongitude(), location.getLatitude(), false);
                        }
                    });
        } catch (Exception e) {
            if (delivered.compareAndSet(false, true)) {
                callback.onFailed("定位失败，请检查系统定位开关");
            }
        }
    }

    private static Location bestLastKnown(LocationManager manager) {
        Location best = null;
        try {
            for (String provider : manager.getProviders(true)) {
                Location location = manager.getLastKnownLocation(provider);
                if (location != null && (best == null || location.getTime() > best.getTime())) {
                    best = location;
                }
            }
        } catch (SecurityException ignored) {
        }
        return best;
    }

    /** 骑行轨迹采集：由前台服务调用，每 5 秒或位移 5 米回调一次 */
    public static void startTracking(Context context, PointListener listener) {
        stopTracking();
        if (!hasPermission(context)) {
            return;
        }
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) {
            return;
        }

        trackingManager = manager;
        pointListener = listener;
        trackingListener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (pointListener != null && location != null) {
                    pointListener.onPoint(location.getLongitude(), location.getLatitude(), location.getSpeed());
                }
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }

            @Override
            public void onProviderEnabled(String provider) {
            }

            @Override
            public void onProviderDisabled(String provider) {
            }
        };

        try {
            if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000, 5,
                        trackingListener, Looper.getMainLooper());
            }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000, 5,
                        trackingListener, Looper.getMainLooper());
            }
        } catch (SecurityException ignored) {
        }
    }

    public static void stopTracking() {
        try {
            if (trackingManager != null && trackingListener != null) {
                trackingManager.removeUpdates(trackingListener);
            }
        } catch (Exception ignored) {
        }
        trackingManager = null;
        trackingListener = null;
        pointListener = null;
    }

    /** 打开第三方地图导航：优先高德，其次系统 geo: */
    public static void navigate(Context context, double lng, double lat, String name) {
        String label = name == null ? "还车点" : name;
        try {
            Uri amap = Uri.parse("androidamap://viewMap?sourceApplication=校园单车&poiname="
                    + Uri.encode(label) + "&lat=" + lat + "&lon=" + lng + "&dev=0");
            Intent intent = new Intent(Intent.ACTION_VIEW, amap);
            intent.setPackage("com.autonavi.minimap");
            if (intent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(intent);
                return;
            }
        } catch (Exception ignored) {
        }
        try {
            Uri geo = Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng
                    + "(" + Uri.encode(label) + ")");
            context.startActivity(new Intent(Intent.ACTION_VIEW, geo));
        } catch (Exception e) {
            Toast.makeText(context, "未安装地图应用，无法导航", Toast.LENGTH_SHORT).show();
        }
    }
}

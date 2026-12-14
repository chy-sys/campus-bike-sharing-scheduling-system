package com.example.bikeuserapp.util;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 骑行轨迹本地缓存：每 10 秒左右落库一次，断网时先存本地，
 * 订单详情页与骑行小结直接读取本机缓存回放轨迹。
 */
public final class TrackStore {

    private static final String PREFIX = "track_";
    private static final int MAX_POINTS = 3000;

    private TrackStore() {
    }

    public static void append(Context context, long orderId, double lng, double lat) {
        if (orderId <= 0) {
            return;
        }
        JSONArray points = load(context, orderId);
        long now = System.currentTimeMillis();

        if (points.length() > 0) {
            JSONObject last = points.optJSONObject(points.length() - 1);
            if (last != null) {
                double lastLng = last.optDouble("lng", 0);
                double lastLat = last.optDouble("lat", 0);
                long lastTime = last.optLong("t", 0);
                double moved = TimeUtil.distanceMeters(lastLng, lastLat, lng, lat);
                if (moved < 5 && now - lastTime < 10000) {
                    return;
                }
            }
        }

        try {
            JSONObject point = new JSONObject();
            point.put("lng", lng);
            point.put("lat", lat);
            point.put("t", now);
            if (points.length() > 0) {
                JSONObject last = points.optJSONObject(points.length() - 1);
                if (last != null) {
                    double moved = TimeUtil.distanceMeters(last.optDouble("lng", 0),
                            last.optDouble("lat", 0), lng, lat);
                    long seconds = Math.max(1, (now - last.optLong("t", now)) / 1000);
                    point.put("speed", moved / seconds);
                }
            }
            points.put(point);
            while (points.length() > MAX_POINTS) {
                points.remove(0);
            }
            SpUtil.putString(PREFIX + orderId, points.toString());
        } catch (Exception ignored) {
        }
    }

    public static JSONArray load(Context context, long orderId) {
        String raw = SpUtil.getString(PREFIX + orderId, "[]");
        try {
            return new JSONArray(raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** 轨迹总里程（米） */
    public static double distanceMeters(Context context, long orderId) {
        JSONArray points = load(context, orderId);
        double total = 0;
        for (int i = 1; i < points.length(); i++) {
            JSONObject a = points.optJSONObject(i - 1);
            JSONObject b = points.optJSONObject(i);
            if (a == null || b == null) {
                continue;
            }
            total += TimeUtil.distanceMeters(a.optDouble("lng", 0), a.optDouble("lat", 0),
                    b.optDouble("lng", 0), b.optDouble("lat", 0));
        }
        return total;
    }

    /** 转成地图脚本需要的 [[lng,lat],...] */
    public static String mapPoints(JSONArray points) {
        JSONArray array = new JSONArray();
        for (int i = 0; i < points.length(); i++) {
            JSONObject point = points.optJSONObject(i);
            if (point == null) {
                continue;
            }
            JSONArray pair = new JSONArray();
            try {
                pair.put(point.optDouble("lng", 0));
                pair.put(point.optDouble("lat", 0));
            } catch (org.json.JSONException ignored) {
                continue;
            }
            array.put(pair);
        }
        return array.toString();
    }

    public static JSONObject lastPoint(JSONArray points) {
        if (points == null || points.length() == 0) {
            return null;
        }
        return points.optJSONObject(points.length() - 1);
    }

    public static void clear(Context context, long orderId) {
        SpUtil.remove(PREFIX + orderId);
    }

    public static void clearAll(Context context) {
        SpUtil.removeStartingWith(PREFIX);
    }

    /** 缓存概览文案：3 条 · 12 KB；无缓存时返回「暂无缓存」 */
    public static String cacheSummary() {
        int[] size = SpUtil.sizeOfStartingWith(PREFIX);
        if (size[0] == 0) {
            return "暂无缓存";
        }
        return size[0] + " 条 · " + Math.max(1, size[1] / 1024) + " KB";
    }
}

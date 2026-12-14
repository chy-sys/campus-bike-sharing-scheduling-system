package com.example.bikeuserapp.util;

import org.json.JSONObject;

/** 站点数据：容量与余量是学生端首页的核心信息 */
public class StationInfo {

    public long id;
    public String name = "";
    public String area = "";
    public double lng;
    public double lat;
    public int capacity;
    public int current;
    public int fenceRadius = 100;
    public int status = 1;
    public double distance;

    public static StationInfo from(JSONObject json) {
        StationInfo info = new StationInfo();
        if (json == null) {
            return info;
        }
        info.id = json.optLong("id", 0);
        info.name = json.optString("name", "站点");
        info.area = json.optString("area", "");
        info.lng = json.optDouble("longitude", 0);
        info.lat = json.optDouble("latitude", 0);
        info.capacity = json.optInt("capacity", 0);
        info.current = json.optInt("currentCount", 0);
        info.fenceRadius = json.optInt("fenceRadius", 100);
        info.status = json.optInt("status", 1);
        return info;
    }

    public boolean validCoordinate() {
        return lng >= -180 && lng <= 180 && lat >= -90 && lat <= 90 && lng != 0 && lat != 0;
    }

    public int remaining() {
        return Math.max(0, capacity - current);
    }

    public int percent() {
        if (capacity <= 0) {
            return 0;
        }
        return Math.min(100, Math.round(current * 100f / capacity));
    }

    /** 0 充足（绿）1 紧张（黄）2 已满（红） */
    public int level() {
        int percent = percent();
        if (percent >= 90) {
            return 2;
        }
        if (percent >= 70) {
            return 1;
        }
        return 0;
    }

    public String levelText() {
        switch (level()) {
            case 2:
                return "接近满位";
            case 1:
                return "车位紧张";
            default:
                return "车位充足";
        }
    }

    public String htmlColor() {
        switch (level()) {
            case 2:
                return "#F53F3F";
            case 1:
                return "#FF7A00";
            default:
                return "#00B578";
        }
    }

    public double distanceTo(double lng2, double lat2) {
        return TimeUtil.distanceMeters(lng, lat, lng2, lat2);
    }
}

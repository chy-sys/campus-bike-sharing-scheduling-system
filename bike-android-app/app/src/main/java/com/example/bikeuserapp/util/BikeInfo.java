package com.example.bikeuserapp.util;

import org.json.JSONObject;

/** 车辆数据：状态与电量决定地图标记颜色 */
public class BikeInfo {

    public long id;
    public String number = "";
    public double lng;
    public double lat;
    public int battery;
    public int status = 1;
    public long stationId;
    public double distance;

    public static BikeInfo from(JSONObject json) {
        BikeInfo info = new BikeInfo();
        if (json == null) {
            return info;
        }
        info.id = json.optLong("id", 0);
        info.number = json.optString("bikenumber", "");
        info.lng = json.optDouble("longitude", 0);
        info.lat = json.optDouble("latitude", 0);
        info.battery = json.optInt("battery", 0);
        info.status = json.optInt("status", 1);
        info.stationId = json.optLong("stationId", 0);
        return info;
    }

    public boolean validCoordinate() {
        return lng >= -180 && lng <= 180 && lat >= -90 && lat <= 90 && lng != 0 && lat != 0;
    }

    public boolean available() {
        return status == 1;
    }

    /** 0 可骑（绿）1 低电（橙）2 故障（灰） */
    public int level() {
        if (status != 1) {
            return 2;
        }
        return battery < 30 ? 1 : 0;
    }

    public String htmlColor() {
        switch (level()) {
            case 1:
                return "#FF7A00";
            case 2:
                return "#C9CDD4";
            default:
                return "#00B578";
        }
    }

    public String stateText() {
        switch (level()) {
            case 1:
                return "低电";
            case 2:
                return "不可用";
            default:
                return "可骑";
        }
    }

    public double distanceTo(double lng2, double lat2) {
        return TimeUtil.distanceMeters(lng, lat, lng2, lat2);
    }
}

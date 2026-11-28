package com.campus.bike.common.utils;

/** 经纬度距离计算（GCJ-02 与 WGS-84 在校园尺度下可直接用球面距离近似） */
public final class GeoUtils {
    private static final double EARTH_RADIUS_METER = 6371000D;

    private GeoUtils() { }

    /** 两点球面距离，单位米 */
    public static double distanceMeter(double lng1, double lat1, double lng2, double lat2) {
        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);
        double dLat = radLat2 - radLat1;
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(radLat1) * Math.cos(radLat2)
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_METER * Math.asin(Math.sqrt(a));
    }
}

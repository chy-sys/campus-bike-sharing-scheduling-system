package com.example.bikeuserapp.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Locale;

/**
 * 时间与金额格式：后端时间统一为 ISO-8601 字符串，展示层负责本地格式化
 */
public final class TimeUtil {

    private TimeUtil() {
    }

    public static long parse(String value) {
        if (value == null) {
            return 0;
        }
        String text = value.trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
            return 0;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            // 继续按时间字符串解析
        }
        try {
            return OffsetDateTime.parse(text).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }
        try {
            return Instant.parse(text).toEpochMilli();
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }
        return 0;
    }

    /** 12-14 20:15 */
    public static String dateTime(long millis) {
        if (millis <= 0) {
            return "--";
        }
        LocalDateTime time = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
        return String.format(Locale.CHINA, "%02d-%02d %02d:%02d",
                time.getMonthValue(), time.getDayOfMonth(), time.getHour(), time.getMinute());
    }

    /** 2026-12-14 20:15 */
    public static String fullDateTime(long millis) {
        if (millis <= 0) {
            return "--";
        }
        LocalDateTime time = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
        return String.format(Locale.CHINA, "%04d-%02d-%02d %02d:%02d",
                time.getYear(), time.getMonthValue(), time.getDayOfMonth(), time.getHour(), time.getMinute());
    }

    /** 00:12:34 */
    public static String clock(long millis) {
        long total = Math.max(0, millis) / 1000;
        return String.format(Locale.CHINA, "%02d:%02d:%02d",
                total / 3600, (total % 3600) / 60, total % 60);
    }

    public static String money(double value) {
        return String.format(Locale.CHINA, "%.2f", value);
    }

    /** 米 → 0.85（公里，保留两位小数） */
    public static String km(double meters) {
        return String.format(Locale.CHINA, "%.2f", Math.max(0, meters) / 1000.0);
    }

    public static String distance(double meters) {
        if (meters < 1000) {
            return Math.round(meters) + " m";
        }
        return km(meters) + " km";
    }

    public static String duration(int minutes) {
        if (minutes < 60) {
            return minutes + " 分钟";
        }
        return (minutes / 60) + " 小时 " + (minutes % 60) + " 分钟";
    }

    public static int minutesSince(long startMillis) {
        if (startMillis <= 0) {
            return 1;
        }
        return Math.max(1, (int) ((System.currentTimeMillis() - startMillis) / 60000));
    }

    public static boolean inCurrentMonth(long millis) {
        if (millis <= 0) {
            return false;
        }
        LocalDate date = LocalDate.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
        LocalDate now = LocalDate.now();
        return date.getYear() == now.getYear() && date.getMonthValue() == now.getMonthValue();
    }

    /** 球面距离（米） */
    public static double distanceMeters(double lng1, double lat1, double lng2, double lat2) {
        double radius = 6371000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return radius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}

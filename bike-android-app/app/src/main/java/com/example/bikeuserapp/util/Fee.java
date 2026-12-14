package com.example.bikeuserapp.util;

import org.json.JSONObject;

/**
 * 计费规则：字段与后端 /api/pricing/rules 一一对应，页面只渲染不硬编码价格
 */
public class Fee {

    public double basePrice;
    public double unitPrice;
    public double dispatchFee;
    public double capPrice;
    public int baseMinutes = 30;
    public int unitMinutes = 15;
    public String ruleText = "";
    public String detailText = "";

    public static Fee from(JSONObject json) {
        Fee fee = new Fee();
        if (json == null) {
            return fee;
        }
        fee.basePrice = json.optDouble("basePrice", 0);
        fee.unitPrice = json.optDouble("unitPrice", 0);
        fee.dispatchFee = json.optDouble("dispatchFee", 0);
        fee.capPrice = json.optDouble("capPrice", 0);
        fee.baseMinutes = json.optInt("baseMinutes", 30);
        fee.unitMinutes = Math.max(1, json.optInt("unitMinutes", 15));
        fee.ruleText = json.optString("ruleText", "");
        fee.detailText = json.optString("detailText", "");
        return fee;
    }

    /** 超出起步时长后的计费单元数 */
    public int extraUnits(int minutes) {
        if (minutes <= baseMinutes) {
            return 0;
        }
        return (int) Math.ceil((minutes - baseMinutes) / (double) unitMinutes);
    }

    public double extraAmount(int minutes) {
        return unitPrice * extraUnits(minutes);
    }

    public double capDiscount(int minutes) {
        double ride = basePrice + extraAmount(minutes);
        if (capPrice > 0 && ride > capPrice) {
            return ride - capPrice;
        }
        return 0;
    }

    /** 骑行费（含封顶） */
    public double rideFee(int minutes) {
        int safeMinutes = Math.max(1, minutes);
        double ride = basePrice + extraAmount(safeMinutes);
        if (capPrice > 0 && ride > capPrice) {
            ride = capPrice;
        }
        return ride;
    }

    /** 合计：骑行费 + 可选调度费 */
    public double total(int minutes, boolean dispatch) {
        return rideFee(minutes) + (dispatch ? dispatchFee : 0);
    }

    public boolean capped(int minutes) {
        return capDiscount(minutes) > 0;
    }
}

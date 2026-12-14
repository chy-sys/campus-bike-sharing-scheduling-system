package com.example.bikeuserapp.util;

import com.example.bikeuserapp.R;

/**
 * 订单与工单状态的中文文案与配色，页面只读取状态渲染
 */
public final class StatusUtil {

    private StatusUtil() {
    }

    // 后端订单状态：0 骑行中 1 已完成 2 已取消 3 待支付
    public static String orderStatus(int status) {
        switch (status) {
            case 0:
                return "骑行中";
            case 1:
                return "已完成";
            case 2:
                return "已取消";
            case 3:
                return "待支付";
            default:
                return "未知状态";
        }
    }

    public static int orderTagBg(int status) {
        switch (status) {
            case 0:
                return R.drawable.bg_tag_green;
            case 3:
                return R.drawable.bg_tag_orange;
            case 1:
                return R.drawable.bg_tag_blue;
            default:
                return R.drawable.bg_tag_gray;
        }
    }

    public static int orderTagColor(int status) {
        switch (status) {
            case 0:
                return R.color.primary_dark;
            case 3:
                return R.color.warning;
            case 1:
                return R.color.info;
            default:
                return R.color.text_hint;
        }
    }

    // 后端报修状态：0 待处理 1 处理中 2 已修复 3 无法修复
    public static String repairStatus(int status) {
        switch (status) {
            case 0:
                return "待处理";
            case 1:
                return "处理中";
            case 2:
                return "已修复";
            case 3:
                return "无法修复";
            default:
                return "未知";
        }
    }

    public static int repairTagBg(int status) {
        switch (status) {
            case 0:
                return R.drawable.bg_tag_orange;
            case 1:
                return R.drawable.bg_tag_blue;
            case 2:
                return R.drawable.bg_tag_green;
            default:
                return R.drawable.bg_tag_gray;
        }
    }

    public static int repairTagColor(int status) {
        switch (status) {
            case 0:
                return R.color.warning;
            case 1:
                return R.color.info;
            case 2:
                return R.color.primary_dark;
            default:
                return R.color.text_hint;
        }
    }

    public static String faultType(int type) {
        switch (type) {
            case 1:
                return "刹车失灵";
            case 2:
                return "轮胎损坏";
            case 3:
                return "链条故障";
            case 4:
                return "电量不足";
            default:
                return "其他问题";
        }
    }

    public static String bikeStatus(int status) {
        switch (status) {
            case 1:
                return "可骑";
            case 2:
                return "使用中";
            case 3:
                return "故障";
            default:
                return "不可用";
        }
    }
}

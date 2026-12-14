package com.campus.bike.modules.stat.dto;

import lombok.Data;

/**
 * 单日趋势点：调度次数与订单量双线，供数据统计页折线图使用
 */
@Data
public class TrendItem {

    /** 日期 yyyy-MM-dd */
    private String date;
    /** 当日调度任务数 */
    private long dispatchCount;
    /** 当日订单数 */
    private long orderCount;
}

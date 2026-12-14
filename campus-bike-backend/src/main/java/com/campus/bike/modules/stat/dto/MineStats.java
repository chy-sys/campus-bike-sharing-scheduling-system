package com.campus.bike.modules.stat.dto;

import lombok.Data;

/**
 * 个人工作量：供运维端「我的 / 数据统计」页展示个人产出
 */
@Data
public class MineStats {

    /** 已完成调度单数 */
    private long finishedDispatch;
    /** 已办结工单数（已修复 + 无法修复） */
    private long finishedRepair;
    /** 今日调度次数 */
    private long todayDispatch;
    /** 在线时长（分钟），暂无埋点数据时返回 0 */
    private long onlineMinutes;
}

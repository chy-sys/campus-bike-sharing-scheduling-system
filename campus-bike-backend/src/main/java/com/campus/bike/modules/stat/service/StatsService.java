package com.campus.bike.modules.stat.service;

import com.campus.bike.modules.stat.dto.MineStats;
import com.campus.bike.modules.stat.dto.StatsOverview;
import com.campus.bike.modules.stat.dto.TrendItem;

import java.util.List;

/**
 * 运营数据统计：跨模块聚合用户、车辆、订单、调度、报修等指标
 */
public interface StatsService {

    /**
     * 运营数据总览
     *
     * @return 各项统计指标
     */
    StatsOverview overview();

    /**
     * 近七日调度次数与订单量趋势
     *
     * @return 按日期升序排列的趋势点
     */
    List<TrendItem> trend();

    /**
     * 个人工作量
     *
     * @param userId 当前登录用户ID
     * @return 完成调度、办结工单、今日调度等指标
     */
    MineStats mine(Long userId);

    /**
     * 运维在线心跳：记录并累计当前用户在线时长
     *
     * @param userId 当前登录用户ID
     */
    void heartbeat(Long userId);
}

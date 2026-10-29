package com.campus.bike.modules.stat.service;

import com.campus.bike.modules.stat.dto.StatsOverview;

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
}

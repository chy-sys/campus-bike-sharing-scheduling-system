package com.campus.bike.modules.order.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.modules.order.entity.RideOrder;

import java.math.BigDecimal;

public interface RideOrderService {

    /**
     * 开始骑行：校验车辆可用、用户无未结束订单，扣减起始站点车辆数
     */
    Long startRide(Long userId, Long bikeId, Long startStationId);

    /**
     * 结束骑行：计算时长与费用，更新车辆归属站点，增加目的站点车辆数
     */
    RideOrder endRide(Long orderId, Long userId, Long endStationId,
                      BigDecimal longitude, BigDecimal latitude);

    /**
     * 分页查询我的订单
     */
    IPage<RideOrder> page(long pageNum, long pageSize, Long userId, Integer status);

    /**
     * 订单详情
     */
    RideOrder getById(Long id);

    /**
     * 支付待支付账单：余额足够时扣款并置为已完成
     */
    RideOrder pay(Long orderId, Long userId);

    /**
     * 取消订单：车辆归还起始站点
     */
    void cancel(Long orderId, Long userId);

    /**
     * 计算骑行费用（分钟 → 金额）
     */
    java.math.BigDecimal calcFee(long minutes);

    /**
     * 计算骑行费用明细（起步价、超时单元、封顶减免）
     */
    com.campus.bike.modules.order.dto.FeeDetail calcFeeDetail(long minutes);

/** 定时任务：强制结算超过 4 小时仍未归还的骑行订单 */
int forceCloseOverdueRides();
}

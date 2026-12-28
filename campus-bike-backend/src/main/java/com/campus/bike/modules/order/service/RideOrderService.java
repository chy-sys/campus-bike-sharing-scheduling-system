package com.campus.bike.modules.order.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.modules.order.entity.RideOrder;

import java.math.BigDecimal;

public interface RideOrderService {

    /**
     * 开始骑行：校验车辆可用、用户无未结束订单，扣减起始站点车辆数。
     * <p>unlockType=2（手选）时额外做用户定位与车辆坐标的距离校验，防止远程占车。
     *
     * @param unlockType 开锁方式：1扫码 2手选
     * @param longitude  用户当前定位经度（手选必填）
     * @param latitude   用户当前定位纬度（手选必填）
     */
    Long startRide(Long userId, Long bikeId, Long startStationId,
                   Integer unlockType, BigDecimal longitude, BigDecimal latitude);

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
     * 取消订单：仅刚开锁（默认 60 秒内）、未发生明显位移且属于本人的骑行订单可免费取消，
     * 车辆归还起始站点。客户端未上报定位时退化为仅校验时间窗口，兼容老客户端。
     *
     * @param longitude 用户取消时上报的经度（可为空）
     * @param latitude  用户取消时上报的纬度（可为空）
     */
    void cancel(Long orderId, Long userId, BigDecimal longitude, BigDecimal latitude);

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

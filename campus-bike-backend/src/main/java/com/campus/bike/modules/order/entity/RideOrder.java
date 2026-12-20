package com.campus.bike.modules.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 骑行订单
 */
@Data
@TableName("ride_order")
public class RideOrder {

    /** 状态：0骑行中 1已完成 2已取消 3待支付 */
    public static final int STATUS_RIDING = 0;
    public static final int STATUS_FINISHED = 1;
    public static final int STATUS_CANCELLED = 2;
    /** 已还车但余额不足，账单待支付 */
    public static final int STATUS_UNPAID = 3;

    /** 申诉状态：0无 1申诉中 2已退款 */
    public static final int APPEAL_NONE = 0;
    public static final int APPEAL_PENDING = 1;
    public static final int APPEAL_REFUNDED = 2;

    /** 开锁方式：1扫码 2手选（列表点选） */
    public static final int UNLOCK_SCAN = 1;
    public static final int UNLOCK_MANUAL = 2;

    @TableId(type = IdType.AUTO)
    private Long id;
    /** 订单号 */
    private String orderNo;
    private Long userId;
    private Long bikeId;
    /** 开锁方式：1扫码 2手选，用于统计扫码失败率等 */
    private Integer unlockType;
    private Long startStationId;
    /** 起点经纬度 */
    private BigDecimal startLongitude;
    private BigDecimal startLatitude;
    private Long endStationId;
    /** 终点经纬度 */
    private BigDecimal endLongitude;
    private BigDecimal endLatitude;
    private Date startTime;
    private Date endTime;
    /** 骑行时长（分钟） */
    private Integer duration;
    /** 订单金额（元）：骑行费，封顶后金额，不含调度费 */
    private BigDecimal amount;
    /** 计费明细：起步价部分 */
    private BigDecimal baseAmount;
    /** 计费明细：超时费（封顶前） */
    private BigDecimal extraAmount;
    /** 计费明细：封顶减免 */
    private BigDecimal capDiscount;
    /** 计费明细：禁停区调度费 */
    private BigDecimal dispatchAmount;
    /** 计费规则快照（JSON），保证改价后历史账单可回溯 */
    private String billingRule;
    /** 支付时间，待支付订单为空 */
    private Date payTime;
    /** 状态 */
    private Integer status;
    /** 申诉状态：0无 1申诉中 2已退款，供列表页直接展示 */
    private Integer appealStatus;
    private Date createTime;
    private Date updateTime;
}

package com.campus.bike.modules.order.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 一次骑行的计费明细：起步价、超时单元、封顶减免、调度费逐项列明。
 * <p>
 * 还车时会把该对象序列化后写入订单 billing_rule 字段，
 * 作为账单快照，后续改价不影响历史订单的回溯。
 */
@Data
public class FeeDetail {

    /** 骑行时长（分钟） */
    private Integer minutes;
    /** 起步价包含分钟数 */
    private Integer baseMinutes;
    /** 起步价 */
    private BigDecimal basePrice;
    /** 起步价金额 */
    private BigDecimal baseAmount;
    /** 超出部分按几个计费单元收取 */
    private Integer extraUnits;
    /** 每单元单价 */
    private BigDecimal unitPrice;
    /** 超时费（封顶前） */
    private BigDecimal extraAmount;
    /** 骑行费（封顶后） */
    private BigDecimal rideAmount;
    /** 封顶价 */
    private BigDecimal capPrice;
    /** 封顶减免金额 */
    private BigDecimal capDiscount;
    /** 是否触发封顶 */
    private boolean capped;
    /** 禁停区还车调度费 */
    private BigDecimal dispatchAmount;
    /** 应付合计 = 骑行费 + 调度费 */
    private BigDecimal totalAmount;
    /** 还车时的规则文案快照 */
    private String ruleText;
}

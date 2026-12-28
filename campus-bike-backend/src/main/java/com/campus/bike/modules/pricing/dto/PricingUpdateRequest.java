package com.campus.bike.modules.pricing.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理员改价请求：仅包含允许修改的规则字段，未填写字段保持原值
 */
@Data
public class PricingUpdateRequest {

    /** 规则名称 */
    private String ruleName;
    /** 起步价（元） */
    private BigDecimal basePrice;
    /** 起步价包含分钟数 */
    private Integer baseMinutes;
    /** 超出后每单位加价（元） */
    private BigDecimal unitPrice;
    /** 每单位分钟数 */
    private Integer unitMinutes;
    /** 禁停区还车调度费（元） */
    private BigDecimal dispatchFee;
    /** 单次骑行费封顶价（元），0 表示不封顶 */
    private BigDecimal capPrice;
    /** 备注 */
    private String remark;
}

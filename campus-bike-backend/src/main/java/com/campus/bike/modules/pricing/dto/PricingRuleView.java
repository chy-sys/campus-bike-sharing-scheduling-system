package com.campus.bike.modules.pricing.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 小程序渲染用的计费规则视图：平铺字段 + 预先写好的文案
 * <p>
 * 文案由后端生成，保证页面话术与计算口径来自同一份配置。
 */
@Data
public class PricingRuleView {

    private Long id;
    private String ruleName;
    private BigDecimal basePrice;
    private Integer baseMinutes;
    private BigDecimal unitPrice;
    private Integer unitMinutes;
    private BigDecimal dispatchFee;
    private BigDecimal capPrice;

    /** 一句话规则，用于骑行中、订单卡片等窄空间 */
    private String ruleText;
    /** 逐项规则，用于开锁确认、结算确认、计费规则弹层 */
    private String detailText;
}

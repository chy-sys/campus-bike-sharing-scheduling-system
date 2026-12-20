package com.campus.bike.modules.pricing.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 骑行计费规则（唯一生效版本）
 * <p>
 * 小程序展示与后端结算共用这一份数据，改价只需更新本表，避免页面与扣款不一致。
 */
@Data
@TableName("bike_pricing_rule")
public class PricingRule {

    @TableId(type = IdType.AUTO)
    private Long id;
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
    /** 单次骑行费封顶价（元），0 或空表示不封顶 */
    private BigDecimal capPrice;
    /** 是否生效：0否 1是 */
    private Integer active;
    private String remark;
    private Date createTime;
    private Date updateTime;
}

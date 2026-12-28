package com.campus.bike.modules.pricing.service;

import com.campus.bike.modules.pricing.dto.PricingRuleView;
import com.campus.bike.modules.pricing.dto.PricingUpdateRequest;
import com.campus.bike.modules.pricing.entity.PricingRule;

/**
 * 计费规则：小程序展示与后端结算统一从这里取数
 */
public interface PricingRuleService {

    /** 当前生效规则，不存在时自动写入默认规则 */
    PricingRule current();

    /** 小程序渲染视图（含文案） */
    PricingRuleView view();

    /** 管理员改价：更新当前生效规则，返回最新视图 */
    PricingRuleView update(PricingUpdateRequest request);

    /** 一句话规则文案，用于订单快照 */
    String ruleText(PricingRule rule);
}

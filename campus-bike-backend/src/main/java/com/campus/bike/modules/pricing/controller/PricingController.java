package com.campus.bike.modules.pricing.controller;

import com.campus.bike.common.R;
import com.campus.bike.modules.pricing.dto.PricingRuleView;
import com.campus.bike.modules.pricing.service.PricingRuleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 计费规则查询：明码标价，未登录也可查看
 */
@RestController
@RequestMapping("/api/pricing")
public class PricingController {

    @Autowired
    private PricingRuleService pricingRuleService;

    @GetMapping("/rules")
    public R<PricingRuleView> rules() {
        return R.ok(pricingRuleService.view());
    }
}

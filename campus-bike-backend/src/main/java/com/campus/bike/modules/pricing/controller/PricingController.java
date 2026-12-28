package com.campus.bike.modules.pricing.controller;

import com.campus.bike.common.R;
import com.campus.bike.modules.pricing.dto.PricingRuleView;
import com.campus.bike.modules.pricing.dto.PricingUpdateRequest;
import com.campus.bike.modules.pricing.service.PricingRuleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 计费规则查询：明码标价，未登录也可查看
 * 改价仅管理员可用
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

    /**
     * 管理员改价：更新当前生效规则
     */
    @PutMapping("/rules")
    @PreAuthorize("hasRole('ADMIN')")
    public R<PricingRuleView> update(@RequestBody PricingUpdateRequest request) {
        return R.ok("改价成功", pricingRuleService.update(request));
    }
}

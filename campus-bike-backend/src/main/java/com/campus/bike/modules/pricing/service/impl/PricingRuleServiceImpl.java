package com.campus.bike.modules.pricing.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.pricing.dto.PricingRuleView;
import com.campus.bike.modules.pricing.dto.PricingUpdateRequest;
import com.campus.bike.modules.pricing.entity.PricingRule;
import com.campus.bike.modules.pricing.mapper.PricingRuleMapper;
import com.campus.bike.modules.pricing.service.PricingRuleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Service
public class PricingRuleServiceImpl implements PricingRuleService {

    @Autowired
    private PricingRuleMapper pricingRuleMapper;

    /** 不缓存：改价后下一次请求立即生效，页面与扣款保持同源 */
    @Override
    public PricingRule current() {
        List<PricingRule> rules = pricingRuleMapper.selectList(new LambdaQueryWrapper<PricingRule>()
                .eq(PricingRule::getActive, 1)
                .orderByDesc(PricingRule::getId)
                .last("LIMIT 1"));
        if (!rules.isEmpty()) {
            return rules.get(0);
        }
        PricingRule rule = defaultRule();
        pricingRuleMapper.insert(rule);
        return rule;
    }

    @Override
    public PricingRuleView view() {
        PricingRule rule = current();
        PricingRuleView view = new PricingRuleView();
        view.setId(rule.getId());
        view.setRuleName(rule.getRuleName());
        view.setBasePrice(rule.getBasePrice());
        view.setBaseMinutes(rule.getBaseMinutes());
        view.setUnitPrice(rule.getUnitPrice());
        view.setUnitMinutes(rule.getUnitMinutes());
        view.setDispatchFee(rule.getDispatchFee());
        view.setCapPrice(rule.getCapPrice());
        view.setRuleText(ruleText(rule));
        view.setDetailText(detailText(rule));
        return view;
    }

    @Override
    public PricingRuleView update(PricingUpdateRequest request) {
        PricingRule rule = current();
        if (request.getBasePrice() != null) {
            if (request.getBasePrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException("起步价必须大于 0");
            }
            rule.setBasePrice(request.getBasePrice());
        }
        if (request.getBaseMinutes() != null) {
            if (request.getBaseMinutes() <= 0) {
                throw new BizException("起步包含分钟数必须大于 0");
            }
            rule.setBaseMinutes(request.getBaseMinutes());
        }
        if (request.getUnitPrice() != null) {
            if (request.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException("超时加价不能为负");
            }
            rule.setUnitPrice(request.getUnitPrice());
        }
        if (request.getUnitMinutes() != null) {
            if (request.getUnitMinutes() <= 0) {
                throw new BizException("计费单元分钟数必须大于 0");
            }
            rule.setUnitMinutes(request.getUnitMinutes());
        }
        if (request.getDispatchFee() != null) {
            if (request.getDispatchFee().compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException("调度费不能为负");
            }
            rule.setDispatchFee(request.getDispatchFee());
        }
        if (request.getCapPrice() != null && request.getCapPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException("封顶价不能为负");
        }
        if (request.getCapPrice() != null) {
            rule.setCapPrice(request.getCapPrice());
        }
        if (request.getRuleName() != null && !request.getRuleName().isEmpty()) {
            rule.setRuleName(request.getRuleName());
        }
        if (request.getRemark() != null) {
            rule.setRemark(request.getRemark());
        }
        rule.setUpdateTime(new Date());
        pricingRuleMapper.updateById(rule);
        return view();
    }

    /** 一句话规则：1.5 元 / 30 分钟，超出每 15 分钟加 1 元 */
    @Override
    public String ruleText(PricingRule rule) {
        StringBuilder sb = new StringBuilder();
        sb.append(money(rule.getBasePrice())).append(" 元 / ")
                .append(rule.getBaseMinutes()).append(" 分钟")
                .append("，超出每 ").append(rule.getUnitMinutes()).append(" 分钟加 ")
                .append(money(rule.getUnitPrice())).append(" 元");
        if (positive(rule.getCapPrice())) {
            sb.append("，单次封顶 ").append(money(rule.getCapPrice())).append(" 元");
        }
        return sb.toString();
    }

    /** 逐项规则，用户看完能自己算出这趟多少钱 */
    private String detailText(PricingRule rule) {
        StringBuilder sb = new StringBuilder();
        sb.append("起步价 ").append(money(rule.getBasePrice())).append(" 元（含前 ")
                .append(rule.getBaseMinutes()).append(" 分钟），不足 ")
                .append(rule.getBaseMinutes()).append(" 分钟按 ").append(rule.getBaseMinutes()).append(" 分钟计");
        sb.append("；超出后每 ").append(rule.getUnitMinutes()).append(" 分钟加收 ")
                .append(money(rule.getUnitPrice())).append(" 元，不足一个计费单元按一个计");
        if (positive(rule.getDispatchFee())) {
            sb.append("；禁停区还车另收调度费 ").append(money(rule.getDispatchFee())).append(" 元");
        }
        if (positive(rule.getCapPrice())) {
            sb.append("；单次骑行费封顶 ").append(money(rule.getCapPrice())).append(" 元");
        }
        return sb.toString();
    }

    private boolean positive(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0;
    }

    private String money(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    private PricingRule defaultRule() {
        PricingRule rule = new PricingRule();
        rule.setRuleName("默认计费规则");
        rule.setBasePrice(new BigDecimal("1.50"));
        rule.setBaseMinutes(30);
        rule.setUnitPrice(new BigDecimal("1.00"));
        rule.setUnitMinutes(15);
        rule.setDispatchFee(new BigDecimal("5.00"));
        rule.setCapPrice(new BigDecimal("20.00"));
        rule.setActive(1);
        rule.setRemark("系统默认规则：1.5 元 / 30 分钟，超出每 15 分钟 1 元");
        return rule;
    }
}

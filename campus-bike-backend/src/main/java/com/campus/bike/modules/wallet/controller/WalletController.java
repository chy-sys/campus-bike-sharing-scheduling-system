package com.campus.bike.modules.wallet.controller;

import com.campus.bike.common.R;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.modules.wallet.dto.RechargeRequest;
import com.campus.bike.modules.wallet.entity.WalletTransaction;
import com.campus.bike.modules.wallet.service.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    @Autowired
    private WalletService walletService;

    @PostMapping("/recharge")
    public R<Map<String, Object>> recharge(@Valid @RequestBody RechargeRequest request,
                                           HttpServletRequest httpRequest) {
        Long userId = (Long) httpRequest.getAttribute(Constants.ATTR_USER_ID);
        BigDecimal balance = walletService.recharge(userId, request.getAmount(), request.getRemark());
        return R.ok(data("balance", balance));
    }

    @GetMapping("/transactions")
    public R<List<WalletTransaction>> transactions(HttpServletRequest httpRequest) {
        Long userId = (Long) httpRequest.getAttribute(Constants.ATTR_USER_ID);
        return R.ok(walletService.listByUser(userId));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public R<com.baomidou.mybatisplus.core.metadata.IPage<WalletTransaction>> all(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "20") long pageSize,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String type) {
        return R.ok(walletService.page(pageNum, pageSize, userId, type));
    }

    private Map<String, Object> data(String key, Object value) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put(key, value);
        return map;
    }
}

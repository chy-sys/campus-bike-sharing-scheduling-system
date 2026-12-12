package com.campus.bike.modules.wallet.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.modules.wallet.entity.WalletTransaction;

import java.math.BigDecimal;
import java.util.List;

public interface WalletService {
    BigDecimal recharge(Long userId, BigDecimal amount, String remark);

    /** 骑行扣费，bizNo 由订单号生成，保证幂等 */
    BigDecimal pay(Long userId, BigDecimal amount, Long orderId, String remark);

    BigDecimal refund(Long userId, BigDecimal amount, Long orderId, String reason);

    /** 违停扣费 */
    BigDecimal fine(Long userId, BigDecimal amount, Long orderId, String reason);

    /** 查询当前余额，不存在用户返回 ZERO */
    BigDecimal balance(Long userId);

    IPage<WalletTransaction> page(long pageNum, long pageSize, Long userId, String type);

    List<WalletTransaction> listByUser(Long userId);
}

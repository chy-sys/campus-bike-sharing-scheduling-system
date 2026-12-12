package com.campus.bike.modules.wallet.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.mapper.UserMapper;
import com.campus.bike.modules.wallet.entity.WalletTransaction;
import com.campus.bike.modules.wallet.mapper.WalletTransactionMapper;
import com.campus.bike.modules.wallet.service.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class WalletServiceImpl implements WalletService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private WalletTransactionMapper transactionMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal recharge(Long userId, BigDecimal amount, String remark) {
        return change(userId, amount, "RECHARGE", "RC" + UUID.randomUUID().toString().replace("-", ""), null, remark);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal pay(Long userId, BigDecimal amount, Long orderId, String remark) {
        return change(userId, amount.negate(), "PAY", "PAY_ORDER_" + orderId, orderId, remark);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal refund(Long userId, BigDecimal amount, Long orderId, String reason) {
        return change(userId, amount, "REFUND", "REFUND_ORDER_" + orderId, orderId, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal fine(Long userId, BigDecimal amount, Long orderId, String reason) {
        return change(userId, amount.negate(), "FINE",
                "FINE_" + (orderId == null ? UUID.randomUUID().toString().replace("-", "") : orderId),
                orderId, reason);
    }

    @Override
    public BigDecimal balance(Long userId) {
        if (userId == null) return BigDecimal.ZERO;
        User user = userMapper.selectById(userId);
        return user == null || user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
    }

    @Override
    public IPage<WalletTransaction> page(long pageNum, long pageSize, Long userId, String type) {
        LambdaQueryWrapper<WalletTransaction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(userId != null, WalletTransaction::getUserId, userId)
                .eq(type != null && !type.isEmpty(), WalletTransaction::getType, type)
                .orderByDesc(WalletTransaction::getId);
        return transactionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<WalletTransaction> listByUser(Long userId) {
        LambdaQueryWrapper<WalletTransaction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WalletTransaction::getUserId, userId).orderByDesc(WalletTransaction::getId);
        return transactionMapper.selectList(wrapper);
    }

    /** 幂等变更余额：同一 bizNo 只入账一次 */
    private BigDecimal change(Long userId, BigDecimal delta, String type, String bizNo,
                              Long orderId, String remark) {
        if (userId == null || delta == null || delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new BizException("钱包变更参数无效");
        }
        LambdaQueryWrapper<WalletTransaction> exists = new LambdaQueryWrapper<>();
        exists.eq(WalletTransaction::getBizNo, bizNo);
        WalletTransaction old = transactionMapper.selectOne(exists);
        if (old != null) {
            User user = userMapper.selectById(userId);
            return user == null ? BigDecimal.ZERO : user.getBalance();
        }

        User user = userMapper.selectById(userId);
        if (user == null) throw new BizException("用户不存在");
        BigDecimal before = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        // 允许欠费（负余额），下一次开锁前由 startRide 拦截；所有资金变化仍完整记账
        BigDecimal after = before.add(delta);

        User update = new User();
        update.setId(userId);
        update.setBalance(after.setScale(2, BigDecimal.ROUND_HALF_UP));
        update.setUpdateTime(new Date());
        userMapper.updateById(update);

        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setType(type);
        tx.setAmount(delta.setScale(2, BigDecimal.ROUND_HALF_UP));
        tx.setBalanceAfter(update.getBalance());
        tx.setBizNo(bizNo);
        tx.setOrderId(orderId);
        tx.setRemark(remark);
        tx.setCreateTime(new Date());
        transactionMapper.insert(tx);
        return update.getBalance();
    }
}

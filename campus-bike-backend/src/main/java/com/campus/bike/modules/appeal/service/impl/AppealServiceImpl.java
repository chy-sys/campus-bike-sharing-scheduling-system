package com.campus.bike.modules.appeal.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.appeal.dto.HandleAppealRequest;
import com.campus.bike.modules.appeal.entity.OrderAppeal;
import com.campus.bike.modules.appeal.mapper.OrderAppealMapper;
import com.campus.bike.modules.appeal.service.AppealService;
import com.campus.bike.modules.order.entity.RideOrder;
import com.campus.bike.modules.order.mapper.RideOrderMapper;
import com.campus.bike.modules.wallet.service.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Service
public class AppealServiceImpl implements AppealService {

    @Autowired
    private OrderAppealMapper appealMapper;
    @Autowired
    private RideOrderMapper rideOrderMapper;
    @Autowired
    private WalletService walletService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(Long orderId, Long userId, String reason) {
        RideOrder order = rideOrderMapper.selectById(orderId);
        if (order == null) throw new BizException("订单不存在");
        if (userId != null && !userId.equals(order.getUserId())) throw new BizException("只能申诉本人订单");

        LambdaQueryWrapper<OrderAppeal> exists = new LambdaQueryWrapper<>();
        exists.eq(OrderAppeal::getOrderId, orderId).eq(OrderAppeal::getStatus, OrderAppeal.STATUS_PENDING);
        if (appealMapper.selectCount(exists) > 0) throw new BizException("该订单已有待处理申诉");

        Date now = new Date();
        OrderAppeal appeal = new OrderAppeal();
        appeal.setOrderId(orderId);
        appeal.setUserId(order.getUserId());
        appeal.setReason(reason);
        appeal.setStatus(OrderAppeal.STATUS_PENDING);
        appeal.setCreateTime(now);
        appeal.setUpdateTime(now);
        appealMapper.insert(appeal);
        return appeal.getId();
    }

    @Override
    public IPage<OrderAppeal> page(long pageNum, long pageSize, Integer status) {
        LambdaQueryWrapper<OrderAppeal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, OrderAppeal::getStatus, status).orderByDesc(OrderAppeal::getId);
        return appealMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<OrderAppeal> listByUser(Long userId) {
        LambdaQueryWrapper<OrderAppeal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OrderAppeal::getUserId, userId).orderByDesc(OrderAppeal::getId);
        return appealMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long id, Long handlerId, boolean approve, String handleResult) {
        OrderAppeal appeal = appealMapper.selectById(id);
        if (appeal == null) throw new BizException("申诉不存在");
        if (!Integer.valueOf(OrderAppeal.STATUS_PENDING).equals(appeal.getStatus())) {
            throw new BizException("该申诉已处理");
        }

        if (approve) {
            RideOrder order = rideOrderMapper.selectById(appeal.getOrderId());
            if (order == null || order.getAmount() == null) throw new BizException("订单金额无效，无法退款");
            BigDecimal amount = order.getAmount();
            if (amount.compareTo(BigDecimal.ZERO) <= 0) throw new BizException("订单金额为0，无需退款");
            walletService.refund(order.getUserId(), amount, order.getId(),
                    handleResult == null ? "订单申诉通过" : handleResult);
        }

        OrderAppeal update = new OrderAppeal();
        update.setId(id);
        update.setStatus(approve ? OrderAppeal.STATUS_APPROVED : OrderAppeal.STATUS_REJECTED);
        update.setHandleResult(handleResult);
        update.setHandlerId(handlerId);
        update.setUpdateTime(new Date());
        appealMapper.updateById(update);
    }
}

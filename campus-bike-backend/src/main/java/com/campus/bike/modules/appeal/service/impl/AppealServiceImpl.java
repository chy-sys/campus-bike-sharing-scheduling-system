package com.campus.bike.modules.appeal.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.appeal.dto.AppealRequest;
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

    /** 申诉有效期：订单结束 7 天内 */
    private static final long APPEAL_VALID_DAYS = 7;

    @Autowired
    private OrderAppealMapper appealMapper;
    @Autowired
    private RideOrderMapper rideOrderMapper;
    @Autowired
    private WalletService walletService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(Long orderId, Long userId, AppealRequest request) {
        RideOrder order = rideOrderMapper.selectById(orderId);
        if (order == null) throw new BizException("订单不存在");
        if (userId != null && !userId.equals(order.getUserId())) throw new BizException("只能申诉本人订单");
        // 只有已完成的订单可申诉
        if (!Integer.valueOf(RideOrder.STATUS_FINISHED).equals(order.getStatus())) {
            throw new BizException("仅已完成的订单可以申诉");
        }
        // 已退款订单不允许再次申诉，避免重复退款
        if (Integer.valueOf(RideOrder.APPEAL_REFUNDED).equals(order.getAppealStatus())) {
            throw new BizException("该订单已退款，无需重复申诉");
        }
        // 7 天内可申诉
        Date base = order.getEndTime() != null ? order.getEndTime() : order.getCreateTime();
        if (base != null) {
            long days = (System.currentTimeMillis() - base.getTime()) / (1000L * 60 * 60 * 24);
            if (days > APPEAL_VALID_DAYS) throw new BizException("已超过 7 天申诉有效期");
        }

        // 同一订单不允许重复待处理申诉
        LambdaQueryWrapper<OrderAppeal> exists = new LambdaQueryWrapper<>();
        exists.eq(OrderAppeal::getOrderId, orderId).eq(OrderAppeal::getStatus, OrderAppeal.STATUS_PENDING);
        if (appealMapper.selectCount(exists) > 0) throw new BizException("该订单已有待处理申诉");

        Date now = new Date();
        OrderAppeal appeal = new OrderAppeal();
        appeal.setOrderId(orderId);
        appeal.setUserId(order.getUserId());
        appeal.setReasonType(request.getReasonType());
        appeal.setReason(request.getReason());
        appeal.setImage(request.getImage());
        appeal.setStatus(OrderAppeal.STATUS_PENDING);
        appeal.setRefundAmount(BigDecimal.ZERO);
        appeal.setCreateTime(now);
        appeal.setUpdateTime(now);
        appealMapper.insert(appeal);

        // 订单标记为申诉中，列表页可直接展示
        updateOrderAppealStatus(orderId, RideOrder.APPEAL_PENDING, now);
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
    public OrderAppeal getById(Long id) {
        OrderAppeal appeal = appealMapper.selectById(id);
        if (appeal == null) throw new BizException("申诉不存在");
        return appeal;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long id, Long handlerId, HandleAppealRequest request) {
        OrderAppeal appeal = appealMapper.selectById(id);
        if (appeal == null) throw new BizException("申诉不存在");
        if (!Integer.valueOf(OrderAppeal.STATUS_PENDING).equals(appeal.getStatus())) {
            throw new BizException("该申诉已处理");
        }

        int decision = resolveDecision(request);
        RideOrder order = rideOrderMapper.selectById(appeal.getOrderId());
        if (order == null) throw new BizException("订单不存在");

        BigDecimal refund = BigDecimal.ZERO;
        if (decision == HandleAppealRequest.DECISION_FULL) {
            if (order.getAmount() == null || order.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException("订单金额无效，无法退款");
            }
            refund = order.getAmount();
        } else if (decision == HandleAppealRequest.DECISION_PARTIAL) {
            BigDecimal req = request.getRefundAmount();
            if (req == null || req.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException("请填写有效的部分退款金额");
            }
            if (order.getAmount() != null && req.compareTo(order.getAmount()) > 0) {
                throw new BizException("退款金额不能超过订单金额");
            }
            refund = req;
        }

        // 实际退款：落虚拟钱包流水，余额增加
        if (refund.compareTo(BigDecimal.ZERO) > 0) {
            String reason = request.getHandleResult() == null || request.getHandleResult().isEmpty()
                    ? "订单申诉退款" : request.getHandleResult();
            walletService.refund(order.getUserId(), refund, order.getId(), reason);
            // 订单标记为已退款
            updateOrderAppealStatus(order.getId(), RideOrder.APPEAL_REFUNDED, new Date());
        } else {
            // 驳回：解除申诉中
            updateOrderAppealStatus(order.getId(), RideOrder.APPEAL_NONE, new Date());
        }

        OrderAppeal update = new OrderAppeal();
        update.setId(id);
        update.setStatus(decision == HandleAppealRequest.DECISION_REJECT
                ? OrderAppeal.STATUS_REJECTED : OrderAppeal.STATUS_APPROVED);
        update.setRefundAmount(refund);
        update.setHandleResult(request.getHandleResult());
        update.setHandlerId(handlerId);
        update.setUpdateTime(new Date());
        appealMapper.updateById(update);
    }

    /** 解析裁决类型，兼容旧版 approve 布尔参数 */
    private int resolveDecision(HandleAppealRequest request) {
        Integer decision = request.getDecision();
        if (decision != null) {
            if (decision >= 1 && decision <= 3) return decision;
            throw new BizException("无效的裁决类型");
        }
        // 兼容旧接口：approve=true 视为退全款，false 视为驳回
        Boolean approve = request.getApprove();
        if (approve != null) {
            return approve ? HandleAppealRequest.DECISION_FULL : HandleAppealRequest.DECISION_REJECT;
        }
        throw new BizException("请选择处理结果");
    }

    private void updateOrderAppealStatus(Long orderId, int appealStatus, Date now) {
        RideOrder upd = new RideOrder();
        upd.setId(orderId);
        upd.setAppealStatus(appealStatus);
        upd.setUpdateTime(now);
        rideOrderMapper.updateById(upd);
    }
}

package com.campus.bike.modules.repair.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.repair.entity.RepairOrder;
import com.campus.bike.modules.repair.mapper.RepairOrderMapper;
import com.campus.bike.modules.repair.service.RepairOrderService;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.mapper.UserMapper;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * 报修工单业务：报修 → 自动派单 → 受理 → 处理完成 → 用户评价
 */
@Service
public class RepairOrderServiceImpl implements RepairOrderService {

    @Autowired
    private RepairOrderMapper repairOrderMapper;
    @Autowired
    private BikeMapper bikeMapper;
    @Autowired
    private UserMapper userMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(Long reporterId, Long bikeId, Integer faultType, String description,
                       String images, BigDecimal longitude, BigDecimal latitude) {
        Bike bike = bikeMapper.selectById(bikeId);
        if (bike == null) {
            throw new BizException("车辆不存在");
        }

        // 使用中的车辆不允许报修，避免骑行途中被误判故障
        if (Integer.valueOf(Constants.BIKE_STATUS_IN_USE).equals(bike.getStatus())) {
            throw new BizException("该车辆正在骑行中，暂不能报修");
        }

        Bike bikeUpdate = new Bike();
        bikeUpdate.setId(bikeId);
        bikeUpdate.setStatus(Constants.BIKE_STATUS_FAULT);
        bikeUpdate.setUpdateTime(new Date());
        bikeMapper.updateById(bikeUpdate);

        Date now = new Date();
        int priority = (Integer.valueOf(1).equals(faultType) || Integer.valueOf(2).equals(faultType)) ? 2 : 1;
        int deadlineHours = priority == 2 ? 4 : 24;
        Long autoHandler = pickLeastBusyStaff();

        RepairOrder order = new RepairOrder();
        order.setBikeId(bikeId);
        order.setReporterId(reporterId);
        order.setFaultType(faultType);
        order.setDescription(description);
        order.setImages(images);
        order.setLongitude(longitude);
        order.setLatitude(latitude);
        order.setStatus(RepairOrder.STATUS_PENDING);
        order.setPriorityLevel(priority);
        order.setDeadlineAt(new Date(now.getTime() + deadlineHours * 3600L * 1000L));
        if (autoHandler != null) {
            order.setHandlerId(autoHandler);
            order.setAutoAssigned(1);
        } else {
            order.setAutoAssigned(0);
        }
        order.setCreateTime(now);
        order.setUpdateTime(now);
        repairOrderMapper.insert(order);
        return order.getId();
    }

    /** 按当前在办工单数量选择最空闲的运维人员；系统未积累位置数据时用工作量近似 */
    private Long pickLeastBusyStaff() {
        List<User> staff = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, Constants.ROLE_STAFF)
                .eq(User::getStatus, 1));
        Long best = null;
        long min = Long.MAX_VALUE;
        for (User user : staff) {
            Long count = repairOrderMapper.selectCount(new LambdaQueryWrapper<RepairOrder>()
                    .eq(RepairOrder::getHandlerId, user.getId())
                    .in(RepairOrder::getStatus, RepairOrder.STATUS_PENDING, RepairOrder.STATUS_HANDLING));
            long c = count == null ? 0L : count;
            if (c < min) {
                min = c;
                best = user.getId();
            }
        }
        return best;
    }

    @Override
    public void assign(Long id, Long handlerId) {
        RepairOrder order = getById(id);
        if (!Integer.valueOf(RepairOrder.STATUS_PENDING).equals(order.getStatus())) {
            throw new BizException("只有待处理的工单可以受理");
        }
        RepairOrder update = new RepairOrder();
        update.setId(id);
        update.setStatus(RepairOrder.STATUS_HANDLING);
        update.setHandlerId(handlerId);
        update.setUpdateTime(new Date());
        repairOrderMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finish(Long id, Long handlerId, String handleResult, boolean fixed) {
        RepairOrder order = getById(id);
        if (Integer.valueOf(RepairOrder.STATUS_FIXED).equals(order.getStatus())
                || Integer.valueOf(RepairOrder.STATUS_UNFIXABLE).equals(order.getStatus())) {
            throw new BizException("工单已处理完成");
        }
        // 办结前必须先受理，防止待处理工单跳过受理环节直接办结
        if (!Integer.valueOf(RepairOrder.STATUS_HANDLING).equals(order.getStatus())) {
            throw new BizException("请先受理工单，再执行办结");
        }

        Date now = new Date();
        if (fixed) {
            Bike bikeUpdate = new Bike();
            bikeUpdate.setId(order.getBikeId());
            bikeUpdate.setStatus(Constants.BIKE_STATUS_AVAILABLE);
            bikeUpdate.setUpdateTime(now);
            bikeMapper.updateById(bikeUpdate);
        }

        RepairOrder update = new RepairOrder();
        update.setId(id);
        update.setStatus(fixed ? RepairOrder.STATUS_FIXED : RepairOrder.STATUS_UNFIXABLE);
        update.setHandlerId(handlerId);
        update.setHandleResult(handleResult);
        update.setFinishTime(now);
        update.setUpdateTime(now);
        repairOrderMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rate(Long id, Long userId, Integer score, String comment) {
        RepairOrder order = getById(id);
        if (userId != null && !userId.equals(order.getReporterId())) {
            throw new BizException("只能评价本人提交的工单");
        }
        if (!Integer.valueOf(RepairOrder.STATUS_FIXED).equals(order.getStatus())
                && !Integer.valueOf(RepairOrder.STATUS_UNFIXABLE).equals(order.getStatus())) {
            throw new BizException("工单办结后才能评价");
        }
        RepairOrder update = new RepairOrder();
        update.setId(id);
        update.setRatingScore(score);
        update.setRatingComment(comment);
        update.setUpdateTime(new Date());
        repairOrderMapper.updateById(update);
    }

    @Override
    public List<RepairOrder> overdue() {
        return repairOrderMapper.selectList(new LambdaQueryWrapper<RepairOrder>()
                .lt(RepairOrder::getDeadlineAt, new Date())
                .in(RepairOrder::getStatus, RepairOrder.STATUS_PENDING, RepairOrder.STATUS_HANDLING)
                .orderByAsc(RepairOrder::getDeadlineAt));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int escalateOverdue() {
        List<RepairOrder> list = overdue();
        int changed = 0;
        for (RepairOrder order : list) {
            if (!Integer.valueOf(2).equals(order.getPriorityLevel())) {
                RepairOrder update = new RepairOrder();
                update.setId(order.getId());
                update.setPriorityLevel(2);
                update.setUpdateTime(new Date());
                repairOrderMapper.updateById(update);
                changed++;
            }
        }
        return changed;
    }

    @Override
    public IPage<RepairOrder> page(long pageNum, long pageSize, Integer status, Long reporterId) {
        LambdaQueryWrapper<RepairOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, RepairOrder::getStatus, status)
                .eq(reporterId != null, RepairOrder::getReporterId, reporterId)
                .orderByDesc(RepairOrder::getId);
        return repairOrderMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public RepairOrder getById(Long id) {
        RepairOrder order = repairOrderMapper.selectById(id);
        if (order == null) {
            throw new BizException("报修工单不存在");
        }
        return order;
    }
}

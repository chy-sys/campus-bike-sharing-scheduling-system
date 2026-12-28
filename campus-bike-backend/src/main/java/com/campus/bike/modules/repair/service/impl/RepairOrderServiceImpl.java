package com.campus.bike.modules.repair.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.common.utils.GeoUtils;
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

    /** 运维无定位数据时的假定距离（米）：使无定位者仍可被派单，但优先级低于就近者 */
    private static final double NO_LOCATION_DISTANCE_METER = 3000;
    /** 每单在办工单等效的调度距离（米）：把工作量折算进距离，与位置统一打分 */
    private static final double DISTANCE_EQUIVALENT_PER_ORDER_METER = 2000;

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
        Long autoHandler = pickBestStaff(bike, longitude, latitude, faultType);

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

    /**
     * 智能派单：在「技能匹配」的前提下，综合「就近位置 + 在办工作量」为每位运维打分，取最优。
     * 优先用报修上报坐标，缺失时用车辆坐标；无定位数据时退化为纯工作量（保证有单必派）。
     */
    private Long pickBestStaff(Bike bike, BigDecimal reportLng, BigDecimal reportLat, Integer faultType) {
        List<User> staff = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, Constants.ROLE_STAFF)
                .eq(User::getStatus, 1));
        if (staff.isEmpty()) {
            return null;
        }

        BigDecimal lng = reportLng != null ? reportLng : bike.getLongitude();
        BigDecimal lat = reportLat != null ? reportLat : bike.getLatitude();

        Long best = null;
        double bestScore = Double.MAX_VALUE;
        for (User user : staff) {
            // 技能过滤：有技能标签且不含本故障类型时跳过（空标签视为全能）
            if (faultType != null && !matchesSkill(user.getSkillTags(), faultType)) {
                continue;
            }
            long workload = inProgressCount(user.getId());
            double distance = distanceTo(user, lng, lat);
            double score = distance + workload * DISTANCE_EQUIVALENT_PER_ORDER_METER;
            if (score < bestScore) {
                bestScore = score;
                best = user.getId();
            }
        }

        // 技能过滤后无人匹配：忽略技能维度兜底，仍按位置 + 工作量派单，保证有单必派
        if (best == null) {
            best = pickLeastBusyStaff();
        }
        return best;
    }

    /** 兜底：按当前在办工单数量选择最空闲的运维人员（无位置/技能数据时使用） */
    private Long pickLeastBusyStaff() {
        List<User> staff = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, Constants.ROLE_STAFF)
                .eq(User::getStatus, 1));
        Long best = null;
        long min = Long.MAX_VALUE;
        for (User user : staff) {
            long c = inProgressCount(user.getId());
            if (c < min) {
                min = c;
                best = user.getId();
            }
        }
        return best;
    }

    /** 某运维当前在办（待处理 + 处理中）工单数 */
    private long inProgressCount(Long handlerId) {
        Long count = repairOrderMapper.selectCount(new LambdaQueryWrapper<RepairOrder>()
                .eq(RepairOrder::getHandlerId, handlerId)
                .in(RepairOrder::getStatus, RepairOrder.STATUS_PENDING, RepairOrder.STATUS_HANDLING));
        return count == null ? 0L : count;
    }

    /** 运维与故障点的直线距离（米）；无定位数据时用较大默认距离，避免无定位者被优先或排除 */
    private double distanceTo(User user, BigDecimal lng, BigDecimal lat) {
        if (user.getLongitude() == null || user.getLatitude() == null || lng == null || lat == null) {
            return NO_LOCATION_DISTANCE_METER;
        }
        return GeoUtils.distanceMeter(user.getLongitude().doubleValue(), user.getLatitude().doubleValue(),
                lng.doubleValue(), lat.doubleValue());
    }

    /** 技能标签是否包含指定故障类型（空/空白标签视为全能） */
    private boolean matchesSkill(String skillTags, Integer faultType) {
        if (skillTags == null || skillTags.trim().isEmpty()) {
            return true;
        }
        String target = String.valueOf(faultType);
        for (String tag : skillTags.split(",")) {
            if (target.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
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

        // 受理即进入维修中：故障车辆 → 维修中(3)，与可用、故障区分开
        Bike bikeUpdate = new Bike();
        bikeUpdate.setId(order.getBikeId());
        bikeUpdate.setStatus(Constants.BIKE_STATUS_REPAIRING);
        bikeUpdate.setUpdateTime(new Date());
        bikeMapper.updateById(bikeUpdate);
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
        // 办结：修复则恢复可用(1)；无法修复则回到故障(0)（从维修中(3)流转，继续待处理/报废）
        Bike bikeUpdate = new Bike();
        bikeUpdate.setId(order.getBikeId());
        bikeUpdate.setStatus(fixed ? Constants.BIKE_STATUS_AVAILABLE : Constants.BIKE_STATUS_FAULT);
        bikeUpdate.setUpdateTime(now);
        bikeMapper.updateById(bikeUpdate);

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

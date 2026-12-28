package com.campus.bike.modules.stat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.modules.dispatch.entity.DispatchTask;
import com.campus.bike.modules.dispatch.mapper.DispatchTaskMapper;
import com.campus.bike.modules.order.entity.RideOrder;
import com.campus.bike.modules.order.mapper.RideOrderMapper;
import com.campus.bike.modules.repair.entity.RepairOrder;
import com.campus.bike.modules.repair.mapper.RepairOrderMapper;
import com.campus.bike.modules.station.mapper.StationMapper;
import com.campus.bike.modules.stat.dto.MineStats;
import com.campus.bike.modules.stat.dto.StatsOverview;
import com.campus.bike.modules.stat.dto.TrendItem;
import com.campus.bike.modules.stat.mapper.StaffOnlineLogMapper;
import com.campus.bike.modules.stat.service.StatsService;
import com.campus.bike.modules.user.mapper.UserMapper;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 运营数据统计：聚合各业务模块数据，计算周转率、故障率、办结率等核心指标
 */
@Service
public class StatsServiceImpl implements StatsService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private BikeMapper bikeMapper;
    @Autowired
    private StationMapper stationMapper;
    @Autowired
    private RideOrderMapper rideOrderMapper;
    @Autowired
    private DispatchTaskMapper dispatchTaskMapper;
    @Autowired
    private RepairOrderMapper repairOrderMapper;
    @Autowired
    private StaffOnlineLogMapper staffOnlineLogMapper;

    @Override
    public StatsOverview overview() {
        Date todayStart = todayStart();

        StatsOverview stats = new StatsOverview();
        stats.setUserTotal(userMapper.selectCount(null));
        stats.setStationTotal(stationMapper.selectCount(null));

        stats.setBikeTotal(bikeMapper.selectCount(null));
        stats.setBikeAvailable(countBike(Constants.BIKE_STATUS_AVAILABLE));
        stats.setBikeFault(countBike(Constants.BIKE_STATUS_FAULT));
        stats.setBikeRepairing(countBike(Constants.BIKE_STATUS_REPAIRING));

        stats.setOrderTotal(rideOrderMapper.selectCount(null));
        stats.setOrderToday(countOrderToday(todayStart));
        stats.setOrderAmountTotal(sumOrderAmount());

        stats.setDispatchTotal(dispatchTaskMapper.selectCount(null));
        stats.setDispatchFinished(countDispatch(DispatchTask.STATUS_FINISHED));
        stats.setDispatchToday(countDispatchToday(todayStart));

        stats.setRepairTotal(repairOrderMapper.selectCount(null));
        stats.setRepairFinished(countRepairFinished());

        stats.setBikeTurnoverRate(ratio(stats.getOrderTotal(), stats.getBikeTotal()));
        stats.setFaultRate(ratio(stats.getBikeFault(), stats.getBikeTotal()));
        stats.setRepairFinishRate(ratio(stats.getRepairFinished(), stats.getRepairTotal()));

        return stats;
    }

    @Override
    public List<TrendItem> trend() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date today = cal.getTime();
        Date start = new Date(today.getTime() - 6L * 24 * 3600 * 1000);

        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");

        // 用 LinkedHashMap 保证按日期升序输出
        Map<String, long[]> buckets = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            buckets.put(fmt.format(new Date(today.getTime() - i * 24L * 3600 * 1000)), new long[]{0, 0});
        }

        List<DispatchTask> tasks = dispatchTaskMapper.selectList(new LambdaQueryWrapper<DispatchTask>()
                .ge(DispatchTask::getCreateTime, start));
        for (DispatchTask task : tasks) {
            if (task.getCreateTime() == null) {
                continue;
            }
            long[] arr = buckets.get(fmt.format(task.getCreateTime()));
            if (arr != null) {
                arr[0]++;
            }
        }

        List<RideOrder> orders = rideOrderMapper.selectList(new LambdaQueryWrapper<RideOrder>()
                .ge(RideOrder::getCreateTime, start));
        for (RideOrder order : orders) {
            if (order.getCreateTime() == null) {
                continue;
            }
            long[] arr = buckets.get(fmt.format(order.getCreateTime()));
            if (arr != null) {
                arr[1]++;
            }
        }

        List<TrendItem> result = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : buckets.entrySet()) {
            TrendItem item = new TrendItem();
            item.setDate(entry.getKey());
            item.setDispatchCount(entry.getValue()[0]);
            item.setOrderCount(entry.getValue()[1]);
            result.add(item);
        }
        return result;
    }

    @Override
    public MineStats mine(Long userId) {
        MineStats stats = new MineStats();

        Long finishedDispatch = dispatchTaskMapper.selectCount(new LambdaQueryWrapper<DispatchTask>()
                .eq(DispatchTask::getStatus, DispatchTask.STATUS_FINISHED)
                .eq(userId != null, DispatchTask::getOperatorId, userId));
        stats.setFinishedDispatch(finishedDispatch == null ? 0 : finishedDispatch);

        Long finishedRepair = repairOrderMapper.selectCount(new LambdaQueryWrapper<RepairOrder>()
                .in(RepairOrder::getStatus,
                        Arrays.asList(RepairOrder.STATUS_FIXED, RepairOrder.STATUS_UNFIXABLE))
                .eq(userId != null, RepairOrder::getHandlerId, userId));
        stats.setFinishedRepair(finishedRepair == null ? 0 : finishedRepair);

        Long todayDispatch = dispatchTaskMapper.selectCount(new LambdaQueryWrapper<DispatchTask>()
                .ge(DispatchTask::getCreateTime, todayStart())
                .eq(userId != null, DispatchTask::getOperatorId, userId));
        stats.setTodayDispatch(todayDispatch == null ? 0 : todayDispatch);

        // 在线时长：当日累计在线秒数转分钟
        long onlineSeconds = staffOnlineLogMapper.todaySeconds(userId);
        stats.setOnlineMinutes(onlineSeconds / 60);
        return stats;
    }

    @Override
    public void heartbeat(Long userId, BigDecimal longitude, BigDecimal latitude) {
        if (userId == null) {
            return;
        }
        // 确保今日已有埋点记录，再把距上次活跃的时间累加到在线秒数
        staffOnlineLogMapper.ensureToday(userId);
        staffOnlineLogMapper.touch(userId);
        // 可选：更新运维当前定位，供就近派单
        if (longitude != null && latitude != null) {
            userMapper.updateLocation(userId, longitude, latitude);
        }
    }

    private long countBike(int status) {
        LambdaQueryWrapper<Bike> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Bike::getStatus, status);
        return bikeMapper.selectCount(wrapper);
    }

    private long countOrderToday(Date todayStart) {
        LambdaQueryWrapper<RideOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(RideOrder::getCreateTime, todayStart);
        return rideOrderMapper.selectCount(wrapper);
    }

    private long countDispatch(int status) {
        LambdaQueryWrapper<DispatchTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DispatchTask::getStatus, status);
        return dispatchTaskMapper.selectCount(wrapper);
    }

    private long countDispatchToday(Date todayStart) {
        LambdaQueryWrapper<DispatchTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(DispatchTask::getCreateTime, todayStart);
        return dispatchTaskMapper.selectCount(wrapper);
    }

    /** 已办结：已修复(2) 或 无法修复(3) */
    private long countRepairFinished() {
        LambdaQueryWrapper<RepairOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(RepairOrder::getStatus,
                Arrays.asList(RepairOrder.STATUS_FIXED, RepairOrder.STATUS_UNFIXABLE));
        return repairOrderMapper.selectCount(wrapper);
    }

    private BigDecimal sumOrderAmount() {
        LambdaQueryWrapper<RideOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RideOrder::getStatus, RideOrder.STATUS_FINISHED);
        List<RideOrder> orders = rideOrderMapper.selectList(wrapper);
        return orders.stream()
                .map(RideOrder::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal ratio(Long numerator, Long denominator) {
        if (denominator == null || denominator == 0L || numerator == null) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private Date todayStart() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }
}

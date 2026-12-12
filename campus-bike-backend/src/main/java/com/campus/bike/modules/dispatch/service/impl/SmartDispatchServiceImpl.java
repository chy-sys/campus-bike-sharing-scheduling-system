package com.campus.bike.modules.dispatch.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.common.utils.GeoUtils;
import com.campus.bike.modules.dispatch.dto.DispatchSuggestion;
import com.campus.bike.modules.dispatch.dto.ForecastItem;
import com.campus.bike.modules.dispatch.dto.RouteStep;
import com.campus.bike.modules.dispatch.dto.SmartEvaluation;
import com.campus.bike.modules.dispatch.dto.TidalPlanRequest;
import com.campus.bike.modules.dispatch.entity.DemandForecast;
import com.campus.bike.modules.dispatch.entity.DispatchTask;
import com.campus.bike.modules.dispatch.entity.TidalPlan;
import com.campus.bike.modules.dispatch.mapper.DemandForecastMapper;
import com.campus.bike.modules.dispatch.mapper.DispatchTaskMapper;
import com.campus.bike.modules.dispatch.mapper.TidalPlanMapper;
import com.campus.bike.modules.dispatch.service.DispatchService;
import com.campus.bike.modules.dispatch.service.SmartDispatchService;
import com.campus.bike.modules.order.entity.RideOrder;
import com.campus.bike.modules.order.mapper.RideOrderMapper;
import com.campus.bike.modules.station.entity.Station;
import com.campus.bike.modules.station.mapper.StationMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能调度：需求预测、贪心自动建单、潮汐预案、效果评估与运维路线
 */
@Service
public class SmartDispatchServiceImpl implements SmartDispatchService {

    @Autowired private RideOrderMapper rideOrderMapper;
    @Autowired private StationMapper stationMapper;
    @Autowired private DemandForecastMapper forecastMapper;
    @Autowired private DispatchTaskMapper dispatchTaskMapper;
    @Autowired private TidalPlanMapper tidalPlanMapper;
    @Autowired private DispatchService dispatchService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ForecastItem> forecast() {
        List<RideOrder> orders = rideOrderMapper.selectList(new LambdaQueryWrapper<RideOrder>()
                .isNotNull(RideOrder::getStartTime).isNotNull(RideOrder::getStartStationId));

        Map<String, Long> counts = new HashMap<>();
        Calendar calendar = Calendar.getInstance();
        for (RideOrder order : orders) {
            calendar.setTime(order.getStartTime());
            String key = order.getStartStationId() + "_" + calendar.get(Calendar.HOUR_OF_DAY);
            counts.put(key, counts.getOrDefault(key, 0L) + 1);
        }

        Map<Long, Station> stationMap = stationMapper.selectList(null).stream()
                .collect(Collectors.toMap(Station::getId, s -> s, (a, b) -> a));

        java.sql.Date today = java.sql.Date.valueOf(java.time.LocalDate.now());
        forecastMapper.delete(new LambdaQueryWrapper<DemandForecast>().eq(DemandForecast::getForecastDate, today));

        List<ForecastItem> result = new ArrayList<>();
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            String[] parts = entry.getKey().split("_");
            Long stationId = Long.valueOf(parts[0]);
            int hour = Integer.parseInt(parts[1]);
            Station station = stationMap.get(stationId);
            if (station == null) continue;

            long count = entry.getValue();
            int peak = count >= 3 ? 2 : (count >= 1 ? 1 : 0);
            int current = station.getCurrentCount() == null ? 0 : station.getCurrentCount();
            int capacity = station.getCapacity() == null || station.getCapacity() == 0 ? 1 : station.getCapacity();
            BigDecimal rate = BigDecimal.valueOf(current).divide(BigDecimal.valueOf(capacity), 2, RoundingMode.HALF_UP);

            String advice;
            if (peak == 2 && rate.compareTo(new BigDecimal("0.60")) < 0) {
                advice = "高峰时段需求较高且车辆不足，建议提前预置车辆";
            } else if (rate.compareTo(new BigDecimal("0.80")) >= 0) {
                advice = "当前站点趋于满载，建议向外调度";
            } else {
                advice = "供需基本平衡，维持观察";
            }

            DemandForecast record = new DemandForecast();
            record.setStationId(stationId);
            record.setHourSlot(hour);
            record.setAvgOrders(BigDecimal.valueOf(count));
            record.setPeakLevel(peak);
            record.setForecastDate(today);
            record.setCreateTime(new Date());
            forecastMapper.insert(record);

            ForecastItem item = new ForecastItem();
            item.setStationId(stationId);
            item.setStationName(station.getName());
            item.setHourSlot(hour);
            item.setAvgOrders(BigDecimal.valueOf(count));
            item.setPeakLevel(peak);
            item.setCurrentCount(current);
            item.setCapacity(capacity);
            item.setCurrentRate(rate);
            item.setAdvice(advice);
            result.add(item);
        }
        result.sort(Comparator.comparing(ForecastItem::getStationId).thenComparingInt(ForecastItem::getHourSlot));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int autoCreateTasks() {
        List<DispatchSuggestion> suggestions = dispatchService.suggest();
        int created = 0;
        for (DispatchSuggestion s : suggestions) {
            DispatchTask task = new DispatchTask();
            task.setFromStationId(s.getFromStationId());
            task.setToStationId(s.getToStationId());
            task.setBikeCount(s.getBikeCount());
            task.setSource("GREEDY");
            task.setRemark("贪心策略自动生成");
            try {
                dispatchService.createTask(task);
                created++;
            } catch (BizException ignored) {
                // 并发或站点状态变化时跳过该条建议
            }
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTidalPlan(TidalPlanRequest request) {
        if (stationMapper.selectById(request.getFromStationId()) == null
                || stationMapper.selectById(request.getToStationId()) == null) {
            throw new BizException("站点不存在");
        }
        if (request.getBikeCount() == null || request.getBikeCount() <= 0) {
            throw new BizException("调度数量必须大于0");
        }
        Date now = new Date();
        TidalPlan plan = new TidalPlan();
        plan.setPlanName(request.getPlanName() == null ? "潮汐预置预案" : request.getPlanName());
        plan.setTimeWindow(request.getTimeWindow() == null ? "07:30-09:00" : request.getTimeWindow());
        plan.setFromStationId(request.getFromStationId());
        plan.setToStationId(request.getToStationId());
        plan.setBikeCount(request.getBikeCount());
        plan.setStatus(TidalPlan.STATUS_PENDING);
        plan.setCreateTime(now);
        plan.setUpdateTime(now);
        tidalPlanMapper.insert(plan);
        return plan.getId();
    }

    @Override
    public List<TidalPlan> tidalPlans() {
        return tidalPlanMapper.selectList(new LambdaQueryWrapper<TidalPlan>().orderByDesc(TidalPlan::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long executeTidalPlan(Long id) {
        TidalPlan plan = tidalPlanMapper.selectById(id);
        if (plan == null) throw new BizException("预案不存在");
        if (!Integer.valueOf(TidalPlan.STATUS_PENDING).equals(plan.getStatus())) {
            throw new BizException("预案已执行或已取消");
        }
        DispatchTask task = new DispatchTask();
        task.setFromStationId(plan.getFromStationId());
        task.setToStationId(plan.getToStationId());
        task.setBikeCount(plan.getBikeCount());
        task.setSource("TIDAL");
        task.setRemark("潮汐预案：" + plan.getPlanName());
        Long taskId = dispatchService.createTask(task);

        TidalPlan update = new TidalPlan();
        update.setId(id);
        update.setStatus(TidalPlan.STATUS_EXECUTED);
        update.setUpdateTime(new Date());
        tidalPlanMapper.updateById(update);
        return taskId;
    }

    @Override
    public SmartEvaluation evaluation() {
        List<DispatchTask> tasks = dispatchTaskMapper.selectList(null);
        SmartEvaluation eval = new SmartEvaluation();
        eval.setTotalTasks(tasks.size());
        List<DispatchTask> finished = tasks.stream()
                .filter(t -> Integer.valueOf(DispatchTask.STATUS_FINISHED).equals(t.getStatus()))
                .collect(Collectors.toList());
        eval.setFinishedTasks(finished.size());
        if (finished.isEmpty()) {
            eval.setRemark("暂无已完成的调度任务，无法计算效果");
            return eval;
        }

        double movedSum = 0, beforeSum = 0, afterSum = 0;
        int count = 0;
        for (DispatchTask task : finished) {
            Station from = stationMapper.selectById(task.getFromStationId());
            Station to = stationMapper.selectById(task.getToStationId());
            if (from == null || to == null) continue;
            int moved = task.getBikeCount() == null ? 0 : task.getBikeCount();
            int fc = from.getCapacity() == null || from.getCapacity() == 0 ? 1 : from.getCapacity();
            int tc = to.getCapacity() == null || to.getCapacity() == 0 ? 1 : to.getCapacity();
            int fcur = from.getCurrentCount() == null ? 0 : from.getCurrentCount();
            int tcur = to.getCurrentCount() == null ? 0 : to.getCurrentCount();
            double before = Math.abs((fcur + moved) * 1.0 / fc - 0.5)
                    + Math.abs(Math.max(0, tcur - moved) * 1.0 / tc - 0.5);
            double after = Math.abs(fcur * 1.0 / fc - 0.5) + Math.abs(tcur * 1.0 / tc - 0.5);
            movedSum += moved;
            beforeSum += before;
            afterSum += after;
            count++;
        }
        if (count == 0) {
            eval.setRemark("调度任务关联站点数据不完整");
            return eval;
        }
        double before = beforeSum / count;
        double after = afterSum / count;
        eval.setAvgBikesMoved(Math.round(movedSum / count * 100) / 100.0);
        eval.setImbalanceBefore(Math.round(before * 10000) / 100.0);
        eval.setImbalanceAfter(Math.round(after * 10000) / 100.0);
        eval.setImprovementPercent(before == 0 ? 0 : Math.round((before - after) / before * 10000) / 100.0);
        eval.setRemark("基于已完成任务的供需失衡度对比，失衡度越低表示站点车辆分布越均衡");
        return eval;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int autoExecuteTidalPlans() {
        int executed = 0;
        for (TidalPlan plan : tidalPlans()) {
            if (!Integer.valueOf(TidalPlan.STATUS_PENDING).equals(plan.getStatus())) continue;
            try {
                executeTidalPlan(plan.getId());
                executed++;
            } catch (BizException ignored) {
                // 车辆不足或站点状态变化时跳过，等待下一个调度周期
            }
        }
        return executed;
    }

    @Override
    public List<RouteStep> route() {
        List<DispatchTask> tasks = dispatchTaskMapper.selectList(new LambdaQueryWrapper<DispatchTask>()
                .in(DispatchTask::getStatus, DispatchTask.STATUS_PENDING, DispatchTask.STATUS_RUNNING));
        if (tasks.isEmpty()) return Collections.emptyList();

        Map<Long, Station> stationMap = stationMapper.selectList(null).stream()
                .collect(Collectors.toMap(Station::getId, s -> s, (a, b) -> a));
        Set<Long> targets = new LinkedHashSet<>();
        for (DispatchTask task : tasks) {
            targets.add(task.getFromStationId());
            targets.add(task.getToStationId());
        }

        List<Long> order = new ArrayList<>();
        Long current = targets.iterator().next();
        Set<Long> visited = new HashSet<>();
        while (current != null && visited.size() < targets.size()) {
            visited.add(current);
            order.add(current);
            Station cur = stationMap.get(current);
            Long next = null;
            double min = Double.MAX_VALUE;
            for (Long candidate : targets) {
                if (visited.contains(candidate)) continue;
                Station s = stationMap.get(candidate);
                if (cur == null || s == null) { next = candidate; break; }
                double d = GeoUtils.distanceMeter(cur.getLongitude().doubleValue(), cur.getLatitude().doubleValue(),
                        s.getLongitude().doubleValue(), s.getLatitude().doubleValue());
                if (d < min) { min = d; next = candidate; }
            }
            current = next;
        }

        Set<Long> fromIds = tasks.stream().map(DispatchTask::getFromStationId).collect(Collectors.toSet());
        Set<Long> toIds = tasks.stream().map(DispatchTask::getToStationId).collect(Collectors.toSet());
        List<RouteStep> steps = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            Long id = order.get(i);
            Station s = stationMap.get(id);
            if (s == null) continue;
            RouteStep step = new RouteStep();
            step.setSequence(i + 1);
            step.setStationId(id);
            step.setStationName(s.getName());
            step.setLongitude(s.getLongitude());
            step.setLatitude(s.getLatitude());
            step.setAction(i == 0 ? "出发点" : (toIds.contains(id) ? "送达" : (fromIds.contains(id) ? "取车" : "途经")));
            steps.add(step);
        }
        return steps;
    }
}

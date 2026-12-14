package com.campus.bike.modules.message.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bike.modules.dispatch.entity.DispatchTask;
import com.campus.bike.modules.dispatch.mapper.DispatchTaskMapper;
import com.campus.bike.modules.message.dto.MessageView;
import com.campus.bike.modules.message.service.MessageService;
import com.campus.bike.modules.repair.entity.RepairOrder;
import com.campus.bike.modules.repair.mapper.RepairOrderMapper;
import com.campus.bike.modules.station.entity.Station;
import com.campus.bike.modules.station.mapper.StationMapper;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 消息聚合：从调度任务、报修工单、系统通知三类来源合成消息流
 */
@Service
public class MessageServiceImpl implements MessageService {

    private static final String[] FAULT_NAME = {"", "刹车失灵", "轮胎损坏", "链条故障", "电量不足", "其他"};

    @Autowired
    private DispatchTaskMapper dispatchTaskMapper;
    @Autowired
    private RepairOrderMapper repairOrderMapper;
    @Autowired
    private StationMapper stationMapper;
    @Autowired
    private BikeMapper bikeMapper;

    @Override
    public List<MessageView> list(int limit) {
        int half = Math.max(5, limit);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        List<MessageView> result = new ArrayList<>();

        Map<Long, Station> stationMap = stationMapper.selectList(null).stream()
                .collect(Collectors.toMap(Station::getId, s -> s, (a, b) -> a));

        // 任务类消息
        List<DispatchTask> tasks = dispatchTaskMapper.selectList(new LambdaQueryWrapper<DispatchTask>()
                .orderByDesc(DispatchTask::getId)
                .last("LIMIT " + half));
        for (DispatchTask task : tasks) {
            MessageView view = new MessageView();
            view.setId("task-" + task.getId());
            view.setType("task");
            view.setBizId(task.getId());
            String from = stationName(stationMap, task.getFromStationId());
            String to = stationName(stationMap, task.getToStationId());
            view.setTitle("调度任务 " + dispatchStatusText(task.getStatus()));
            view.setSummary(from + " → " + to + "，共 " + task.getBikeCount() + " 辆");
            view.setTime(fmt.format(task.getCreateTime() == null ? new Date() : task.getCreateTime()));
            result.add(view);
        }

        // 工单类消息
        List<RepairOrder> repairs = repairOrderMapper.selectList(new LambdaQueryWrapper<RepairOrder>()
                .orderByDesc(RepairOrder::getId)
                .last("LIMIT " + half));
        if (!repairs.isEmpty()) {
            List<Long> bikeIds = repairs.stream()
                    .map(RepairOrder::getBikeId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            Map<Long, Bike> bikeMap = bikeIds.isEmpty() ? new HashMap<>()
                    : bikeMapper.selectBatchIds(bikeIds).stream()
                            .collect(Collectors.toMap(Bike::getId, b -> b, (a, b) -> a));
            for (RepairOrder order : repairs) {
                MessageView view = new MessageView();
                view.setId("repair-" + order.getId());
                view.setType("repair");
                view.setBizId(order.getId());
                String bikeNo = order.getBikeId() == null ? "-"
                        : (bikeMap.get(order.getBikeId()) == null ? "#" + order.getBikeId()
                                : bikeMap.get(order.getBikeId()).getBikenumber());
                view.setTitle("报修工单 " + repairStatusText(order.getStatus()));
                view.setSummary("车辆 " + bikeNo + " · " + faultName(order.getFaultType()));
                view.setTime(fmt.format(order.getCreateTime() == null ? new Date() : order.getCreateTime()));
                result.add(view);
            }
        }

        // 系统类消息
        MessageView sys = new MessageView();
        sys.setId("system-1");
        sys.setType("system");
        sys.setTitle("欢迎使用运维端");
        sys.setSummary("新任务与报修工单会在此提醒，请及时处理");
        sys.setTime(fmt.format(new Date()));
        result.add(sys);

        result.sort(Comparator.comparing(MessageView::getTime).reversed());
        return result.size() > limit ? result.subList(0, limit) : result;
    }

    private String stationName(Map<Long, Station> map, Long id) {
        if (id == null) {
            return "未知站点";
        }
        Station station = map.get(id);
        return station == null ? "站点#" + id : station.getName();
    }

    private String dispatchStatusText(Integer status) {
        if (status == null) {
            return "";
        }
        switch (status) {
            case 0:
                return "待接单";
            case 1:
                return "进行中";
            case 2:
                return "已完成";
            case 3:
                return "已取消";
            default:
                return "";
        }
    }

    private String repairStatusText(Integer status) {
        if (status == null) {
            return "";
        }
        switch (status) {
            case 0:
                return "待处理";
            case 1:
                return "处理中";
            case 2:
                return "已修复";
            case 3:
                return "无法修复";
            default:
                return "";
        }
    }

    private String faultName(Integer type) {
        if (type == null || type < 1 || type >= FAULT_NAME.length) {
            return "其他";
        }
        return FAULT_NAME[type];
    }
}

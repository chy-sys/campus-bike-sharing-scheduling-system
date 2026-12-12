package com.campus.bike.system.schedule;

import com.campus.bike.modules.dispatch.service.SmartDispatchService;
import com.campus.bike.modules.order.service.RideOrderService;
import com.campus.bike.modules.repair.service.RepairOrderService;
import com.campus.bike.modules.station.service.StationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 系统定时任务：库存对账、忘还车兜底、工单升级、需求预测与潮汐预案自动执行。
 */
@Component
public class SystemScheduledTasks {

    private static final Logger log = LoggerFactory.getLogger(SystemScheduledTasks.class);

    @Autowired private StationService stationService;
    @Autowired private RideOrderService rideOrderService;
    @Autowired private RepairOrderService repairOrderService;
    @Autowired private SmartDispatchService smartDispatchService;

    /** 每 5 分钟按车辆归属重算站点在站数，并结算超过 4 小时的忘还车订单 */
    @Scheduled(cron = "0 0/5 * * * ?")
    public void reconcileAndCloseOverdueRides() {
        try {
            int changed = stationService.reconcileCounts();
            int closed = rideOrderService.forceCloseOverdueRides();
            if (changed > 0 || closed > 0) {
                log.info("定时任务：站点对账修正 {} 个，超时还车强制结算 {} 单", changed, closed);
            }
        } catch (Exception e) {
            log.error("站点对账 / 超时还车任务执行失败", e);
        }
    }

    /** 每 10 分钟检查超时未办结工单并升级为紧急 */
    @Scheduled(cron = "0 0/10 * * * ?")
    public void escalateOverdueRepairs() {
        try {
            int changed = repairOrderService.escalateOverdue();
            if (changed > 0) log.info("定时任务：{} 条超时工单升级为紧急", changed);
        } catch (Exception e) {
            log.error("工单超时升级任务执行失败", e);
        }
    }

    /** 每天凌晨 2 点根据历史订单写入站点需求预测 */
    @Scheduled(cron = "0 0 2 * * ?")
    public void refreshDemandForecast() {
        try {
            int size = smartDispatchService.forecast().size();
            log.info("定时任务：需求预测写入 {} 条记录", size);
        } catch (Exception e) {
            log.error("需求预测任务执行失败", e);
        }
    }

    /** 每天 7 点和 17 点自动执行待执行潮汐预案 */
    @Scheduled(cron = "0 0 7,17 * * ?")
    public void executeTidalPlans() {
        try {
            int executed = smartDispatchService.autoExecuteTidalPlans();
            log.info("定时任务：自动执行潮汐预案 {} 条", executed);
        } catch (Exception e) {
            log.error("潮汐预案自动执行失败", e);
        }
    }
}

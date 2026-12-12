package com.campus.bike.modules.dispatch.service;

import com.campus.bike.modules.dispatch.dto.ForecastItem;
import com.campus.bike.modules.dispatch.dto.RouteStep;
import com.campus.bike.modules.dispatch.dto.SmartEvaluation;
import com.campus.bike.modules.dispatch.dto.TidalPlanRequest;
import com.campus.bike.modules.dispatch.entity.TidalPlan;

import java.util.List;

public interface SmartDispatchService {
    List<ForecastItem> forecast();

    int autoCreateTasks();

    Long createTidalPlan(TidalPlanRequest request);

    List<TidalPlan> tidalPlans();

    Long executeTidalPlan(Long id);

    SmartEvaluation evaluation();

    List<RouteStep> route();

    /** 定时任务：自动执行到点的潮汐预案 */
    int autoExecuteTidalPlans();
}

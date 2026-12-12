package com.campus.bike.modules.dispatch.controller;

import com.campus.bike.common.R;
import com.campus.bike.modules.dispatch.dto.ForecastItem;
import com.campus.bike.modules.dispatch.dto.RouteStep;
import com.campus.bike.modules.dispatch.dto.SmartEvaluation;
import com.campus.bike.modules.dispatch.dto.TidalPlanRequest;
import com.campus.bike.modules.dispatch.entity.TidalPlan;
import com.campus.bike.modules.dispatch.service.SmartDispatchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dispatch/smart")
@PreAuthorize("hasAnyRole('STAFF','ADMIN')")
public class SmartDispatchController {

    @Autowired
    private SmartDispatchService smartDispatchService;

    @GetMapping("/forecast")
    public R<List<ForecastItem>> forecast() {
        return R.ok(smartDispatchService.forecast());
    }

    @PostMapping("/auto-create")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<Map<String, Object>> autoCreate() {
        int created = smartDispatchService.autoCreateTasks();
        Map<String, Object> data = new java.util.HashMap<>();
        data.put("created", created);
        return R.ok("自动生成 " + created + " 条调度任务", data);
    }

    @PostMapping("/tidal-plans")
    @PreAuthorize("hasRole('ADMIN')")
    public R<Long> createTidalPlan(@Valid @RequestBody TidalPlanRequest request) {
        return R.ok(smartDispatchService.createTidalPlan(request));
    }

    @GetMapping("/tidal-plans")
    public R<List<TidalPlan>> tidalPlans() {
        return R.ok(smartDispatchService.tidalPlans());
    }

    @PutMapping("/tidal-plans/{id}/execute")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<Long> executeTidalPlan(@PathVariable Long id) {
        return R.ok("预案已执行，生成调度任务", smartDispatchService.executeTidalPlan(id));
    }

    @GetMapping("/evaluation")
    public R<SmartEvaluation> evaluation() {
        return R.ok(smartDispatchService.evaluation());
    }

    @GetMapping("/route")
    public R<List<RouteStep>> route() {
        return R.ok(smartDispatchService.route());
    }
}

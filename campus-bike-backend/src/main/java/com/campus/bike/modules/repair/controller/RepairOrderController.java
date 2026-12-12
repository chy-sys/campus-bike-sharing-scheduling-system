package com.campus.bike.modules.repair.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.common.R;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.repair.dto.RateRequest;
import com.campus.bike.modules.repair.dto.RepairHandleRequest;
import com.campus.bike.modules.repair.dto.RepairRequest;
import com.campus.bike.modules.repair.entity.RepairOrder;
import com.campus.bike.modules.repair.service.RepairOrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

@RestController
@RequestMapping("/api/repairs")
public class RepairOrderController {

    @Autowired
    private RepairOrderService repairOrderService;

    @PostMapping
    public R<Long> create(@Valid @RequestBody RepairRequest request, HttpServletRequest httpRequest) {
        Long userId = currentUserId(httpRequest);
        return R.ok("报修提交成功",
                repairOrderService.create(userId, request.getBikeId(), request.getFaultType(),
                        request.getDescription(), request.getImages(),
                        request.getLongitude(), request.getLatitude()));
    }

    @GetMapping
    public R<IPage<RepairOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                      @RequestParam(defaultValue = "10") long pageSize,
                                      @RequestParam(required = false) Integer status,
                                      @RequestParam(required = false) Boolean mine,
                                      HttpServletRequest httpRequest) {
        boolean ownOnly = Boolean.TRUE.equals(mine);
        if (!ownOnly && !isStaffOrAdmin(httpRequest)) {
            throw new BizException("无权查看全平台工单");
        }
        // mine=true 时只返回当前登录用户提交的工单，供 App 端使用
        Long reporterId = ownOnly ? currentUserId(httpRequest) : null;
        return R.ok(repairOrderService.page(pageNum, pageSize, status, reporterId));
    }

    @GetMapping("/{id}")
    public R<RepairOrder> detail(@PathVariable Long id, HttpServletRequest httpRequest) {
        RepairOrder order = repairOrderService.getById(id);
        if (!isStaffOrAdmin(httpRequest)) {
            Long userId = currentUserId(httpRequest);
            if (userId == null || !userId.equals(order.getReporterId())) {
                throw new BizException("无权查看该工单");
            }
        }
        return R.ok(order);
    }

    @PutMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<Void> assign(@PathVariable Long id, HttpServletRequest httpRequest) {
        repairOrderService.assign(id, currentUserId(httpRequest));
        return R.ok("已受理", null);
    }

    @PutMapping("/{id}/finish")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<Void> finish(@PathVariable Long id,
                          @RequestBody RepairHandleRequest request,
                          HttpServletRequest httpRequest) {
        boolean fixed = request.getFixed() == null || request.getFixed();
        repairOrderService.finish(id, currentUserId(httpRequest), request.getHandleResult(), fixed);
        return R.ok("工单已处理", null);
    }

    @PostMapping("/{id}/rate")
    public R<Void> rate(@PathVariable Long id,
                        @Valid @RequestBody RateRequest request,
                        HttpServletRequest httpRequest) {
        repairOrderService.rate(id, currentUserId(httpRequest), request.getScore(), request.getComment());
        return R.ok("评价成功", null);
    }

    @GetMapping("/overdue")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<java.util.List<RepairOrder>> overdue() {
        return R.ok(repairOrderService.overdue());
    }

    private Long currentUserId(HttpServletRequest request) {
        Object userId = request.getAttribute(Constants.ATTR_USER_ID);
        return userId == null ? null : Long.valueOf(String.valueOf(userId));
    }

    private boolean isStaffOrAdmin(HttpServletRequest request) {
        Object role = request.getAttribute(Constants.ATTR_ROLE);
        if (role == null) return false;
        int value = Integer.parseInt(String.valueOf(role));
        return value == Constants.ROLE_STAFF || value == Constants.ROLE_ADMIN;
    }
}

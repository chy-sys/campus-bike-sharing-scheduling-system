package com.campus.bike.modules.stat.controller;

import com.campus.bike.common.R;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.stat.dto.HeartbeatRequest;
import com.campus.bike.modules.stat.dto.MineStats;
import com.campus.bike.modules.stat.dto.StatsOverview;
import com.campus.bike.modules.stat.dto.TrendItem;
import com.campus.bike.modules.stat.service.StatsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 数据统计接口：仅做访问控制与参数转发，统计口径全部由 {@link StatsService} 实现
 */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    @Autowired
    private StatsService statsService;

    @GetMapping("/overview")
    public R<StatsOverview> overview(HttpServletRequest request) {
        requireStaffOrAdmin(request);
        return R.ok(statsService.overview());
    }

    @GetMapping("/trend")
    public R<List<TrendItem>> trend(HttpServletRequest request) {
        requireStaffOrAdmin(request);
        return R.ok(statsService.trend());
    }

    @GetMapping("/mine")
    public R<MineStats> mine(HttpServletRequest request) {
        requireStaffOrAdmin(request);
        Long userId = currentUserId(request);
        return R.ok(statsService.mine(userId));
    }

    /** 运维在线心跳：客户端定时上报，后端累计在线时长并可选更新定位（就近派单） */
    @PostMapping("/heartbeat")
    public R<Void> heartbeat(@RequestBody(required = false) HeartbeatRequest body,
                             HttpServletRequest request) {
        requireStaffOrAdmin(request);
        java.math.BigDecimal longitude = body == null ? null : body.getLongitude();
        java.math.BigDecimal latitude = body == null ? null : body.getLatitude();
        statsService.heartbeat(currentUserId(request), longitude, latitude);
        return R.ok("心跳成功", null);
    }

    private Long currentUserId(HttpServletRequest request) {
        Object userId = request.getAttribute(Constants.ATTR_USER_ID);
        return userId == null ? null : Long.valueOf(String.valueOf(userId));
    }

    /** 运维人员与管理员可查看统计 */
    private void requireStaffOrAdmin(HttpServletRequest request) {
        Object role = request.getAttribute(Constants.ATTR_ROLE);
        int value = role == null ? Constants.ROLE_USER : ((Number) role).intValue();
        if (value != Constants.ROLE_ADMIN && value != Constants.ROLE_STAFF) {
            throw new BizException("无权限查看统计，仅运维人员或管理员可访问");
        }
    }
}

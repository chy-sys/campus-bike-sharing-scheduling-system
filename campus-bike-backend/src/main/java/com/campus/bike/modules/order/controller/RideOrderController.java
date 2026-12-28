package com.campus.bike.modules.order.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.common.R;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.modules.order.dto.CancelRideRequest;
import com.campus.bike.modules.order.dto.EndRideRequest;
import com.campus.bike.modules.order.dto.StartRideRequest;
import com.campus.bike.modules.order.entity.RideOrder;
import com.campus.bike.modules.order.service.RideOrderService;
import org.springframework.beans.factory.annotation.Autowired;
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
@RequestMapping("/api/orders")
public class RideOrderController {

    @Autowired
    private RideOrderService rideOrderService;

    @PostMapping("/start")
    public R<Long> start(@Valid @RequestBody StartRideRequest request, HttpServletRequest httpRequest) {
        Long userId = currentUserId(httpRequest);
        return R.ok("开锁成功", rideOrderService.startRide(userId, request.getBikeId(),
                request.getStartStationId(), request.getUnlockType(), request.getLongitude(), request.getLatitude()));
    }

    @PutMapping("/{id}/end")
    public R<RideOrder> end(@PathVariable Long id,
                            @Valid @RequestBody EndRideRequest request,
                            HttpServletRequest httpRequest) {
        RideOrder order = rideOrderService.endRide(id, currentUserId(httpRequest), request.getEndStationId(),
                request.getLongitude(), request.getLatitude());
        java.math.BigDecimal total = (order.getAmount() == null ? java.math.BigDecimal.ZERO : order.getAmount())
                .add(order.getDispatchAmount() == null ? java.math.BigDecimal.ZERO : order.getDispatchAmount());
        if (Integer.valueOf(RideOrder.STATUS_UNPAID).equals(order.getStatus())) {
            return R.ok("已还车，账单 " + total + " 元待支付", order);
        }
        return R.ok("还车成功，本次费用 " + total + " 元", order);
    }

    /** 支付待支付账单：余额不足时由服务端拦截 */
    @PutMapping("/{id}/pay")
    public R<RideOrder> pay(@PathVariable Long id, HttpServletRequest httpRequest) {
        RideOrder order = rideOrderService.pay(id, currentUserId(httpRequest));
        return R.ok("支付成功", order);
    }

    @GetMapping
    public R<IPage<RideOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                    @RequestParam(defaultValue = "10") long pageSize,
                                    @RequestParam(required = false) Integer status,
                                    HttpServletRequest httpRequest) {
        Long userId = currentUserId(httpRequest);
        Object role = httpRequest.getAttribute(Constants.ATTR_ROLE);
        int roleValue = role == null ? Constants.ROLE_USER : ((Number) role).intValue();
        // 管理员查全平台订单，其余角色只看自己的订单
        if (roleValue == Constants.ROLE_ADMIN) {
            userId = null;
        }
        return R.ok(rideOrderService.page(pageNum, pageSize, userId, status));
    }

    @GetMapping("/{id}")
    public R<RideOrder> detail(@PathVariable Long id) {
        return R.ok(rideOrderService.getById(id));
    }

    @PutMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id,
                          @RequestBody(required = false) CancelRideRequest request,
                          HttpServletRequest httpRequest) {
        java.math.BigDecimal longitude = request == null ? null : request.getLongitude();
        java.math.BigDecimal latitude = request == null ? null : request.getLatitude();
        rideOrderService.cancel(id, currentUserId(httpRequest), longitude, latitude);
        return R.ok("订单已取消", null);
    }

    private Long currentUserId(HttpServletRequest request) {
        Object userId = request.getAttribute(Constants.ATTR_USER_ID);
        if (userId == null) {
            return null;
        }
        return Long.valueOf(String.valueOf(userId));
    }
}

package com.campus.bike.modules.order.service.impl;

import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.config.MockLocationProperties;
import com.campus.bike.config.OrderPolicyProperties;
import com.campus.bike.modules.order.entity.RideOrder;
import com.campus.bike.modules.order.mapper.RideOrderMapper;
import com.campus.bike.modules.order.mapper.UnlockRateLimitMapper;
import com.campus.bike.modules.parking.service.ParkingService;
import com.campus.bike.modules.pricing.service.PricingRuleService;
import com.campus.bike.modules.station.entity.Station;
import com.campus.bike.modules.station.mapper.StationMapper;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.mapper.UserMapper;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import com.campus.bike.modules.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 取消骑行订单规则测试：只验证状态、归属与时间窗口，不依赖数据库。
 */
@ExtendWith(MockitoExtension.class)
class RideOrderServiceImplTest {

    @InjectMocks
    private RideOrderServiceImpl service;

    @Mock
    private RideOrderMapper rideOrderMapper;
    @Mock
    private UnlockRateLimitMapper unlockRateLimitMapper;
    @Mock
    private UserMapper userMapper;
    @Mock
    private BikeMapper bikeMapper;
    @Mock
    private StationMapper stationMapper;
    @Mock
    private ParkingService parkingService;
    @Mock
    private WalletService walletService;
    @Mock
    private PricingRuleService pricingRuleService;
    @Mock
    private MockLocationProperties mockLocation;

    @Spy
    private OrderPolicyProperties orderPolicy = new OrderPolicyProperties();

    @BeforeEach
    void setUp() {
        orderPolicy.setCancelWindowSeconds(60);
    }

    private RideOrder ridingOrder(long startOffsetMs) {
        RideOrder order = new RideOrder();
        order.setId(1L);
        order.setUserId(100L);
        order.setBikeId(7L);
        order.setStartStationId(1L);
        order.setStatus(RideOrder.STATUS_RIDING);
        order.setStartTime(new Date(System.currentTimeMillis() - startOffsetMs));
        return order;
    }

    private Station startStation() {
        Station station = new Station();
        station.setId(1L);
        station.setCurrentCount(5);
        station.setCapacity(50);
        return station;
    }

    @Test
    void cancelWithinWindowSucceeds() {
        RideOrder order = ridingOrder(30_000L);
        when(rideOrderMapper.selectById(1L)).thenReturn(order);
        when(stationMapper.selectById(1L)).thenReturn(startStation());

        service.cancel(1L, 100L, null, null);

        verify(bikeMapper).updateById(any(Bike.class));
        verify(stationMapper).updateById(any(Station.class));
        verify(rideOrderMapper).updateById(any(RideOrder.class));
    }

    @Test
    void cancelAtExactWindowBoundarySucceeds() {
        RideOrder order = ridingOrder(60_000L);
        when(rideOrderMapper.selectById(1L)).thenReturn(order);
        when(stationMapper.selectById(1L)).thenReturn(startStation());

        service.cancel(1L, 100L, null, null);

        verify(rideOrderMapper).updateById(any(RideOrder.class));
    }

    @Test
    void cancelBeyondWindowIsRejected() {
        RideOrder order = ridingOrder(61_000L);
        when(rideOrderMapper.selectById(1L)).thenReturn(order);

        assertThatThrownBy(() -> service.cancel(1L, 100L, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("无法取消");

        verify(stationMapper, never()).updateById(any());
        verify(bikeMapper, never()).updateById(any());
        verify(rideOrderMapper, never()).updateById(any());
    }

    @Test
    void cancelNonRidingOrderIsRejected() {
        RideOrder order = ridingOrder(1_000L);
        order.setStatus(RideOrder.STATUS_FINISHED);
        when(rideOrderMapper.selectById(1L)).thenReturn(order);

        assertThatThrownBy(() -> service.cancel(1L, 100L, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("订单已结束");
    }

    @Test
    void cancelOthersOrderIsRejected() {
        RideOrder order = ridingOrder(1_000L);
        when(rideOrderMapper.selectById(1L)).thenReturn(order);

        assertThatThrownBy(() -> service.cancel(1L, 999L, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("只能取消本人的订单");
    }

    @Test
    void cancelOrderWithoutStartTimeIsRejected() {
        RideOrder order = ridingOrder(0L);
        order.setStartTime(null);
        when(rideOrderMapper.selectById(1L)).thenReturn(order);

        assertThatThrownBy(() -> service.cancel(1L, 100L, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("开始时间缺失");
    }

    @Test
    void cancelMissingOrderIsRejected() {
        when(rideOrderMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.cancel(1L, 100L, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("订单不存在");
    }

    private User activeUser(String campusAuthStatus) {
        User user = new User();
        user.setId(100L);
        user.setStatus(Constants.YES);
        user.setCampusAuthStatus(campusAuthStatus);
        return user;
    }

    @Test
    void startRideUnverifiedUserIsRejected() {
        when(userMapper.selectById(100L)).thenReturn(activeUser(Constants.CAMPUS_AUTH_UNVERIFIED));

        assertThatThrownBy(() -> service.startRide(100L, 7L, 1L, RideOrder.UNLOCK_SCAN, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("校园身份认证");

        verify(bikeMapper, never()).selectById(any());
    }

    @Test
    void startRideDisabledUserIsRejected() {
        User user = activeUser(Constants.CAMPUS_AUTH_VERIFIED);
        user.setStatus(Constants.NO);
        when(userMapper.selectById(100L)).thenReturn(user);

        assertThatThrownBy(() -> service.startRide(100L, 7L, 1L, RideOrder.UNLOCK_SCAN, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("停用");

        verify(bikeMapper, never()).selectById(any());
    }

    @Test
    void startRideVerifiedStaffPassesCampusCheck() {
        // 运维人员（role=1）同样需通过校园认证；认证通过后进入车辆校验，说明角色不影响骑行资格
        User user = activeUser(Constants.CAMPUS_AUTH_VERIFIED);
        user.setRole(Constants.ROLE_STAFF);
        when(userMapper.selectById(100L)).thenReturn(user);
        when(unlockRateLimitMapper.tryUpdate(100L)).thenReturn(1);
        when(bikeMapper.selectById(7L)).thenReturn(null);

        assertThatThrownBy(() -> service.startRide(100L, 7L, 1L, RideOrder.UNLOCK_SCAN, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("车辆不存在");

        verify(bikeMapper).selectById(7L);
    }
}

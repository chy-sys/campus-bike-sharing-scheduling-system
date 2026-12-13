package com.campus.bike.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.order.entity.RideOrder;
import com.campus.bike.modules.order.mapper.RideOrderMapper;
import com.campus.bike.modules.order.service.RideOrderService;
import com.campus.bike.modules.station.entity.Station;
import com.campus.bike.modules.station.mapper.StationMapper;
import com.campus.bike.modules.parking.dto.ParkingCheckResult;
import com.campus.bike.modules.parking.service.ParkingService;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.wallet.service.WalletService;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * 骑行订单业务：开锁 → 骑行中 → 还车计费结算
 */
@Service
public class RideOrderServiceImpl implements RideOrderService {

    @Autowired
    private RideOrderMapper rideOrderMapper;
    @Autowired
    private BikeMapper bikeMapper;
    @Autowired
    private StationMapper stationMapper;
    @Autowired
    private ParkingService parkingService;
    @Autowired
    private WalletService walletService;

    @Value("${bike.billing.base-price:1.50}")
    private BigDecimal basePrice;
    @Value("${bike.billing.base-minutes:15}")
    private int baseMinutes;
    @Value("${bike.billing.unit-price:1.00}")
    private BigDecimal unitPrice;
    @Value("${bike.billing.unit-minutes:15}")
    private int unitMinutes;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long startRide(Long userId, Long bikeId, Long startStationId) {
        Bike bike = bikeMapper.selectById(bikeId);
        if (bike == null) {
            throw new BizException("车辆不存在");
        }

        // 同一用户不能存在未结束的订单
        Long riding = rideOrderMapper.selectCount(new LambdaQueryWrapper<RideOrder>()
                .eq(RideOrder::getUserId, userId)
                .eq(RideOrder::getStatus, RideOrder.STATUS_RIDING));
        if (riding != null && riding > 0) {
            throw new BizException("您有未结束的骑行订单，请先还车");
        }

        // 开锁前校验余额至少覆盖起步价，欠费用户需先充值
        BigDecimal balance = walletService.balance(userId);
        if (balance == null || balance.compareTo(basePrice) < 0) {
            throw new BizException("余额不足，请先充值（起步价 " + basePrice + " 元）");
        }

        Station station = stationMapper.selectById(startStationId);
        if (station == null) {
            throw new BizException("起始站点不存在");
        }

        // 并发控制：条件更新只有一台设备能抢占成功，防止两个人同时扫同一辆车双开
        int locked = bikeMapper.tryLock(bikeId);
        if (locked != 1) {
            throw new BizException("车辆已被他人抢先借用，请重新扫码");
        }

        // 起始站点车辆数减一
        int current = station.getCurrentCount() == null ? 0 : station.getCurrentCount();
        station.setCurrentCount(Math.max(0, current - 1));
        station.setUpdateTime(new Date());
        stationMapper.updateById(station);

        Date now = new Date();
        RideOrder order = new RideOrder();
        order.setOrderNo(UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase());
        order.setUserId(userId);
        order.setBikeId(bikeId);
        order.setStartStationId(startStationId);
        order.setStartLongitude(station.getLongitude());
        order.setStartLatitude(station.getLatitude());
        order.setStartTime(now);
        order.setStatus(RideOrder.STATUS_RIDING);
        order.setAmount(BigDecimal.ZERO);
        order.setCreateTime(now);
        order.setUpdateTime(now);
        rideOrderMapper.insert(order);
        return order.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RideOrder endRide(Long orderId, Long userId, Long endStationId,
                             BigDecimal longitude, BigDecimal latitude) {
        RideOrder order = getById(orderId);
        if (!Integer.valueOf(RideOrder.STATUS_RIDING).equals(order.getStatus())) {
            throw new BizException("订单已结束，无法重复还车");
        }
        if (userId != null && !userId.equals(order.getUserId())) {
            throw new BizException("只能结束本人的订单");
        }

        Station station = stationMapper.selectById(endStationId);
        if (station == null) {
            throw new BizException("还车站点不存在");
        }

        // 电子围栏校验：超出停车点半径禁止还车；落在禁停区则允许还车但扣违停费
        ParkingCheckResult parking = parkingService.check(endStationId, longitude, latitude);
        if (!parking.isAllowed()) {
            throw new BizException(parking.getReason());
        }

        Date now = new Date();
        long minutes = Math.max(1, (now.getTime() - order.getStartTime().getTime()) / 60000);

        // 目的站点车辆数加一（不超过容量）
        int current = station.getCurrentCount() == null ? 0 : station.getCurrentCount();
        int capacity = station.getCapacity() == null ? Integer.MAX_VALUE : station.getCapacity();
        station.setCurrentCount(Math.min(capacity, current + 1));
        station.setUpdateTime(now);
        stationMapper.updateById(station);

        // 车辆归还到目的站点并置为可用（同步经纬度为还车站点坐标，保证地图打点正确）
        Bike bikeUpdate = new Bike();
        bikeUpdate.setId(order.getBikeId());
        bikeUpdate.setStationId(endStationId);
        bikeUpdate.setLongitude(station.getLongitude());
        bikeUpdate.setLatitude(station.getLatitude());
        bikeUpdate.setStatus(Constants.BIKE_STATUS_AVAILABLE);
        bikeUpdate.setUpdateTime(now);
        bikeMapper.updateById(bikeUpdate);

        RideOrder update = new RideOrder();
        update.setId(orderId);
        update.setEndStationId(endStationId);
        // 记录围栏判定实际使用的坐标，开启位置注入时与前端上报的定位保持一致
        update.setEndLongitude(parking.getLongitude() == null ? station.getLongitude() : parking.getLongitude());
        update.setEndLatitude(parking.getLatitude() == null ? station.getLatitude() : parking.getLatitude());
        update.setEndTime(now);
        update.setDuration((int) minutes);
        update.setAmount(calcFee(minutes));
        update.setStatus(RideOrder.STATUS_FINISHED);
        update.setUpdateTime(now);
        rideOrderMapper.updateById(update);

        // 虚拟钱包支付：以订单号作为幂等键，重复调用不会重复扣款
        walletService.pay(order.getUserId(), update.getAmount(), orderId, "骑行费用");
        // 禁停区违停调度费
        if (parking.getFineAmount() != null && parking.getFineAmount().compareTo(BigDecimal.ZERO) > 0) {
            walletService.fine(order.getUserId(), parking.getFineAmount(), orderId, parking.getReason());
        }

        return rideOrderMapper.selectById(orderId);
    }

    @Override
    public IPage<RideOrder> page(long pageNum, long pageSize, Long userId, Integer status) {
        LambdaQueryWrapper<RideOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(userId != null, RideOrder::getUserId, userId)
                .eq(status != null, RideOrder::getStatus, status)
                .orderByDesc(RideOrder::getId);
        return rideOrderMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public RideOrder getById(Long id) {
        RideOrder order = rideOrderMapper.selectById(id);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        return order;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId, Long userId) {
        RideOrder order = getById(orderId);
        if (!Integer.valueOf(RideOrder.STATUS_RIDING).equals(order.getStatus())) {
            throw new BizException("订单已结束，无法取消");
        }
        if (userId != null && !userId.equals(order.getUserId())) {
            throw new BizException("只能取消本人的订单");
        }

        // 车辆归还起始站点
        Station station = stationMapper.selectById(order.getStartStationId());
        if (station != null) {
            int current = station.getCurrentCount() == null ? 0 : station.getCurrentCount();
            int capacity = station.getCapacity() == null ? Integer.MAX_VALUE : station.getCapacity();
            station.setCurrentCount(Math.min(capacity, current + 1));
            station.setUpdateTime(new Date());
            stationMapper.updateById(station);
        }

        Bike bikeUpdate = new Bike();
        bikeUpdate.setId(order.getBikeId());
        bikeUpdate.setStatus(Constants.BIKE_STATUS_AVAILABLE);
        bikeUpdate.setUpdateTime(new Date());
        bikeMapper.updateById(bikeUpdate);

        RideOrder update = new RideOrder();
        update.setId(orderId);
        update.setStatus(RideOrder.STATUS_CANCELLED);
        update.setEndTime(new Date());
        update.setUpdateTime(new Date());
        rideOrderMapper.updateById(update);
    }

    @Override
    public int forceCloseOverdueRides() {
        Date threshold = new Date(System.currentTimeMillis() - 4L * 60 * 60 * 1000);
        List<RideOrder> overdue = rideOrderMapper.selectList(new LambdaQueryWrapper<RideOrder>()
                .eq(RideOrder::getStatus, RideOrder.STATUS_RIDING)
                .lt(RideOrder::getStartTime, threshold));
        int closed = 0;
        for (RideOrder order : overdue) {
            try {
                // 忘还车兜底：按起点站自动结算，经纬度为空时电子围栏按合规处理
                endRide(order.getId(), null, order.getStartStationId(), null, null);
                closed++;
            } catch (BizException ignored) {
                // 单条数据异常不影响其他订单
            }
        }
        return closed;
    }

    @Override
    public BigDecimal calcFee(long minutes) {
        if (minutes <= baseMinutes) {
            return basePrice.setScale(2, RoundingMode.HALF_UP);
        }
        long extra = minutes - baseMinutes;
        long units = (extra + unitMinutes - 1) / unitMinutes;
        return basePrice.add(unitPrice.multiply(new BigDecimal(units)))
                .setScale(2, RoundingMode.HALF_UP);
    }
}

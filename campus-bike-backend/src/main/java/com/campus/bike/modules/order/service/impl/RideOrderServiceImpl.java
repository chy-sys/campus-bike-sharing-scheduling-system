package com.campus.bike.modules.order.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.common.utils.GeoUtils;
import com.campus.bike.config.MockLocationProperties;
import com.campus.bike.config.OrderPolicyProperties;
import com.campus.bike.modules.order.dto.FeeDetail;
import com.campus.bike.modules.order.entity.RideOrder;
import com.campus.bike.modules.order.mapper.RideOrderMapper;
import com.campus.bike.modules.order.mapper.UnlockRateLimitMapper;
import com.campus.bike.modules.order.service.RideOrderService;
import com.campus.bike.modules.parking.dto.ParkingCheckResult;
import com.campus.bike.modules.parking.service.ParkingService;
import com.campus.bike.modules.pricing.entity.PricingRule;
import com.campus.bike.modules.pricing.service.PricingRuleService;
import com.campus.bike.modules.station.entity.Station;
import com.campus.bike.modules.station.mapper.StationMapper;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.mapper.UserMapper;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import com.campus.bike.modules.wallet.service.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * 骑行订单业务：开锁 → 骑行中 → 还车计费结算
 * <p>
 * 计费规则统一读取 bike_pricing_rule 表，与小程序展示的 /api/pricing/rules 同源；
 * 余额不足时订单进入待支付状态，而不是直接标记为已完成。
 */
@Service
public class RideOrderServiceImpl implements RideOrderService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    /** 手选开锁的距离校验阈值（米）：超过即拒绝，防止从宿舍远程占车 */
    private static final double UNLOCK_DISTANCE_LIMIT_METER = 100;

    @Autowired
    private MockLocationProperties mockLocation;
    @Autowired
    private OrderPolicyProperties orderPolicy;
    @Autowired
    private RideOrderMapper rideOrderMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private BikeMapper bikeMapper;
    @Autowired
    private StationMapper stationMapper;
    @Autowired
    private ParkingService parkingService;
    @Autowired
    private WalletService walletService;
    @Autowired
    private PricingRuleService pricingRuleService;

    @Autowired
    private UnlockRateLimitMapper unlockRateLimitMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long startRide(Long userId, Long bikeId, Long startStationId,
                          Integer unlockType, BigDecimal longitude, BigDecimal latitude) {
        int type = unlockType == null ? RideOrder.UNLOCK_SCAN : unlockType;

        // 校园身份校验：普通用户、运维人员、管理员骑行前都必须完成一次校园身份认证
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (user.getStatus() == null || Integer.valueOf(Constants.NO).equals(user.getStatus())) {
            throw new BizException("账号已停用，请联系管理员");
        }
        if (!Constants.CAMPUS_AUTH_VERIFIED.equals(user.getCampusAuthStatus())) {
            throw new BizException("请先完成校园身份认证后再开锁");
        }

        // 频控：同一用户 60 秒内最多发起 1 次开锁（数据库持久化，重启后仍有效）
        if (userId != null && !tryAcquireUnlockRate(userId)) {
            throw new BizException("操作过于频繁，请稍后再试");
        }

        Bike bike = bikeMapper.selectById(bikeId);
        if (bike == null) {
            throw new BizException("车辆不存在");
        }

        // 状态校验：车辆必须为可用状态；并发抢占由下方 tryLock 兜底
        if (!Integer.valueOf(Constants.BIKE_STATUS_AVAILABLE).equals(bike.getStatus())) {
            throw new BizException("该车辆当前不可用，请换一辆");
        }

        // 预占校验：已被调度任务预占的车辆不可开锁
        if (bike.getReservedTaskId() != null) {
            throw new BizException("该车辆已被调度任务预占，暂不可用");
        }

        // 手选开锁：距离校验，用户定位与车辆坐标超过阈值直接拒绝，防止远程占车
        if (RideOrder.UNLOCK_MANUAL == type) {
            BigDecimal usedLng = longitude;
            BigDecimal usedLat = latitude;
            // 测试环境位置注入：与围栏判定保持一致，忽略客户端定位
            if (mockLocation.active()) {
                usedLng = mockLocation.getLongitude();
                usedLat = mockLocation.getLatitude();
            }
            if (usedLng == null || usedLat == null) {
                throw new BizException("请靠近车辆后再开锁（定位不可用，请扫码开锁）");
            }
            if (bike.getLongitude() == null || bike.getLatitude() == null
                    || (bike.getLongitude().compareTo(BigDecimal.ZERO) == 0
                        && bike.getLatitude().compareTo(BigDecimal.ZERO) == 0)) {
                throw new BizException("该车辆位置未知，请扫码开锁");
            }
            double distance = GeoUtils.distanceMeter(usedLng.doubleValue(), usedLat.doubleValue(),
                    bike.getLongitude().doubleValue(), bike.getLatitude().doubleValue());
            if (distance > UNLOCK_DISTANCE_LIMIT_METER) {
                throw new BizException("请靠近车辆后再开锁（当前距离 " + Math.round(distance) + " 米）");
            }
        }

        // 同一用户不能存在未结束的订单
        Long riding = rideOrderMapper.selectCount(new LambdaQueryWrapper<RideOrder>()
                .eq(RideOrder::getUserId, userId)
                .eq(RideOrder::getStatus, RideOrder.STATUS_RIDING));
        if (riding != null && riding > 0) {
            throw new BizException("您有未结束的骑行订单，请先还车");
        }

        // 欠费拦截：存在待支付账单时先结清，避免越欠越多
        List<RideOrder> unpaid = rideOrderMapper.selectList(new LambdaQueryWrapper<RideOrder>()
                .eq(RideOrder::getUserId, userId)
                .eq(RideOrder::getStatus, RideOrder.STATUS_UNPAID));
        if (!unpaid.isEmpty()) {
            BigDecimal due = ZERO;
            for (RideOrder order : unpaid) {
                due = due.add(nz(order.getAmount())).add(nz(order.getDispatchAmount()));
            }
            throw new BizException("您有未支付的骑行账单（" + due.setScale(2, RoundingMode.HALF_UP)
                    + " 元），请先结清后再用车");
        }

        // 开锁前校验余额至少覆盖起步价，不足则引导充值
        PricingRule rule = pricingRuleService.current();
        BigDecimal balance = walletService.balance(userId);
        if (balance == null || balance.compareTo(nz(rule.getBasePrice())) < 0) {
            throw new BizException("余额不足，请先充值（起步价 " + money(rule.getBasePrice()) + " 元）");
        }

        Station station = stationMapper.selectById(startStationId);
        if (station == null) {
            throw new BizException("起始站点不存在");
        }

        // 归属校验：车辆必须属于所选起始站点，防止站点车辆数与车辆实际归属不一致
        if (bike.getStationId() != null && !bike.getStationId().equals(startStationId)) {
            throw new BizException("该车辆不属于所选站点，请重新选择");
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
        order.setUnlockType(type);
        order.setStartStationId(startStationId);
        order.setStartLongitude(station.getLongitude());
        order.setStartLatitude(station.getLatitude());
        order.setStartTime(now);
        order.setStatus(RideOrder.STATUS_RIDING);
        order.setAmount(ZERO);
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

        // 电子围栏校验：超出停车点半径禁止还车；落在禁停区则允许还车但扣调度费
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

        // 按当前生效规则计算明细，并把规则快照写入订单，改价后历史账单仍可回溯
        PricingRule rule = pricingRuleService.current();
        FeeDetail detail = calcFeeDetail(minutes, rule);
        BigDecimal dispatch = parking.getFineAmount() != null && parking.getFineAmount().compareTo(ZERO) > 0
                ? nz(rule.getDispatchFee()) : ZERO;
        detail.setDispatchAmount(scale(dispatch));
        detail.setTotalAmount(scale(detail.getRideAmount().add(dispatch)));
        detail.setRuleText(pricingRuleService.ruleText(rule));

        BigDecimal balance = walletService.balance(order.getUserId());
        boolean paid = balance.compareTo(detail.getTotalAmount()) >= 0;

        RideOrder update = new RideOrder();
        update.setId(orderId);
        update.setEndStationId(endStationId);
        // 记录围栏判定实际使用的坐标，开启位置注入时与前端上报的定位保持一致
        update.setEndLongitude(parking.getLongitude() == null ? station.getLongitude() : parking.getLongitude());
        update.setEndLatitude(parking.getLatitude() == null ? station.getLatitude() : parking.getLatitude());
        update.setEndTime(now);
        update.setDuration((int) minutes);
        update.setAmount(detail.getRideAmount());
        update.setBaseAmount(detail.getBaseAmount());
        update.setExtraAmount(detail.getExtraAmount());
        update.setCapDiscount(detail.getCapDiscount());
        update.setDispatchAmount(detail.getDispatchAmount());
        update.setBillingRule(JSONUtil.toJsonStr(detail));
        update.setUpdateTime(now);

        if (paid) {
            // 虚拟钱包支付：以订单号作为幂等键，重复调用不会重复扣款
            update.setStatus(RideOrder.STATUS_FINISHED);
            update.setPayTime(now);
            rideOrderMapper.updateById(update);
            if (detail.getRideAmount().compareTo(ZERO) > 0) {
                walletService.pay(order.getUserId(), detail.getRideAmount(), orderId, "骑行费用");
            }
            if (dispatch.compareTo(ZERO) > 0) {
                walletService.fine(order.getUserId(), dispatch, orderId, parking.getReason());
            }
        } else {
            // 余额不足：先还车、账单挂起，不能标记为已完成
            update.setStatus(RideOrder.STATUS_UNPAID);
            rideOrderMapper.updateById(update);
        }

        return rideOrderMapper.selectById(orderId);
    }

    @Override
    public IPage<RideOrder> page(long pageNum, long pageSize, Long userId, Integer status) {
        LambdaQueryWrapper<RideOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(userId != null, RideOrder::getUserId, userId)
                .eq(status != null, RideOrder::getStatus, status)
                .orderByDesc(RideOrder::getId);
        IPage<RideOrder> page = rideOrderMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);

        // 骑行中订单返回服务端实时费用，避免前端按本机时间自行算钱
        PricingRule rule = null;
        long now = System.currentTimeMillis();
        for (RideOrder order : page.getRecords()) {
            if (Integer.valueOf(RideOrder.STATUS_RIDING).equals(order.getStatus()) && order.getStartTime() != null) {
                if (rule == null) {
                    rule = pricingRuleService.current();
                }
                long minutes = Math.max(1, (now - order.getStartTime().getTime()) / 60000);
                order.setAmount(calcFeeDetail(minutes, rule).getRideAmount());
            }
        }
        return page;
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
    public RideOrder pay(Long orderId, Long userId) {
        RideOrder order = getById(orderId);
        if (userId != null && !userId.equals(order.getUserId())) {
            throw new BizException("只能支付本人的订单");
        }
        if (Integer.valueOf(RideOrder.STATUS_FINISHED).equals(order.getStatus())) {
            throw new BizException("订单已支付，请勿重复操作");
        }
        if (!Integer.valueOf(RideOrder.STATUS_UNPAID).equals(order.getStatus())) {
            throw new BizException("当前订单无需支付");
        }

        BigDecimal rideAmount = nz(order.getAmount());
        BigDecimal dispatch = nz(order.getDispatchAmount());
        BigDecimal payable = rideAmount.add(dispatch);
        BigDecimal balance = walletService.balance(order.getUserId());
        if (balance.compareTo(payable) < 0) {
            throw new BizException("余额不足，请先充值（应付 " + payable.setScale(2, RoundingMode.HALF_UP) + " 元）");
        }

        Date now = new Date();
        RideOrder update = new RideOrder();
        update.setId(orderId);
        update.setStatus(RideOrder.STATUS_FINISHED);
        update.setPayTime(now);
        update.setUpdateTime(now);
        rideOrderMapper.updateById(update);

        if (rideAmount.compareTo(ZERO) > 0) {
            walletService.pay(order.getUserId(), rideAmount, orderId, "骑行费用（补缴）");
        }
        if (dispatch.compareTo(ZERO) > 0) {
            walletService.fine(order.getUserId(), dispatch, orderId, "禁停区还车调度费（补缴）");
        }
        return rideOrderMapper.selectById(orderId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId, Long userId, BigDecimal longitude, BigDecimal latitude) {
        RideOrder order = getById(orderId);
        if (!Integer.valueOf(RideOrder.STATUS_RIDING).equals(order.getStatus())) {
            throw new BizException("订单已结束，无法取消");
        }
        if (userId != null && !userId.equals(order.getUserId())) {
            throw new BizException("只能取消本人的订单");
        }

        // 仅允许刚开锁的订单免费取消：以服务端记录的 startTime 作为时间窗口依据
        if (order.getStartTime() == null) {
            throw new BizException("订单开始时间缺失，无法取消，请通过还车完成结算");
        }
        long windowSeconds = orderPolicy == null ? 60L : Math.max(1L, orderPolicy.getCancelWindowSeconds());
        long elapsedSeconds = (System.currentTimeMillis() - order.getStartTime().getTime()) / 1000L;
        if (elapsedSeconds > windowSeconds) {
            throw new BizException("已开锁超过 " + windowSeconds + " 秒，无法取消；请通过「还车」完成结算，"
                    + "车辆故障请提交报修或联系运维处理");
        }

        // 位移校验：客户端上报取消时的定位，与起点距离超过阈值则拒绝，
        // 防止骑走后免费取消并把车辆虚归原站（客户端未上报定位时退化为仅校验时间窗口）。
        if (longitude != null && latitude != null
                && order.getStartLongitude() != null && order.getStartLatitude() != null) {
            double cancelDistance = orderPolicy == null ? 50D : Math.max(1D, orderPolicy.getCancelDistanceLimitMeter());
            double moved = GeoUtils.distanceMeter(longitude.doubleValue(), latitude.doubleValue(),
                    order.getStartLongitude().doubleValue(), order.getStartLatitude().doubleValue());
            if (moved > cancelDistance) {
                throw new BizException("车辆已离开起点约 " + Math.round(moved) + " 米，无法取消；请通过「还车」完成结算");
            }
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
        return calcFeeDetail(minutes).getRideAmount();
    }

    @Override
    public FeeDetail calcFeeDetail(long minutes) {
        return calcFeeDetail(minutes, pricingRuleService.current());
    }

    /**
     * 计费算法与规则文案同源：起步价 → 超出单元 → 封顶
     */
    private FeeDetail calcFeeDetail(long minutes, PricingRule rule) {
        int baseMinutes = rule.getBaseMinutes() == null ? 30 : rule.getBaseMinutes();
        int unitMinutes = rule.getUnitMinutes() == null || rule.getUnitMinutes() <= 0 ? 15 : rule.getUnitMinutes();
        BigDecimal basePrice = nz(rule.getBasePrice());
        BigDecimal unitPrice = nz(rule.getUnitPrice());

        int extraUnits = 0;
        BigDecimal extraAmount = ZERO;
        if (minutes > baseMinutes) {
            extraUnits = (int) Math.ceil((minutes - baseMinutes) / (double) unitMinutes);
            extraAmount = unitPrice.multiply(BigDecimal.valueOf(extraUnits));
        }

        BigDecimal rideAmount = basePrice.add(extraAmount);
        BigDecimal capPrice = rule.getCapPrice();
        BigDecimal capDiscount = ZERO;
        boolean capped = capPrice != null && capPrice.compareTo(ZERO) > 0 && rideAmount.compareTo(capPrice) > 0;
        if (capped) {
            capDiscount = rideAmount.subtract(capPrice);
            rideAmount = capPrice;
        }

        FeeDetail detail = new FeeDetail();
        detail.setMinutes((int) minutes);
        detail.setBaseMinutes(baseMinutes);
        detail.setBasePrice(scale(basePrice));
        detail.setBaseAmount(scale(basePrice));
        detail.setExtraUnits(extraUnits);
        detail.setUnitPrice(scale(unitPrice));
        detail.setExtraAmount(scale(extraAmount));
        detail.setRideAmount(scale(rideAmount));
        detail.setCapPrice(capPrice == null ? null : scale(capPrice));
        detail.setCapDiscount(scale(capDiscount));
        detail.setCapped(capped);
        detail.setDispatchAmount(scale(ZERO));
        detail.setTotalAmount(scale(rideAmount));
        return detail;
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    private BigDecimal scale(BigDecimal value) {
        return nz(value).setScale(2, RoundingMode.HALF_UP);
    }

    private String money(BigDecimal value) {
        return nz(value).stripTrailingZeros().toPlainString();
    }

    /**
     * 开锁频控：先尝试更新（距上次已超 60 秒才成功），失败则尝试插入（首次开锁）。
     * 更新或插入成功即放行，否则说明 60 秒内已开过锁。
     */
    private boolean tryAcquireUnlockRate(Long userId) {
        if (unlockRateLimitMapper.tryUpdate(userId) == 1) {
            return true;
        }
        return unlockRateLimitMapper.tryInsert(userId) == 1;
    }
}

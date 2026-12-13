package com.campus.bike.modules.parking.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.common.utils.GeoUtils;
import com.campus.bike.config.MockLocationProperties;
import com.campus.bike.modules.parking.dto.ParkingCheckResult;
import com.campus.bike.modules.parking.entity.NoParkingZone;
import com.campus.bike.modules.parking.mapper.NoParkingZoneMapper;
import com.campus.bike.modules.parking.service.ParkingService;
import com.campus.bike.modules.station.entity.Station;
import com.campus.bike.modules.station.mapper.StationMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Service
public class ParkingServiceImpl implements ParkingService {

    @Autowired
    private StationMapper stationMapper;
    @Autowired
    private NoParkingZoneMapper zoneMapper;
    @Autowired
    private MockLocationProperties mockLocation;

    @Override
    public ParkingCheckResult check(Long stationId, BigDecimal longitude, BigDecimal latitude) {
        ParkingCheckResult result = new ParkingCheckResult();
        Station station = stationMapper.selectById(stationId);
        if (station == null) throw new BizException("还车站点不存在");

        // 客户端未上报坐标时按站点坐标处理，保证老客户端兼容
        BigDecimal usedLongitude = longitude == null ? station.getLongitude() : longitude;
        BigDecimal usedLatitude = latitude == null ? station.getLatitude() : latitude;
        // 测试环境位置注入：忽略前端定位，统一按配置坐标判定
        if (mockLocation.active()) {
            usedLongitude = mockLocation.getLongitude();
            usedLatitude = mockLocation.getLatitude();
        }
        double lng = usedLongitude.doubleValue();
        double lat = usedLatitude.doubleValue();
        result.setLongitude(usedLongitude);
        result.setLatitude(usedLatitude);
        double distance = GeoUtils.distanceMeter(lng, lat,
                station.getLongitude().doubleValue(), station.getLatitude().doubleValue());
        result.setDistanceMeter(Math.round(distance));

        int radius = station.getFenceRadius() == null ? 100 : station.getFenceRadius();
        if (distance > radius) {
            result.setAllowed(false);
            result.setReason("当前位置距离停车点 " + Math.round(distance) + " 米，超出 " + radius + " 米围栏范围");
            return result;
        }

        for (NoParkingZone zone : listEnabled()) {
            double d = GeoUtils.distanceMeter(lng, lat,
                    zone.getLongitude().doubleValue(), zone.getLatitude().doubleValue());
            if (d <= (zone.getRadius() == null ? 50 : zone.getRadius())) {
                result.setAllowed(true);
                result.setReason("该区域为禁停区，将产生违停调度费");
                result.setFineAmount(zone.getFineAmount() == null ? BigDecimal.ZERO : zone.getFineAmount());
                return result;
            }
        }

        result.setAllowed(true);
        result.setReason("停车合规");
        return result;
    }

    @Override
    public IPage<NoParkingZone> page(long pageNum, long pageSize) {
        return zoneMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<NoParkingZone>().orderByDesc(NoParkingZone::getId));
    }

    @Override
    public List<NoParkingZone> listEnabled() {
        return zoneMapper.selectList(new LambdaQueryWrapper<NoParkingZone>()
                .eq(NoParkingZone::getEnabled, 1));
    }

    @Override
    public Long create(NoParkingZone zone) {
        zone.setId(null);
        zone.setCreateTime(new Date());
        zone.setUpdateTime(new Date());
        zoneMapper.insert(zone);
        return zone.getId();
    }

    @Override
    public void update(NoParkingZone zone) {
        zone.setUpdateTime(new Date());
        zoneMapper.updateById(zone);
    }

    @Override
    public void delete(Long id) {
        zoneMapper.deleteById(id);
    }
}

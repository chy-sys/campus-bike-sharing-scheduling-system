package com.campus.bike.modules.parking.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.modules.parking.dto.ParkingCheckResult;
import com.campus.bike.modules.parking.entity.NoParkingZone;

import java.math.BigDecimal;
import java.util.List;

public interface ParkingService {
    ParkingCheckResult check(Long stationId, BigDecimal longitude, BigDecimal latitude);

    IPage<NoParkingZone> page(long pageNum, long pageSize);

    List<NoParkingZone> listEnabled();

    Long create(NoParkingZone zone);

    void update(NoParkingZone zone);

    void delete(Long id);
}

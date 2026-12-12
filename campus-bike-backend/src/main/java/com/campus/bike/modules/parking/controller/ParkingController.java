package com.campus.bike.modules.parking.controller;

import com.campus.bike.common.R;
import com.campus.bike.modules.parking.dto.ParkingCheckResult;
import com.campus.bike.modules.parking.entity.NoParkingZone;
import com.campus.bike.modules.parking.service.ParkingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/parking")
public class ParkingController {

    @Autowired
    private ParkingService parkingService;

    @PostMapping("/check")
    public R<ParkingCheckResult> check(@RequestParam Long stationId,
                                       @RequestParam(required = false) BigDecimal longitude,
                                       @RequestParam(required = false) BigDecimal latitude) {
        return R.ok(parkingService.check(stationId, longitude, latitude));
    }

    @GetMapping("/zones")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<com.baomidou.mybatisplus.core.metadata.IPage<NoParkingZone>> zones(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "20") long pageSize) {
        return R.ok(parkingService.page(pageNum, pageSize));
    }

    @PostMapping("/zones")
    @PreAuthorize("hasRole('ADMIN')")
    public R<Long> create(@RequestBody NoParkingZone zone) {
        return R.ok(parkingService.create(zone));
    }

    @PutMapping("/zones")
    @PreAuthorize("hasRole('ADMIN')")
    public R<Void> update(@RequestBody NoParkingZone zone) {
        parkingService.update(zone);
        return R.ok();
    }

    @DeleteMapping("/zones/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public R<Void> delete(@PathVariable Long id) {
        parkingService.delete(id);
        return R.ok();
    }
}

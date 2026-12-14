package com.campus.bike.modules.vehicle.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.common.R;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.vehicle.service.BikeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bikes")
public class BikeController {

    @Autowired
    private BikeService bikeService;

    @GetMapping
    public R<IPage<Bike>> page(@RequestParam(defaultValue = "1") long pageNum,
                               @RequestParam(defaultValue = "10") long pageSize,
                               @RequestParam(required = false) Long stationId,
                               @RequestParam(required = false) Integer status,
                               @RequestParam(required = false) String keyword) {
        return R.ok(bikeService.page(pageNum, pageSize, stationId, status, keyword));
    }

    @GetMapping("/{id}")
    public R<Bike> detail(@PathVariable Long id) {
        return R.ok(bikeService.getById(id));
    }

    /**
     * 新增车辆：仅管理员
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public R<Long> create(@RequestBody Bike bike) {
        return R.ok("新增成功", bikeService.create(bike));
    }

    /**
     * 修改车辆：仅管理员
     */
    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public R<Void> update(@RequestBody Bike bike) {
        bikeService.update(bike);
        return R.ok("修改成功", null);
    }

    /**
     * 删除车辆：仅管理员
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public R<Void> remove(@PathVariable Long id) {
        bikeService.remove(id);
        return R.ok("删除成功", null);
    }

    /**
     * 变更车辆状态：管理员与运维人员可用（运维小程序、Android 端现场作业）
     */
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        bikeService.updateStatus(id, status);
        return R.ok("状态更新成功", null);
    }

    /**
     * 换电：将车辆电量置为指定值，运维端现场作业默认 100
     */
    @PutMapping("/{id}/battery")
    public R<Void> updateBattery(@PathVariable Long id, @RequestParam(defaultValue = "100") Integer battery) {
        bikeService.updateBattery(id, battery);
        return R.ok("换电完成", null);
    }
}

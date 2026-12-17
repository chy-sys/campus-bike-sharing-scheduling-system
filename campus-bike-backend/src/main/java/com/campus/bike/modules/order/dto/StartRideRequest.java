package com.campus.bike.modules.order.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class StartRideRequest {

    @NotNull(message = "车辆ID不能为空")
    private Long bikeId;

    @NotNull(message = "起始站点ID不能为空")
    private Long startStationId;

    /** 开锁方式：1扫码 2手选（列表点选），默认扫码 */
    private Integer unlockType = 1;

    /** 用户当前定位经度（手选开锁时用于距离校验） */
    private BigDecimal longitude;

    /** 用户当前定位纬度 */
    private BigDecimal latitude;
}

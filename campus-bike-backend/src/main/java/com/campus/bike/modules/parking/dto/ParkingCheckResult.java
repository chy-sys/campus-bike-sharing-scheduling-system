package com.campus.bike.modules.parking.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ParkingCheckResult {
    private boolean allowed;
    private String reason;
    private double distanceMeter;
    private BigDecimal fineAmount = BigDecimal.ZERO;

    /** 本次围栏判定实际使用的坐标（开启位置注入时为注入坐标），供订单落库保持前后一致 */
    private BigDecimal longitude;
    private BigDecimal latitude;
}

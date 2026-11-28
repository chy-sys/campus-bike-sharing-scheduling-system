package com.campus.bike.modules.parking.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ParkingCheckResult {
    private boolean allowed;
    private String reason;
    private double distanceMeter;
    private BigDecimal fineAmount = BigDecimal.ZERO;
}

package com.campus.bike.modules.dispatch.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ForecastItem {
    private Long stationId;
    private String stationName;
    private Integer hourSlot;
    private BigDecimal avgOrders;
    private Integer peakLevel;
    private Integer currentCount;
    private Integer capacity;
    private BigDecimal currentRate;
    private String advice;
}

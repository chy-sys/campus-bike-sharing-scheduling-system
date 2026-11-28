package com.campus.bike.modules.dispatch.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class RouteStep {
    private int sequence;
    private Long stationId;
    private String stationName;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String action;
}

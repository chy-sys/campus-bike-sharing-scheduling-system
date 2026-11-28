package com.campus.bike.modules.dispatch.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class TidalPlanRequest {
    private String planName;
    private String timeWindow;
    @NotNull(message = "调出站点不能为空")
    private Long fromStationId;
    @NotNull(message = "调入站点不能为空")
    private Long toStationId;
    @NotNull(message = "调度数量不能为空")
    private Integer bikeCount;
}

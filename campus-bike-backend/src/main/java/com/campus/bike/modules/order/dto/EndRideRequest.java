package com.campus.bike.modules.order.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class EndRideRequest {

    @NotNull(message = "还车站点ID不能为空")
    private Long endStationId;
    /** 用户还车经纬度，不传时按站点坐标处理，兼容老客户端 */
    private BigDecimal longitude;
    private BigDecimal latitude;
}

package com.campus.bike.modules.order.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 取消骑行请求：客户端可选上报当前定位，服务端据此校验是否发生明显位移，
 * 未上报时退化为仅按时间窗口校验，兼容老客户端。
 */
@Data
public class CancelRideRequest {

    /** 用户取消时上报的经度（可选） */
    private BigDecimal longitude;

    /** 用户取消时上报的纬度（可选） */
    private BigDecimal latitude;
}

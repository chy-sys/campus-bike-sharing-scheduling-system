package com.campus.bike.modules.stat.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 运维心跳请求：除累计在线时长外，可选上报当前定位，供就近派单与运维分布展示。
 */
@Data
public class HeartbeatRequest {

    /** 运维当前经度（可选） */
    private BigDecimal longitude;

    /** 运维当前纬度（可选） */
    private BigDecimal latitude;
}

package com.campus.bike.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 骑行订单业务规则。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "app.order")
public class OrderPolicyProperties {

    /** 刚开锁允许免费取消的时长（秒），默认 60 秒 */
    private long cancelWindowSeconds = 60;

    /** 允许免费取消的最大位移（米），默认 50 米；超出视为已骑走，需走还车结算 */
    private double cancelDistanceLimitMeter = 50;
}

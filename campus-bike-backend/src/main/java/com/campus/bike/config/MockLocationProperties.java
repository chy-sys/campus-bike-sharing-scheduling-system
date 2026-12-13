package com.campus.bike.config;

import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import java.math.BigDecimal;

/**
 * 测试环境位置注入：开启后忽略前端上报的定位，统一按配置坐标参与电子围栏判定。
 * 仅用于开发调试与答辩演示（实测定位可能与站点数据不在同一城市），生产环境须保持关闭。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "app.mock-location")
public class MockLocationProperties {

    private static final Logger log = LoggerFactory.getLogger(MockLocationProperties.class);

    /** 是否开启位置注入 */
    private boolean enabled = false;

    /** 注入点经度（GCJ-02），默认取西校园图书馆站坐标 */
    private BigDecimal longitude = new BigDecimal("108.2913");

    /** 注入点纬度（GCJ-02） */
    private BigDecimal latitude = new BigDecimal("22.8437");

    /** 开关可用：已开启且坐标完整 */
    public boolean active() {
        return enabled && longitude != null && latitude != null;
    }

    @PostConstruct
    public void logState() {
        if (active()) {
            log.warn("位置注入已开启，围栏判定将忽略客户端定位，统一使用 ({}, {})",
                    longitude, latitude);
        }
    }
}

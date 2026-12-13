package com.campus.bike.system.controller;

import com.campus.bike.common.R;
import com.campus.bike.config.MockLocationProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 前端地图配置：高德 JS API Key 与安全密钥由环境变量注入，避免明文入库。
 */
@RestController
@RequestMapping("/api/config")
public class MapConfigController {

    @Value("${amap.key:}")
    private String key;

    @Value("${amap.security-code:}")
    private String securityCode;

    @Autowired
    private MockLocationProperties mockLocation;

    @GetMapping("/amap")
    public R<Map<String, String>> amap() {
        Map<String, String> config = new HashMap<String, String>(2);
        config.put("key", key);
        config.put("securityCode", securityCode);
        return R.ok(config);
    }

    /**
     * 测试环境位置注入配置：小程序据此覆盖本机定位，使地图、最近站点提示与后端围栏判定一致。
     * 未开启时 enabled=false，坐标为空。
     */
    @GetMapping("/location")
    public R<Map<String, Object>> location() {
        Map<String, Object> config = new HashMap<String, Object>(3);
        boolean active = mockLocation.active();
        config.put("enabled", active);
        config.put("longitude", active ? mockLocation.getLongitude() : null);
        config.put("latitude", active ? mockLocation.getLatitude() : null);
        return R.ok(config);
    }
}

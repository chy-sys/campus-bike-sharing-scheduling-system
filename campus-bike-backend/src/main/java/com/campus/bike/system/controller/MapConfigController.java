package com.campus.bike.system.controller;

import com.campus.bike.common.R;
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

    @GetMapping("/amap")
    public R<Map<String, String>> amap() {
        Map<String, String> config = new HashMap<String, String>(2);
        config.put("key", key);
        config.put("securityCode", securityCode);
        return R.ok(config);
    }
}

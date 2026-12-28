package com.campus.bike.common.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class JwtUtil {

    @Value("${jwt.secret:gxu_bike_secret_key_2026}")
    private String secret;

    @Value("${jwt.expiration:86400000}")  // 默认 24 小时
    private Long expiration;

    @Value("${jwt.refresh-expiration:604800000}")  // 刷新令牌默认 7 天
    private Long refreshExpiration;

    /**
     * 生成 JWT Token
     */
    public String generateToken(Long userId, String phone) {
        return generateToken(userId, phone, 0);
    }

    /**
     * 生成 JWT Token（携带角色，供运维小程序与 Web 后台鉴权）
     */
    public String generateToken(Long userId, String phone, Integer role) {
        return generate(userId, phone, role, expiration, TYPE_ACCESS);
    }

    /**
     * 生成刷新令牌：有效期更长，仅用于 /auth/refresh 换取新的访问令牌，不能访问业务接口
     */
    public String generateRefreshToken(Long userId, String phone, Integer role) {
        return generate(userId, phone, role, refreshExpiration, TYPE_REFRESH);
    }

    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private String generate(Long userId, String phone, Integer role, Long ttl, String type) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("phone", phone);
        claims.put("role", role == null ? 0 : role);
        claims.put("type", type);
        claims.put("jti", UUID.randomUUID().toString());
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(phone)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + ttl))
                .signWith(SignatureAlgorithm.HS256, secret)
                .compact();
    }

    /**
     * 获取令牌类型：access / refresh。旧令牌无该 claim 时按 access 处理，保证兼容。
     */
    public String getTypeFromToken(String token) {
        Object type = getClaimsFromToken(token).get("type");
        return type == null ? TYPE_ACCESS : String.valueOf(type);
    }

    /**
     * 从 Token 中获取 Claims
     */
    public Claims getClaimsFromToken(String token) {
        return Jwts.parser()
                .setSigningKey(secret)
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 获取用户ID
     */
    public Long getUserIdFromToken(String token) {
        return getClaimsFromToken(token).get("userId", Long.class);
    }

    /**
     * 获取手机号
     */
    public String getPhoneFromToken(String token) {
        return getClaimsFromToken(token).get("phone", String.class);
    }

    /**
     * 获取角色：0普通用户 1运维人员 2管理员
     */
    public Integer getRoleFromToken(String token) {
        Object role = getClaimsFromToken(token).get("role");
        if (role instanceof Number) {
            return ((Number) role).intValue();
        }
        if (role == null) {
            return 0;
        }
        return Integer.parseInt(String.valueOf(role));
    }

    /**
     * 获取令牌唯一标识（jti），用于注销黑名单
     */
    public String getJtiFromToken(String token) {
        return getClaimsFromToken(token).get("jti", String.class);
    }

    /**
     * 获取令牌过期时间戳（毫秒），用于注销黑名单记录剩余有效期
     */
    public Long getExpirationFromToken(String token) {
        return getClaimsFromToken(token).getExpiration().getTime();
    }

    /**
     * 验证 Token 是否有效
     */
    public Boolean validateToken(String token) {
        try {
            return !getClaimsFromToken(token).getExpiration().before(new Date());
        } catch (Exception e) {
            return false;
        }
    }
}

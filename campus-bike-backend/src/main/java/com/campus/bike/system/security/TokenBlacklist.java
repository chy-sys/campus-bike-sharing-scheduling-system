package com.campus.bike.system.security;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 注销令牌黑名单：退出登录后，旧 token 在剩余有效期内不再被认可。
 * <p>
 * 采用单实例内存实现，随进程重启清空，与系统单体部署形态一致；
 * 若后续多实例部署，可替换为 Redis 集中存储。
 */
@Component
public class TokenBlacklist {

    /** jti → 过期时间戳（毫秒） */
    private final Map<String, Long> blacklist = new ConcurrentHashMap<>();

    /**
     * 拉黑一个令牌，记录其剩余有效期
     *
     * @param jti            令牌唯一标识
     * @param expireAtMillis 令牌过期时间戳（毫秒）
     */
    public void add(String jti, long expireAtMillis) {
        if (jti == null || jti.isEmpty()) {
            return;
        }
        blacklist.put(jti, expireAtMillis);
        // 惰性清理：条目过多时清掉已过期项，避免无限增长
        if (blacklist.size() > 1000) {
            blacklist.entrySet().removeIf(e -> e.getValue() < System.currentTimeMillis());
        }
    }

    /**
     * 判断令牌是否已被拉黑
     */
    public boolean contains(String jti) {
        if (jti == null) {
            return false;
        }
        Long expire = blacklist.get(jti);
        if (expire == null) {
            return false;
        }
        if (expire < System.currentTimeMillis()) {
            blacklist.remove(jti);
            return false;
        }
        return true;
    }
}

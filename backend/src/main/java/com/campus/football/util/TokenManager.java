package com.campus.football.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 登录拦截器令牌鉴权：内存令牌，单体部署，不引入 Redis / JWT（符合老师技术要求） */
@Component
public class TokenManager {
    public static class TokenInfo {
        public String token;
        public Map<String, Object> user;
        public long expireAt;
    }

    private final ConcurrentHashMap<String, TokenInfo> store = new ConcurrentHashMap<>();

    @Value("${app.token.expire-minutes:120}")
    private long expireMinutes;

    public String issue(Map<String, Object> user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        TokenInfo info = new TokenInfo();
        info.token = token;
        info.user = user;
        info.expireAt = System.currentTimeMillis() + expireMinutes * 60_000L;
        store.put(token, info);
        return token;
    }

    public Map<String, Object> verify(String token) {
        if (token == null || token.isBlank()) return null;
        TokenInfo info = store.get(token);
        if (info == null) return null;
        if (info.expireAt < System.currentTimeMillis()) {
            store.remove(token);
            return null;
        }
        // 令牌签发后固定有效期，不再每次请求滑动续期，避免长期不注销的会话永不过期
        return info.user;
    }

    public void revoke(String token) { if (token != null) store.remove(token); }
}

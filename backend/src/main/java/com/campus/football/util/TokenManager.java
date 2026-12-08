package com.campus.football.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 登录拦截器令牌鉴权：内存令牌，单体部署，不引入 Redis / JWT（符合老师技术要求） */
@Component
public class TokenManager {
    public static class TokenInfo {
        public String token;
        public Map<String, Object> user;
        public long expireAt;
        /** 令牌签发时的身份快照：账号状态 + 角色，用于检测注销 / 改角色后令牌立即失效 */
        public int accountStatus;
        public String roleCode;
    }

    private final ConcurrentHashMap<String, TokenInfo> store = new ConcurrentHashMap<>();
    /** 用户编号 → 该用户签发的令牌集合：注销 / 改角色时按用户一次性撤销 */
    private final ConcurrentHashMap<Long, Set<String>> byUser = new ConcurrentHashMap<>();

    @Value("${app.token.expire-minutes:120}")
    private long expireMinutes;

    /** 从登录用户快照里取账号 id；取不到返回 null（register 等场景不签发令牌） */
    private static Long userIdOf(Map<String, Object> user) {
        if (user == null || user.get("id") == null) return null;
        Object id = user.get("id");
        if (id instanceof Number n) return n.longValue();
        try { return Long.valueOf(String.valueOf(id)); } catch (Exception e) { return null; }
    }

    private static int statusOf(Map<String, Object> user) {
        Object s = user == null ? null : user.get("account_status");
        return (s instanceof Number n) ? n.intValue() : 1;
    }

    public String issue(Map<String, Object> user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        TokenInfo info = new TokenInfo();
        info.token = token;
        info.user = user;
        info.expireAt = System.currentTimeMillis() + expireMinutes * 60_000L;
        info.accountStatus = statusOf(user);
        info.roleCode = user == null ? null : (String) user.get("role_code");
        store.put(token, info);
        Long uid = userIdOf(user);
        if (uid != null)
            byUser.computeIfAbsent(uid, k -> ConcurrentHashMap.newKeySet()).add(token);
        return token;
    }

    public Map<String, Object> verify(String token) {
        if (token == null || token.isBlank()) return null;
        TokenInfo info = store.get(token);
        if (info == null) return null;
        if (info.expireAt < System.currentTimeMillis()) {
            revoke(token);
            return null;
        }
        // 令牌签发后固定有效期，不再每次请求滑动续期，避免长期不注销的会话永不过期
        return info.user;
    }

    public void revoke(String token) {
        if (token == null) return;
        TokenInfo info = store.remove(token);
        if (info == null) return;
        Long uid = userIdOf(info.user);
        if (uid != null) {
            Set<String> set = byUser.get(uid);
            if (set != null) {
                set.remove(token);
                if (set.isEmpty()) byUser.remove(uid);
            }
        }
    }

    /** 按用户撤销全部令牌：账号注销、角色变更、密码重置后调用，旧令牌立即失效需重新登录 */
    public void revokeUser(long userId) {
        Set<String> tokens = byUser.remove(userId);
        if (tokens == null) return;
        for (String t : tokens) store.remove(t);
    }
}

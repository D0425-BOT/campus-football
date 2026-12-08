package com.campus.football.config;

import com.campus.football.mapper.AuthMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.TokenManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Map;

@Component
public class LoginInterceptor implements HandlerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(LoginInterceptor.class);
    private final TokenManager tokenManager;
    private final AuthMapper authMapper;
    public LoginInterceptor(TokenManager tokenManager, AuthMapper authMapper) {
        this.tokenManager = tokenManager; this.authMapper = authMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;
        String path = req.getRequestURI();
        // 免登录接口：健康检查、登录、注册、找回密码（P1 公共入口）
        if (path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/reset-password")
                || path.equals("/api/health")
                || path.startsWith("/error")) return true;

        // 只接受 Authorization 头，取消 URL 传 token（URL 会进浏览器历史与访问日志，易泄露）
        String auth = req.getHeader("Authorization");
        String token = (auth != null && auth.startsWith("Bearer ")) ? auth.substring(7).trim() : null;
        Map<String, Object> user = tokenManager.verify(token);
        if (user == null) return deny(resp, "未登录或登录已过期");

        // 令牌失效兜底：账号被注销/冻结、或角色被改派后，即使没有主动 revoke 也立即拦下。
        // 覆盖「通过通用 CRUD 改账号状态/角色」这类绕过业务接口的路径。
        // 查库异常按放行处理（避免数据库抖动导致全站不可用），业务侧的 revokeUser 仍是主防线。
        Object uidObj = user.get("id");
        if (uidObj != null) {
            try {
                long uid = ((Number) uidObj).longValue();
                Map<String, Object> latest = authMapper.sessionOf(uid);
                if (latest == null) {
                    tokenManager.revoke(token);
                    return deny(resp, "账号不存在，请重新登录");
                }
                Object st = latest.get("account_status");
                int status = (st instanceof Number) ? ((Number) st).intValue() : 1;
                if (status != 1) {
                    tokenManager.revoke(token);
                    return deny(resp, status == 2 ? "账号已注销，令牌已失效" : "账号已被冻结，令牌已失效");
                }
                String latestRole = (String) latest.get("role_code");
                String tokenRole = (String) user.get("role_code");
                if (latestRole != null && !latestRole.equals(tokenRole)) {
                    tokenManager.revoke(token);
                    return deny(resp, "账号角色已变更，请重新登录后使用新权限");
                }
                // 身份仍有效：用库里的最新数据刷新内存身份，避免数据范围用旧快照
                if (latestRole != null) user.put("role_code", latestRole);
                if (latest.get("org_id") != null) user.put("org_id", latest.get("org_id"));
                if (latest.get("scope_id") != null) user.put("scope_id", latest.get("scope_id"));
            } catch (Exception e) {
                log.warn("会话身份核对跳过（数据库暂不可用）: {}", e.getMessage());
            }
        }
        AuthContext.set(user);
        return true;
    }

    private boolean deny(HttpServletResponse resp, String msg) throws IOException {
        resp.setStatus(200);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"code\":401,\"msg\":\"" + msg + "\"}");
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) {
        AuthContext.clear();
    }
}

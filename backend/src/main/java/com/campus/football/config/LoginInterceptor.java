package com.campus.football.config;

import com.campus.football.util.AuthContext;
import com.campus.football.util.TokenManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Map;

@Component
public class LoginInterceptor implements HandlerInterceptor {
    private final TokenManager tokenManager;
    public LoginInterceptor(TokenManager tokenManager) { this.tokenManager = tokenManager; }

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
        if (user == null) {
            resp.setStatus(200);
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write("{\"code\":401,\"msg\":\"未登录或登录已过期\"}");
            return false;
        }
        AuthContext.set(user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) {
        AuthContext.clear();
    }
}

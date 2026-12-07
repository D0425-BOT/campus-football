package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.AuthService;
import com.campus.football.util.AuthContext;
import com.campus.football.util.TokenManager;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService authService;
    private final TokenManager tokenManager;
    public AuthController(AuthService authService, TokenManager tokenManager) {
        this.authService = authService; this.tokenManager = tokenManager;
    }

    public static class LoginDTO {
        private String accountNo;
        private String password;
        public String getAccountNo() { return accountNo; }
        public void setAccountNo(String accountNo) { this.accountNo = accountNo; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    /** 注册入参：刻意不含 role / status 字段，角色一律由服务端固定为学生球员，防止注册接口越权 */
    public static class RegisterDTO {
        private String accountNo;
        private String userName;
        private String phone;
        private String password;
        public String getAccountNo() { return accountNo; }
        public void setAccountNo(String accountNo) { this.accountNo = accountNo; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    public static class ResetPwdDTO {
        private String accountNo;
        private String phone;
        private String newPassword;
        public String getAccountNo() { return accountNo; }
        public void setAccountNo(String accountNo) { this.accountNo = accountNo; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    }

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        return Result.ok(Map.of("status", "UP", "service", "campus-football", "port", 8080));
    }

    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@RequestBody LoginDTO dto) {
        return Result.ok(authService.login(dto.getAccountNo(), dto.getPassword()));
    }

    /** 注册（免登录接口，图 1-1 用户注册与登录流程） */
    @PostMapping("/auth/register")
    public Result<Map<String, Object>> register(@RequestBody RegisterDTO dto) {
        return Result.ok(authService.register(dto.getAccountNo(), dto.getUserName(), dto.getPhone(), dto.getPassword()));
    }

    /** 找回密码（免登录接口）：校验学号/工号 + 绑定手机号 */
    @PostMapping("/auth/reset-password")
    public Result<Void> resetPassword(@RequestBody ResetPwdDTO dto) {
        authService.resetPassword(dto.getAccountNo(), dto.getPhone(), dto.getNewPassword());
        return Result.ok();
    }

    /** 学校端开通角色（需登录 + 学校端身份，后端 Perm 兜底） */
    public static class GrantRoleDTO {
        private String accountNo;
        private String roleCode;
        private Long scopeId;
        public String getAccountNo() { return accountNo; }
        public void setAccountNo(String accountNo) { this.accountNo = accountNo; }
        public String getRoleCode() { return roleCode; }
        public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
        public Long getScopeId() { return scopeId; }
        public void setScopeId(Long scopeId) { this.scopeId = scopeId; }
    }

    @PostMapping("/m01/account/grant-role")
    public Result<Map<String, Object>> grantRole(@RequestBody GrantRoleDTO dto) {
        return Result.ok(authService.grantRole(dto.getAccountNo(), dto.getRoleCode(), dto.getScopeId()));
    }

    /** 账号注销（图 1-7）：只置状态、保留历史数据 */
    @PostMapping("/m01/account/logout")
    public Result<Map<String, Object>> logoutAccount(@RequestBody java.util.Map<String, Object> body) {
        Object acc = body.get("accountNo"), reason = body.get("reason");
        return Result.ok(authService.logoutAccount(acc == null ? null : String.valueOf(acc),
                reason == null ? null : String.valueOf(reason)));
    }

    @GetMapping("/auth/menus")
    public Result<?> menus() { return Result.ok(authService.menusOf(AuthContext.roleCode())); }

    @GetMapping("/auth/profile")
    public Result<Map<String, Object>> profile() { return Result.ok(authService.profile()); }

    @PostMapping("/auth/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String auth) {
        if (auth != null && auth.startsWith("Bearer ")) tokenManager.revoke(auth.substring(7).trim());
        return Result.ok();
    }
}

package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.mapper.AuthMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 关联字段（外键）名称字典专用只读接口。
 *
 * 背景：通用读接口 /api/data/{table} 对 d01_account 等敏感表执行 Perm.requireRead，
 * 仅学校端可读；但教练 / 学院 / 裁判 / 学生端的表格里 coach_id、player_id 等外键
 * 需要把 id 翻译成姓名。旧实现直接请求整张账号表，既被后端拦截，又会在页面上
 * 刷出一串「越权读取被拦截」告警。
 *
 * 这里只返回 id / user_name / default_role 三列，绝不返回 password_hash、phone、
 * org_id 等敏感字段；仍需登录（LoginInterceptor 覆盖 /api/**），但不放开账号表读权限。
 */
@RestController
@RequestMapping("/api/ref")
public class RefController {
    private final AuthMapper authMapper;
    public RefController(AuthMapper authMapper) { this.authMapper = authMapper; }

    /** 登录用户均可调用：只用于下拉选项与表格中 id → 姓名的显示 */
    @GetMapping("/accounts")
    public Result<List<Map<String, Object>>> accounts() {
        return Result.ok(authMapper.accountNames());
    }
}

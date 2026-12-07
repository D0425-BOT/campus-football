package com.campus.football.controller;

import com.campus.football.common.BizException;
import com.campus.football.common.Result;
import com.campus.football.service.CrudService;
import com.campus.football.util.PasswordUtil;
import com.campus.football.util.Perm;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 40 张表通用 CRUD（完整增删改查），按老师权限表挂在 /api/data/** */
@RestController
@RequestMapping("/api/data")
public class DataController {
    private final CrudService crud;
    public DataController(CrudService crud) { this.crud = crud; }

    @GetMapping("/{table}")
    public Result<Map<String, Object>> page(@PathVariable String table,
                                            @RequestParam Map<String, Object> query) {
        Perm.requireRead(table);
        return Result.ok(crud.page(table, query));
    }

    @GetMapping("/{table}/{id}")
    public Result<Map<String, Object>> get(@PathVariable String table, @PathVariable long id) {
        Perm.requireRead(table);
        return Result.ok(crud.get(table, id));
    }

    /** 删除前引用体检：返回引用表、行数、以及「解除关联 / 级联删除」是否可用（只读，不改数据） */
    @GetMapping("/{table}/{id}/references")
    public Result<Map<String, Object>> references(@PathVariable String table, @PathVariable long id) {
        Perm.requireRead(table);
        return Result.ok(crud.inspect(table, id));
    }

    @PostMapping("/{table}")
    public Result<Map<String, Object>> create(@PathVariable String table,
                                              @RequestBody Map<String, Object> body) {
        checkWrite(table);
        encryptPassword(table, body);
        return Result.ok(crud.create(table, body));
    }

    @PutMapping("/{table}/{id}")
    public Result<Map<String, Object>> update(@PathVariable String table, @PathVariable long id,
                                              @RequestBody Map<String, Object> body) {
        checkWrite(table);
        encryptPassword(table, body);
        return Result.ok(crud.update(table, id, body));
    }

    /**
     * mode 缺省时保持原有「被引用即拦下」行为；
     * 只有前端在用户确认后显式传 unlink / cascade 才执行受控删除。
     */
    @DeleteMapping("/{table}/{id}")
    public Result<Void> delete(@PathVariable String table, @PathVariable long id,
                               @RequestParam(required = false) String mode) {
        checkWrite(table);
        crud.delete(table, id, mode);
        return Result.ok();
    }

    private void checkWrite(String table) { Perm.requireWrite(table); }

    /**
     * 账号表密码处理：前端只传明文 password，后端统一 BCrypt 加密后写 password_hash；
     * 前端传入的 password_hash 一律丢弃，避免出现「把明文存成哈希」或直接改哈希的情况。
     * 编辑时 password 留空表示不修改密码。
     */
    private void encryptPassword(String table, Map<String, Object> body) {
        if (!"d01_account".equals(table)) return;
        body.remove("password_hash");
        Object pwd = body.remove("password");
        if (pwd != null && !String.valueOf(pwd).isBlank()) {
            String raw = String.valueOf(pwd);
            if (raw.length() < 8 || raw.length() > 32
                    || !raw.matches(".*[A-Za-z].*") || !raw.matches(".*\\d.*")) {
                throw new BizException("密码需 8-32 位，且同时包含字母和数字");
            }
            body.put("password_hash", PasswordUtil.encode(raw));
        }
    }
}

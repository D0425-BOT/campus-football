package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.mapper.BizMapper;
import com.campus.football.util.AuthContext;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 消息中心（图 1-47 通知与提醒 / 图 1-49 消息通知）。
 * 五端共用，按 receiver_id 隔离：各端只看发给自己的消息，receiver_id 为空视为全校广播。
 */
@RestController
@RequestMapping("/api/messages")
public class MessageController {
    private final BizMapper biz;
    public MessageController(BizMapper biz) { this.biz = biz; }

    private static long me() { Long id = AuthContext.userId(); return id == null ? -1L : id; }

    @GetMapping
    public Result<?> list() { return Result.ok(biz.myMessages(me())); }

    @GetMapping("/unread")
    public Result<?> unread() { return Result.ok(Map.of("count", biz.unreadCount(me()))); }

    @PostMapping("/read")
    public Result<?> read(@RequestBody Map<String, Object> body) {
        long id;
        try { id = Long.parseLong(String.valueOf(body.get("id"))); }
        catch (Exception e) { return Result.ok(Map.of("updated", 0)); }
        return Result.ok(Map.of("updated", biz.markMessageRead(id, me())));
    }

    @PostMapping("/read-all")
    public Result<?> readAll() { return Result.ok(Map.of("updated", biz.markAllMessageRead(me()))); }
}

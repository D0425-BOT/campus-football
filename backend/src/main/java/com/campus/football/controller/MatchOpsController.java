package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.MatchOpsService;
import com.campus.football.util.Perm;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 裁判端执裁管理接口（二层 DFD P16—P18）。
 * 覆盖：赛前核对、比赛事件、异常上报、记录单、执裁档案、任务确认与变更。
 */
@RestController
@RequestMapping("/api/m05")
public class MatchOpsController {
    private final MatchOpsService service;
    public MatchOpsController(MatchOpsService service) { this.service = service; }

    /* ---------- 赛前核对（图 1-30 / CJ-004） ---------- */

    @GetMapping("/precheck/{matchId}")
    public Result<?> precheck(@PathVariable long matchId) {
        Perm.require("ref.precheck");
        return Result.ok(service.precheck(matchId));
    }

    @PostMapping("/precheck/confirm")
    public Result<?> confirmStart(@RequestBody Map<String, Object> body) {
        Perm.require("ref.precheck");
        return Result.ok(service.confirmStart(num(body.get("match_id"))));
    }

    /* ---------- 比赛事件（图 1-31） ---------- */

    @GetMapping("/events")
    public Result<?> events(@RequestParam long matchId) { return Result.ok(service.events(matchId)); }

    @PostMapping("/event")
    public Result<?> addEvent(@RequestBody Map<String, Object> body) {
        Perm.require("ref.event");
        return Result.ok(service.addEvent(num(body.get("match_id")),
                (int) num(body.get("minute")), str(body.get("event_type")),
                num(body.get("player_id")), num(body.get("team_id"))));
    }

    /** 按已录事件推算比分，仅作录入提醒，不硬拦（第 9 条） */
    @GetMapping("/score-suggestion")
    public Result<?> scoreSuggestion(@RequestParam long matchId) {
        return Result.ok(service.scoreSuggestion(matchId));
    }

    /* ---------- 异常事件上报（图 1-32） ---------- */

    @PostMapping("/abnormal")
    public Result<?> abnormal(@RequestBody Map<String, Object> body) {
        Perm.require("ref.abnormal");
        Object ab = body.get("abort");
        boolean abort = ab != null && ("1".equals(String.valueOf(ab)) || "true".equalsIgnoreCase(String.valueOf(ab)));
        return Result.ok(service.abnormal(num(body.get("match_id")), str(body.get("type")),
                str(body.get("desc")), abort));
    }

    /* ---------- 记录单（图 1-33） ---------- */

    @GetMapping("/recordsheet")
    public Result<?> recordSheet(@RequestParam long matchId) { return Result.ok(service.recordSheet(matchId)); }

    @PostMapping("/recordsheet/generate")
    public Result<?> generate(@RequestBody Map<String, Object> body) {
        Perm.require("ref.recordsheet");
        return Result.ok(service.generateSheet(num(body.get("match_id"))));
    }

    @PostMapping("/recordsheet/sign")
    public Result<?> sign(@RequestBody Map<String, Object> body) {
        Perm.require("ref.recordsheet");
        return Result.ok(service.signSheet(num(body.get("record_id")), str(body.get("role"))));
    }

    @PostMapping("/recordsheet/submit")
    public Result<?> submit(@RequestBody Map<String, Object> body) {
        Perm.require("ref.recordsheet");
        return Result.ok(service.submitSheet(num(body.get("record_id"))));
    }

    /* ---------- 执裁档案（图 1-34） ---------- */

    @GetMapping("/referee-stats")
    public Result<?> refereeStats(@RequestParam(required = false) Long refereeId) {
        // 本人与学校端可看；其它角色只能看自己的（传空即本人）
        if (refereeId != null && refereeId > 0
                && !com.campus.football.util.AuthContext.is("SCHOOL")
                && !refereeId.equals(com.campus.football.util.AuthContext.userId()))
            refereeId = null;
        return Result.ok(service.refereeStats(refereeId));
    }

    /* ---------- 任务确认与变更（图 1-29） ---------- */

    @GetMapping("/tasks")
    public Result<?> tasks() { return Result.ok(service.myTasks()); }

    @PostMapping("/task/confirm")
    public Result<?> confirmTask(@RequestBody Map<String, Object> body) {
        Perm.require("ref.task");
        return Result.ok(service.confirmTask(num(body.get("id"))));
    }

    @PostMapping("/task/change")
    public Result<?> changeTask(@RequestBody Map<String, Object> body) {
        Perm.require("ref.task");
        return Result.ok(service.applyChange(num(body.get("id")), str(body.get("reason"))));
    }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}

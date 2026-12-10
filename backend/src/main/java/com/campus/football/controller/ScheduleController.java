package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.ScheduleService;
import com.campus.football.util.Perm;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/m04")
public class ScheduleController {
    private final ScheduleService service;
    public ScheduleController(ScheduleService service) { this.service = service; }

    @GetMapping("/schedules")
    public Result<?> schedules(@RequestParam(defaultValue = "0") long eventId) {
        return Result.ok(service.schedules(eventId));
    }

    // ---------- 参赛队伍维护（抽签前置） ----------
    @GetMapping("/group/teams")
    public Result<?> groupTeams(@RequestParam(defaultValue = "0") long eventId) {
        Perm.require("sch.draw");
        return Result.ok(service.groupCandidates(eventId));
    }

    @PostMapping("/group/add")
    public Result<?> groupAdd(@RequestBody Map<String, Object> body) {
        Perm.require("sch.draw");
        return Result.ok(service.groupAdd(num(body.get("event_id")), str(body.get("group_no")),
                num(body.get("team_id"))));
    }

    @PostMapping("/group/remove")
    public Result<?> groupRemove(@RequestBody Map<String, Object> body) {
        Perm.require("sch.draw");
        return Result.ok(service.groupRemove(num(body.get("event_id")), num(body.get("team_id"))));
    }

    @PostMapping("/validate")
    public Result<?> validate(@RequestBody Map<String, Object> body) {
        Perm.require("sch.validate");
        return Result.ok(service.validate(num(body.get("venue_id")), num(body.get("home_team_id")),
                num(body.get("away_team_id")), num(body.get("referee_id")),
                str(body.get("match_time")), numInt(body.get("slot_minutes")), num(body.get("self_id"))));
    }

    /** 冲突校验：选好场地和对阵后推荐最早可用开赛时间 */
    @PostMapping("/suggest-time")
    public Result<?> suggestTime(@RequestBody Map<String, Object> body) {
        Perm.require("sch.validate");
        return Result.ok(service.suggestTime(num(body.get("event_id")), num(body.get("venue_id")),
                num(body.get("home_team_id")), num(body.get("away_team_id")),
                str(body.getOrDefault("start_date", "2026-04-01"))));
    }

    @PostMapping("/draw")
    public Result<?> draw(@RequestBody Map<String, Object> body) {
        Perm.require("sch.draw");
        return Result.ok(service.draw(num(body.get("event_id")), num(body.get("season_id")),
                str(body.getOrDefault("start_date", "2026-03-07"))));
    }

    @PostMapping("/publish")
    public Result<?> publish(@RequestBody Map<String, Object> body) {
        Perm.require("sch.publish");
        return Result.ok(service.publish(num(body.get("event_id"))));
    }

    @GetMapping("/assigns")
    public Result<?> assigns(@RequestParam(defaultValue = "0") long eventId) {
        return Result.ok(service.assigns(eventId));
    }

    /** 一键指派工作台：赛程 + 主裁指派现状 + 风险提示 */
    @GetMapping("/assign-pending")
    public Result<?> assignPending(@RequestParam(defaultValue = "0") long eventId) {
        return Result.ok(service.assignPending(eventId));
    }

    /** 一键指派：按当前规则自动分配主裁，逐条返回结果明细与批次号 */
    @PostMapping("/assign-auto")
    public Result<?> assignAuto(@RequestBody Map<String, Object> body) {
        Perm.require("sch.assign");
        return Result.ok(service.assignAuto(num(body.get("event_id")), idList(body.get("match_ids"))));
    }

    @PostMapping("/assign")
    public Result<?> assign(@RequestBody Map<String, Object> body) {
        Perm.require("sch.assign");
        return Result.ok(service.assign(num(body.get("match_id")), num(body.get("referee_id")),
                numInt(body.get("role_type")) == 0 ? 1 : numInt(body.get("role_type"))));
    }

    private static List<Long> idList(Object o) {
        if (!(o instanceof List<?> list)) return Collections.emptyList();
        List<Long> out = new ArrayList<>();
        for (Object x : list) {
            if (x == null) continue;
            try { out.add(Long.parseLong(String.valueOf(x))); } catch (Exception ignored) { /* 忽略非法 id */ }
        }
        return out;
    }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static int numInt(Object o) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}

package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.ScoreService;
import com.campus.football.util.Perm;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/m06")
public class ScoreController {
    private final ScoreService service;
    public ScoreController(ScoreService service) { this.service = service; }

    @GetMapping("/matches")
    public Result<?> matches(@RequestParam(defaultValue = "0") long eventId) { return Result.ok(service.matches(eventId)); }
    @GetMapping("/scores")
    public Result<?> scores(@RequestParam(defaultValue = "0") long eventId) { return Result.ok(service.scores(eventId)); }
    @GetMapping("/states")
    public Result<?> states() { return Result.ok(service.states()); }

    @PostMapping("/record")
    public Result<?> record(@RequestBody Map<String, Object> body) {
        Perm.require("score.record");
        return Result.ok(service.record(num(body.get("match_id")),
                numInt(body.get("home")), numInt(body.get("away")), str(body.get("reason"))));
    }

    /** 学院端核对确认：主队学院、客队学院各自确认一次，双方都确认才流转到「已确认」 */
    @PostMapping("/confirm")
    public Result<?> confirm(@RequestBody Map<String, Object> body) {
        Perm.require("score.confirm");
        return Result.ok(service.confirm(num(body.get("score_id"))));
    }

    @PostMapping("/transition")
    public Result<?> transition(@RequestBody Map<String, Object> body) {
        String next = str(body.get("next"));
        // 逐级流转的「待确认 → 已确认」由学院端核对确认（图 1-15 / 1-26 / CJ-006）；
        // 其余（已确认 → 已公示 → 已归档）由学校端执行，两端职责不能混。
        if ("已确认".equals(next)) Perm.require("score.confirm");
        else Perm.require("score.transition");
        return Result.ok(service.transition(num(body.get("score_id")), next));
    }

    /** 成绩回退 / 撤销公示（图 1-20）：只允许退一级，必须填原因并留痕 */
    @PostMapping("/rollback")
    public Result<?> rollback(@RequestBody Map<String, Object> body) {
        Perm.require("score.rollback");
        return Result.ok(service.rollback(num(body.get("score_id")), str(body.get("reason"))));
    }

    @PostMapping("/publicity")
    public Result<?> publicity(@RequestBody Map<String, Object> body) {
        Perm.require("score.publicity");
        return Result.ok(service.publish(num(body.get("score_id"))));
    }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static int numInt(Object o) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}

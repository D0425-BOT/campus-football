package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.DisciplineService;
import com.campus.football.util.Perm;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/m07")
public class DisciplineController {
    private final DisciplineService service;
    public DisciplineController(DisciplineService service) { this.service = service; }

    @GetMapping("/fouls")       public Result<?> fouls() { return Result.ok(service.fouls()); }
    @GetMapping("/suspensions") public Result<?> suspensions() { return Result.ok(service.suspensions()); }
    @GetMapping("/season-summary") public Result<?> summary() { return Result.ok(service.seasonSummary()); }
    @GetMapping("/appeals")     public Result<?> appeals() { return Result.ok(service.appeals()); }
    @GetMapping("/verdicts")    public Result<?> verdicts() { return Result.ok(service.verdicts()); }

    @PostMapping("/card")
    public Result<?> addCard(@RequestBody Map<String, Object> body) {
        Perm.require("disc.card");
        return Result.ok(service.addCard(body));
    }

    @PostMapping("/appeal")
    public Result<?> appeal(@RequestBody Map<String, Object> body) {
        Perm.require("disc.appeal");
        return Result.ok(service.submitAppeal(body));
    }

    @PostMapping("/verdict")
    public Result<?> verdict(@RequestBody Map<String, Object> body) {
        Perm.require("disc.verdict");
        return Result.ok(service.verdict(num(body.get("appeal_id")),
                str(body.get("verdict_type")), str(body.get("verdict")),
                Boolean.parseBoolean(str(body.getOrDefault("changed", "false")))));
    }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}

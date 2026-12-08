package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.DisciplineService;
import com.campus.football.service.MatchOpsService;
import com.campus.football.util.Perm;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/m07")
public class DisciplineController {
    private final DisciplineService service;
    private final MatchOpsService matchOps;
    public DisciplineController(DisciplineService service, MatchOpsService matchOps) {
        this.service = service; this.matchOps = matchOps;
    }

    @GetMapping("/fouls")       public Result<?> fouls() { return Result.ok(service.fouls()); }
    @GetMapping("/suspensions") public Result<?> suspensions() { return Result.ok(service.suspensions()); }
    @GetMapping("/season-summary") public Result<?> summary() { return Result.ok(service.seasonSummary()); }
    @GetMapping("/appeals")     public Result<?> appeals() { return Result.ok(service.appeals()); }
    @GetMapping("/verdicts")    public Result<?> verdicts() { return Result.ok(service.verdicts()); }

    /** 申诉处理进度时间线（图 1-21，不开放公示期延长） */
    @GetMapping("/appeal-timeline") public Result<?> appealTimeline() { return Result.ok(service.appealTimeline()); }

    /** 违纪案件列表（含跨院转交信息） */
    @GetMapping("/reports")     public Result<?> reports() { return Result.ok(service.disciplineReports()); }

    /** 跨院转交：学校端发起转交，接收学院端填写核查意见 */
    @PostMapping("/transfer")
    public Result<?> transfer(@RequestBody Map<String, Object> body) {
        Long toOrg = body.get("to_org_id") == null ? null : num(body.get("to_org_id"));
        return Result.ok(service.transfer(num(body.get("report_id")), toOrg,
                str(body.get("reason")), str(body.get("opinion"))));
    }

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

    /** 学校受理申诉：accept=true 受理、false 不予受理；受理是裁定前的独立动作 */
    @PostMapping("/appeal/accept")
    public Result<?> acceptAppeal(@RequestBody Map<String, Object> body) {
        return Result.ok(service.acceptAppeal(num(body.get("appeal_id")),
                Boolean.parseBoolean(str(body.getOrDefault("accept", "true")))));
    }

    @PostMapping("/verdict")
    public Result<?> verdict(@RequestBody Map<String, Object> body) {
        Perm.require("disc.verdict");
        return Result.ok(service.verdict(num(body.get("appeal_id")),
                str(body.get("verdict_type")), str(body.get("verdict")),
                Boolean.parseBoolean(str(body.getOrDefault("changed", "false")))));
    }

    /** 学校结案：学院核查完成后给出处理决定，案件走到终态 */
    @PostMapping("/case/close")
    public Result<?> closeCase(@RequestBody Map<String, Object> body) {
        return Result.ok(service.closeCase(num(body.get("report_id")), str(body.get("result"))));
    }

    /** 学校端：异常中止挂起比赛列表（第 7 条） */
    @GetMapping("/abnormal-matches")
    public Result<?> abnormalMatches() { return Result.ok(matchOps.abnormalMatches()); }

    /** 学校端：裁定重赛 / 判负 / 维持比分，必须填理由 */
    @PostMapping("/abnormal-verdict")
    public Result<?> abnormalVerdict(@RequestBody Map<String, Object> body) {
        Long loser = body.get("loser_team_id") == null ? null : num(body.get("loser_team_id"));
        return Result.ok(matchOps.abnormalVerdict(num(body.get("match_id")), str(body.get("decision")),
                str(body.get("reason")), loser));
    }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}

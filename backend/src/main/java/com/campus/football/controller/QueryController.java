package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.mapper.BizMapper;
import com.campus.football.service.RuleService;
import com.campus.football.service.ScheduleService;
import com.campus.football.service.ScoreService;
import com.campus.football.util.AuthContext;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 公共查询：赛程、积分榜、射手榜、成绩公示、停赛名单、规则参数、看板指标 */
@RestController
@RequestMapping("/api/query")
public class QueryController {
    private final BizMapper biz;
    private final RuleService rule;
    private final ScheduleService scheduleService;
    private final ScoreService scoreService;
    public QueryController(BizMapper biz, RuleService rule, ScheduleService scheduleService, ScoreService scoreService) {
        this.biz = biz; this.rule = rule; this.scheduleService = scheduleService; this.scoreService = scoreService;
    }

    @GetMapping("/schedule")
    public Result<?> schedule(@RequestParam(defaultValue = "0") long eventId) {
        return Result.ok(scheduleService.schedules(eventId));
    }
    @GetMapping("/standings")
    public Result<?> standings(@RequestParam(defaultValue = "0") long eventId) { return Result.ok(biz.standings(eventId)); }
    @GetMapping("/scorers")
    public Result<?> scorers(@RequestParam(defaultValue = "0") long eventId) { return Result.ok(biz.scorerRank(eventId)); }

    @GetMapping("/current-season")
    public Result<?> currentSeason() { return Result.ok(biz.currentSeason()); }
    @GetMapping("/scores")
    public Result<?> scores(@RequestParam(defaultValue = "0") long eventId) { return Result.ok(scoreService.scores(eventId)); }
    @GetMapping("/suspensions")
    public Result<?> suspensions() { return Result.ok(biz.suspensionDetail(AuthContext.userScope())); }
    @GetMapping("/notices")
    public Result<?> notices() { return Result.ok(biz.notices()); }
    @GetMapping("/todos")
    public Result<?> todos(@RequestParam(defaultValue = "0") int all) {
        // 学校端可传 all=1 查看全局待办（只展示，操作仍按职责隔离）
        boolean school = "SCHOOL".equals(AuthContext.roleCode());
        long receiver = (all == 1 && school) ? 0L : myId();
        return Result.ok(biz.pendingTodos(receiver));
    }
    @GetMapping("/rules")
    public Result<?> rules() { return Result.ok(rule.current()); }
    @GetMapping("/states")
    public Result<?> states() { return Result.ok(scoreService.states()); }

    /** 数据看板：参赛规模、完成率、判罚分布、成绩状态分布 */
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard(@RequestParam(defaultValue = "0") long eventId) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("match_count", biz.matchCount(eventId));
        d.put("team_count", biz.teamCountByEvent(eventId));
        d.put("score_status", biz.scoreStatusStat(eventId));
        d.put("card_stat", biz.cardStat(eventId));
        d.put("standings", biz.standings(eventId));
        d.put("scorers", biz.scorerRank(eventId));
        d.put("notices", biz.notices());
        d.put("todos", biz.pendingTodos(myId()));
        d.put("rules", rule.current());
        d.put("season", biz.currentSeason());
        return Result.ok(d);
    }

    /**
     * 统一报表数据（图 1-53）：把现有聚合查询打包成一份报表，前端只做展示与导出。
     * 复用 dashboard / standings / scorers / suspensions 的同一套 SQL，不新增数据表。
     */
    @GetMapping("/report-data")
    public Result<Map<String, Object>> reportData(@RequestParam(defaultValue = "0") long eventId) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("season", biz.currentSeason());
        d.put("standings", biz.standings(eventId));
        d.put("scorers", biz.scorerRank(eventId));
        d.put("suspensions", biz.suspensionDetail(0L));
        d.put("score_status", biz.scoreStatusStat(eventId));
        d.put("card_stat", biz.cardStat(eventId));
        d.put("match_count", biz.matchCount(eventId));
        d.put("team_count", biz.teamCountByEvent(eventId));
        return Result.ok(d);
    }

    private static long myId() { Long id = AuthContext.userId(); return id == null ? -1L : id; }
}

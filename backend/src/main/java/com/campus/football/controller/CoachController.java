package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.CoachService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 教练端业务接口：请假审批、出勤汇总、出场阵容提交 / 撤回（P19 / P21） */
@RestController
@RequestMapping("/api/m08")
public class CoachController {
    private final CoachService service;
    public CoachController(CoachService service) { this.service = service; }

    /** 请假审批：通过(1) / 退回(2)，审批人自动取登录教练 */
    @PostMapping("/leave/approve")
    public Result<?> approveLeave(@RequestBody Map<String, Object> body) {
        return Result.ok(service.approveLeave(num(body.get("id")), (int) num(body.get("status"))));
    }

    /** 按打卡与已批准请假重新汇总月度出勤 */
    @PostMapping("/attendance/recalc")
    public Result<?> recalc(@RequestBody Map<String, Object> body) {
        return Result.ok(service.recalcAttendance(str(body.get("month"))));
    }

    /** 阵容球员下拉：只返回本队在该场赛事报名名单里的球员 */
    @GetMapping("/lineup-players")
    public Result<?> lineupPlayers(@RequestParam long matchId) { return Result.ok(service.lineupPlayers(matchId)); }

    /** 提交出场阵容：11–20 人、首发不超过 11、必须来自报名名单且无人停赛 */
    @PostMapping("/lineup/submit")
    public Result<?> submitLineup(@RequestBody Map<String, Object> body) {
        return Result.ok(service.submitLineup(num(body.get("match_id"))));
    }

    @PostMapping("/lineup/withdraw")
    public Result<?> withdrawLineup(@RequestBody Map<String, Object> body) {
        return Result.ok(service.withdrawLineup(num(body.get("match_id"))));
    }

    /** 本队待审批请假（教练端数据范围） */
    @GetMapping("/leave/pending")
    public Result<?> pendingLeaves() { return Result.ok(service.pendingLeaves()); }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}

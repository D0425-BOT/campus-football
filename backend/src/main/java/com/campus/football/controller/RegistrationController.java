package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.service.RegistrationService;
import com.campus.football.util.Perm;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/m03")
public class RegistrationController {
    private final RegistrationService service;
    public RegistrationController(RegistrationService service) { this.service = service; }

    @GetMapping("/qualifications")
    public Result<?> qualifications() { return Result.ok(service.qualifications()); }

    /** 报名页本人资格状态汇总：按赛事赛季判定，并带出历史赛季结果 */
    @GetMapping("/qualification-status")
    public Result<?> qualificationStatus(@RequestParam(defaultValue = "0") long eventId) {
        return Result.ok(service.qualificationStatus(eventId));
    }

    @PostMapping("/qualification/apply")
    public Result<?> apply(@RequestBody Map<String, Object> body) {
        Perm.require("qual.apply");
        return Result.ok(service.apply(body));
    }

    @PostMapping("/qualification/college-review")
    public Result<Void> collegeReview(@RequestBody Map<String, Object> body) {
        Perm.require("qual.collegeReview");
        service.collegeReview(num(body.get("id")), numInt(body.get("status")));
        return Result.ok();
    }

    @PostMapping("/qualification/school-review")
    public Result<Void> schoolReview(@RequestBody Map<String, Object> body) {
        Perm.require("qual.schoolReview");
        service.schoolReview(num(body.get("id")), numInt(body.get("status")));
        return Result.ok();
    }

    @GetMapping("/registrations")
    public Result<?> registrations() { return Result.ok(service.registrations()); }

    @GetMapping("/roster")
    public Result<?> roster(@RequestParam(defaultValue = "0") long teamId,
                            @RequestParam(defaultValue = "1") long eventId) {
        return Result.ok(service.roster(teamId, eventId));
    }

    /** 报名页添加球员下拉：按登录端数据范围返回可选学生（不暴露账号表通用读接口） */
    @GetMapping("/eligible-players")
    public Result<?> eligiblePlayers(@RequestParam(defaultValue = "0") long eventId) {
        return Result.ok(service.eligiblePlayers(eventId));
    }

    @PostMapping("/roster/add")
    public Result<?> addPlayer(@RequestBody Map<String, Object> body) {
        Perm.require("roster.add");
        return Result.ok(service.addRosterPlayer(body));
    }

    @PostMapping("/registration/submit")
    public Result<?> submit(@RequestBody Map<String, Object> body) {
        Perm.require("reg.submit");
        return Result.ok(service.submitRegistration(body));
    }

    @PostMapping("/registration/approve")
    public Result<Void> approve(@RequestBody Map<String, Object> body) {
        Perm.require("reg.approve");
        service.approveRegistration(num(body.get("id")), numInt(body.get("status")));
        return Result.ok();
    }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
    private static int numInt(Object o) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return 0; } }
}

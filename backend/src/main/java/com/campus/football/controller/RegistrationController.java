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

    /** 报名页赛事下拉：只返回已发布赛事（学校端配置页仍走通用 data 接口看全部） */
    @GetMapping("/published-events")
    public Result<?> publishedEvents() { return Result.ok(service.publishedEvents()); }

    /** 学校端发布赛事：开放报名并给各学院管理员发「待转发」待办+消息 */
    @PostMapping("/event/publish")
    public Result<?> publishEvent(@RequestBody Map<String, Object> body) {
        return Result.ok(service.publishEvent(num(body.get("event_id"))));
    }

    /** 学校端撤销赛事发布：清掉该赛事对应的学院转发/教练报名待办 */
    @PostMapping("/event/cancel-publish")
    public Result<?> cancelPublish(@RequestBody Map<String, Object> body) {
        return Result.ok(service.cancelPublish(num(body.get("event_id"))));
    }

    /** 学院端「赛事报名转发」列表：已发布赛事 + 本院是否已转发 */
    @GetMapping("/forwardable-events")
    public Result<?> forwardableEvents() { return Result.ok(service.forwardableEvents()); }

    /** 学院端转发赛事报名给本院主教练（严格两级，手动转发，幂等） */
    @PostMapping("/event/forward")
    public Result<?> forwardEvent(@RequestBody Map<String, Object> body) {
        return Result.ok(service.forwardEvent(num(body.get("event_id"))));
    }

    /** 资格审核列表：赛季 / 学院为可选过滤条件，0 表示全部 */
    @GetMapping("/qualifications")
    public Result<?> qualifications(@RequestParam(defaultValue = "0") long seasonId,
                                    @RequestParam(defaultValue = "0") long collegeId) {
        return Result.ok(service.qualifications(seasonId, collegeId));
    }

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

    /** 学校批量复核：勾选后一次处理，未初审 / 已复核的自动跳过 */
    @PostMapping("/qualification/school-review-batch")
    public Result<?> schoolReviewBatch(@RequestBody Map<String, Object> body) {
        Perm.require("qual.schoolReview");
        return Result.ok(service.schoolReviewBatch(ids(body.get("ids")), numInt(body.get("status"))));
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

    /** 批量入参兼容数组和逗号分隔字符串 */
    private static Collection<?> ids(Object o) {
        if (o instanceof Collection) return (Collection<?>) o;
        if (o == null) return Collections.emptyList();
        List<String> list = new ArrayList<>();
        for (String s : String.valueOf(o).split("[,，\\s]+"))
            if (!s.isEmpty()) list.add(s);
        return list;
    }
}

package com.campus.football.controller;

import com.campus.football.common.BizException;
import com.campus.football.common.Result;
import com.campus.football.mapper.StudentMapper;
import com.campus.football.service.CrudService;
import com.campus.football.util.AuthContext;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 学生端个人中心（图 1-42 个人档案、图 1-45 数据画像、图 1-43 打卡统计）。
 * 只能读写本人数据，userId 一律取登录态，不接受前端传入。
 */
@RestController
@RequestMapping("/api/m09")
public class StudentController {
    private final StudentMapper mapper;
    private final CrudService crud;
    public StudentController(StudentMapper mapper, CrudService crud) {
        this.mapper = mapper; this.crud = crud;
    }

    private static long me() {
        Long id = AuthContext.userId();
        if (id == null) throw new com.campus.football.common.BizException(401, "未登录");
        return id;
    }

    /** 我的档案 */
    @GetMapping("/my-card")
    public Result<?> myCard() {
        Map<String, Object> card = mapper.profileCard(me());
        Map<String, Object> roster = mapper.myRoster(me());
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("account", card);
        res.put("roster", roster);
        return Result.ok(res);
    }

    /** 更新我的档案：只允许改身高体重、位置、运动经历、紧急联系人 */
    @PostMapping("/my-card")
    public Result<?> saveCard(@RequestBody Map<String, Object> body) {
        Object height = body.get("height_cm");
        Object weight = body.get("weight_kg");
        String position = str(body.get("play_position"));
        String exp = str(body.get("sport_exp"));
        String contact = str(body.get("emergency_contact"));
        if (position != null && position.length() > 16)
            throw new com.campus.football.common.BizException("场上位置不超过 16 个字");
        if (exp != null && exp.length() > 255)
            throw new com.campus.football.common.BizException("运动经历不超过 255 个字");
        if (contact != null && contact.length() > 64)
            throw new com.campus.football.common.BizException("紧急联系人不超过 64 个字");
        mapper.updateProfileCard(me(), blankToNull(height), blankToNull(weight), position, exp, contact);
        return Result.ok(myCard().getData());
    }

    private static Object blankToNull(Object o) {
        if (o == null || "".equals(o)) return null;
        return o;
    }
    private static String str(Object o) { return o == null ? null : String.valueOf(o); }

    /** 我的数据画像：进球、助攻、牌面、停赛、出勤 */
    @GetMapping("/my-stats")
    public Result<?> myStats() {
        long uid = me();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("roster", mapper.myRoster(uid));
        res.put("goals", mapper.goals(uid));
        res.put("assists", mapper.assists(uid));
        res.put("own_goals", mapper.ownGoals(uid));
        res.put("yellow", mapper.yellowCards(uid));
        res.put("red", mapper.redCards(uid));
        res.put("suspend_rounds", mapper.suspendRounds(uid));

        int total = mapper.checkinTotal(uid), ok = mapper.checkinOk(uid);
        int planned = mapper.plannedCount(uid);
        int approvedLeave = mapper.approvedLeaveCount(uid);
        res.put("checkin_total", total);
        res.put("checkin_ok", ok);
        res.put("plan_count", planned);
        res.put("approved_leave_count", approvedLeave);
        // 四端改进第 18 条：批准的请假算出勤豁免，与教练端汇总公式一致
        res.put("attendance_rate", planned == 0 ? 0.0
                : Math.round((ok + approvedLeave) * 10000.0 / planned) / 100.0);
        res.put("leave_count", mapper.leaveCount(uid));
        res.put("recent", mapper.recentMatches(uid));
        return Result.ok(res);
    }

    /** 学生请假提交（第 3 条）：审批状态由服务端写死为待审批，学生不能自己改成通过 */
    @PostMapping("/leave/apply")
    public Result<?> applyLeave(@RequestBody Map<String, Object> body) {
        long planId = num(body.get("plan_id"));
        if (planId <= 0) throw new BizException("请假提交被拦下：请选择训练计划");
        String reason = str(body.get("reason"));
        if (reason.isBlank() || reason.trim().length() < 3)
            throw new BizException("请假提交被拦下：请填写请假事由（不少于 3 个字）");
        // 训练计划必须已下发、且属于本人所在队伍，否则学生对别的队（或未发布计划）请假会污染教练考勤
        Map<String, Object> plan = crud.get("d28_training_plan", planId);
        Object pub = plan.get("publish_status");
        if (!(pub instanceof Number) || ((Number) pub).intValue() != 1)
            throw new BizException("请假提交被拦下：该训练计划尚未下发，不能请假");
        Object teamObj = plan.get("team_id");
        long teamId = (teamObj instanceof Number) ? ((Number) teamObj).longValue() : 0;
        if (teamId <= 0 || mapper.inMyTeam(me(), teamId) == 0)
            throw new BizException("请假提交被拦下：该训练计划不属于你所在队伍，不能请假");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("plan_id", planId);
        row.put("user_id", me());
        row.put("leave_type", body.get("leave_type") == null ? 1 : num(body.get("leave_type")));
        row.put("reason", reason.trim());
        row.put("approve_status", 0);
        Map<String, Object> saved = crud.create("d30_leave", row);
        saved.put("tip", "请假已提交，等待教练审批");
        return Result.ok(saved);
    }

    private static long num(Object o) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; } }
}

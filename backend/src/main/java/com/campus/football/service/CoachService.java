package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.BizMapper;
import com.campus.football.mapper.MatchOpsMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.Perm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** 教练端业务接口：请假审批、出勤汇总、出场阵容提交 / 撤回（四端改进第 2 / 3 / 5 条） */
@Service
public class CoachService {
    private final CrudService crud;
    private final BizMapper biz;
    private final MatchOpsMapper ops;

    public CoachService(CrudService crud, BizMapper biz, MatchOpsMapper ops) {
        this.crud = crud; this.biz = biz; this.ops = ops;
    }

    private static long num(Object o) {
        return (o instanceof Number) ? ((Number) o).longValue() : 0L;
    }

    private long myTeam() {
        Long t = AuthContext.teamScope();
        if (t == null || t <= 0)
            throw new BizException("当前账号没有绑定教练队伍，请联系学校端开通后再办理");
        return t;
    }

    /* ============ 请假审批（第 3 条） ============ */

    /** 本队待审批请假：按训练计划反查队伍归属，教练看不到别队的请假单 */
    public List<Map<String, Object>> pendingLeaves() {
        long team = myTeam();
        List<Map<String, Object>> plans = crud.list("d28_training_plan",
                Collections.singletonMap("team_id", team), null, Collections.emptyList(), "id", 500, 0);
        Set<Long> planIds = new HashSet<>();
        for (Map<String, Object> p : plans) planIds.add(num(p.get("id")));
        if (planIds.isEmpty()) return Collections.emptyList();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> l : crud.list("d30_leave",
                Collections.singletonMap("approve_status", 0), null, Collections.emptyList(), "id", 500, 0)) {
            if (!planIds.contains(num(l.get("plan_id")))) continue;
            Map<String, Object> row = new LinkedHashMap<>(l);
            Long uid = num(l.get("user_id"));
            Map<String, Object> acc = crud.get("d01_account", uid);
            row.put("user_name", acc == null ? "学生 #" + uid : acc.get("user_name"));
            out.add(row);
        }
        return out;
    }

    /** 只能审批本队学生的请假；审批人和结果由服务端写入，前端不能伪造 */
    @Transactional
    public Map<String, Object> approveLeave(long id, int status) {
        Perm.require("leave.approve");
        if (status != 1 && status != 2)
            throw new BizException("审批结果只能是「通过(1)」或「退回(2)」");
        Map<String, Object> leave = crud.get("d30_leave", id);
        long planId = num(leave.get("plan_id"));
        if (planId <= 0) throw new BizException("该请假单没有关联训练计划，无法核对队伍归属");
        Map<String, Object> plan = crud.get("d28_training_plan", planId);
        if (num(plan.get("team_id")) != myTeam())
            throw new BizException("审批被拦下：该请假属于其他队伍，教练只能审批本队学生");
        int old = (int) num(leave.get("approve_status"));
        if (old != 0)
            throw new BizException("该请假单已审批，不能重复处理");

        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("approve_status", status);
        patch.put("approver_id", AuthContext.userId());
        crud.update("d30_leave", id, patch);
        Map<String, Object> res = crud.get("d30_leave", id);
        res.put("tip", status == 1 ? "请假已批准，出勤汇总将按豁免计算" : "请假已退回，学生可重新提交");
        return res;
    }

    /* ============ 出勤汇总（第 5 / 18 条） ============ */

    /**
     * 按打卡记录 + 已批准请假重新汇总 d31。
     * 出勤率 =（已打卡 + 已批准请假）÷ 本月本队已下发的训练计划数，学生画像使用同一公式。
     */
    @Transactional
    public Map<String, Object> recalcAttendance(String month) {
        Perm.require("att.recalc");
        String ym = month == null || month.isBlank() ? LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")) : month.trim();
        if (!ym.matches("\\d{4}-\\d{2}"))
            throw new BizException("月份格式应为 2026-03，当前为 " + ym);
        long team = myTeam();

        List<Map<String, Object>> allPlans = crud.list("d28_training_plan",
                Collections.singletonMap("team_id", team), null, Collections.emptyList(), "id", 500, 0);
        List<Map<String, Object>> plans = new ArrayList<>();
        for (Map<String, Object> p : allPlans) {
            String date = String.valueOf(p.getOrDefault("plan_date", ""));
            if (date.startsWith(ym) && num(p.get("publish_status")) == 1) plans.add(p);
        }
        if (plans.isEmpty())
            throw new BizException("本月没有已下发的训练计划，无需汇总出勤");

        Set<Long> users = new LinkedHashSet<>();
        for (Map<String, Object> p : plans) {
            long pid = num(p.get("id"));
            for (Map<String, Object> c : crud.list("d29_checkin",
                    Collections.singletonMap("plan_id", pid), null, Collections.emptyList(), "id", 500, 0))
                users.add(num(c.get("user_id")));
            for (Map<String, Object> l : crud.list("d30_leave",
                    Collections.singletonMap("plan_id", pid), null, Collections.emptyList(), "id", 500, 0))
                users.add(num(l.get("user_id")));
        }
        // 已维护过汇总但本月没有新打卡的学生也要更新（例如撤销请假后重算）
        Map<String, Object> attCond = new LinkedHashMap<>();
        attCond.put("team_id", team); attCond.put("month_no", ym);
        for (Map<String, Object> a : crud.list("d31_attendance", attCond,
                null, Collections.emptyList(), "id", 500, 0)) users.add(num(a.get("user_id")));
        users.remove(0L);

        int rows = 0, totalAttend = 0, totalLeave = 0;
        for (long uid : users) {
            int ok = 0, leave = 0;
            for (Map<String, Object> p : plans) {
                long pid = num(p.get("id"));
                Map<String, Object> ccond = new LinkedHashMap<>();
                ccond.put("plan_id", pid); ccond.put("user_id", uid);
                for (Map<String, Object> c : crud.list("d29_checkin", ccond,
                        null, Collections.emptyList(), "id", 50, 0))
                    if (num(c.get("checkin_status")) == 1) { ok++; break; }

                for (Map<String, Object> l : crud.list("d30_leave", ccond,
                        null, Collections.emptyList(), "id", 50, 0))
                    if (num(l.get("approve_status")) == 1) { leave++; break; }
            }
            double rate = Math.round((ok + leave) * 10000.0 / plans.size()) / 100.0;
            Map<String, Object> cond = new LinkedHashMap<>();
            cond.put("team_id", team); cond.put("user_id", uid); cond.put("month_no", ym);
            List<Map<String, Object>> exists = crud.list("d31_attendance", cond,
                    null, Collections.emptyList(), "id", 10, 0);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("attend_count", ok);
            data.put("leave_count", leave);
            data.put("attendance_rate", rate);
            if (exists.isEmpty()) {
                data.put("user_id", uid);
                data.put("month_no", ym);
                crud.create("d31_attendance", data);
            } else {
                crud.update("d31_attendance", num(exists.get(0).get("id")), data);
            }
            rows++; totalAttend += ok; totalLeave += leave;
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("month", ym);
        res.put("team_id", team);
        res.put("plan_count", plans.size());
        res.put("student_count", rows);
        res.put("attend_total", totalAttend);
        res.put("leave_total", totalLeave);
        res.put("tip", "已按打卡与批准请假重新汇总 " + rows + " 名队员的出勤");
        return res;
    }

    /* ============ 出场阵容提交 / 撤回（第 2 条） ============ */

    /**
     * 阵容录入的球员下拉：只返回本队在该赛事报名名单里的球员。
     * 账号表通用读接口只有学校端可用，这里走业务层按报名名单取数，避免教练看到别的账号。
     */
    public List<Map<String, Object>> lineupPlayers(long matchId) {
        Perm.require("lineup.submit");
        long team = myTeam();
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        if (num(m.get("home_team_id")) != team && num(m.get("away_team_id")) != team)
            throw new BizException("本队不是这场比赛的参赛方，不能查看本场阵容球员");
        long eventId = num(m.get("event_id"));

        Set<Long> suspended = new HashSet<>();
        for (int st : new int[]{0, 2}) { // 0 未执行、2 执行中，均尚未核销
            Map<String, Object> cond = new LinkedHashMap<>();
            cond.put("event_id", eventId);
            cond.put("exec_status", st);
            for (Map<String, Object> s : crud.list("d20_suspension", cond, null,
                    Collections.emptyList(), "id", 500, 0)) suspended.add(num(s.get("player_id")));
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : biz.rosterDetail(team, eventId)) {
            long uid = num(r.get("user_id"));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", uid);
            row.put("user_id", uid);
            row.put("user_name", r.get("player_name") == null ? ("球员 #" + uid) : r.get("player_name"));
            row.put("account_no", r.get("account_no"));
            row.put("jersey_no", r.get("jersey_no"));
            row.put("position", r.get("position"));
            row.put("suspended", suspended.contains(uid) ? 1 : 0);
            out.add(row);
        }
        return out;
    }

    /** 阵容只有通过本接口提交（lineup_status=1）才会被裁判赛前核对读取 */
    @Transactional
    public Map<String, Object> submitLineup(long matchId) {
        Perm.require("lineup.submit");
        long team = myTeam();
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        if (num(m.get("home_team_id")) != team && num(m.get("away_team_id")) != team)
            throw new BizException("提交被拦下：本队不是这场比赛的参赛方");
        if (num(m.get("match_status")) >= 2)
            throw new BizException("提交被拦下：比赛已经开始，不能再提交出场阵容");
        long eventId = num(m.get("event_id"));

        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("match_id", matchId);
        cond.put("team_id", team);
        List<Map<String, Object>> mine = crud.list("d32_lineup", cond,
                null, Collections.emptyList(), "id", 200, 0);
        for (Map<String, Object> r : mine)
            if (num(r.get("lineup_status")) == 1)
                throw new BizException("阵容已提交并锁定；如需调整请先撤回，再修改后重新提交");
        int min = 11, max = 20;
        if (mine.size() < min || mine.size() > max)
            throw new BizException("阵容提交被拦下：当前 " + mine.size() + " 人，出场名单须 " + min + "–" + max + " 人");
        long starters = mine.stream().filter(r -> num(r.get("start_flag")) == 1).count();
        if (starters > 11)
            throw new BizException("阵容提交被拦下：首发 " + starters + " 人，最多 11 人");

        Map<String, Object> rcond = new LinkedHashMap<>();
        rcond.put("team_id", team); rcond.put("event_id", eventId); rcond.put("list_status", 1);
        Set<Long> allowed = new HashSet<>();
        for (Map<String, Object> r : crud.list("d13_roster", rcond,
                null, Collections.emptyList(), "id", 200, 0)) allowed.add(num(r.get("user_id")));
        for (Map<String, Object> r : mine)
            if (!allowed.contains(num(r.get("user_id"))))
                throw new BizException("阵容提交被拦下：球员 #" + num(r.get("user_id")) + " 不在本队本赛事报名名单中");

        Map<Long, String> suspended = new LinkedHashMap<>();
        for (Map<String, Object> s : ops.activeSuspensions(eventId))
            suspended.put(num(s.get("player_id")), String.valueOf(s.get("source_card")));
        for (Map<String, Object> r : mine) {
            Long uid = num(r.get("user_id"));
            if (suspended.containsKey(uid))
                throw new BizException("阵容提交被拦下：" + uid + " 号球员处于停赛期（" + suspended.get(uid) + "），不得进入出场阵容");
        }

        for (Map<String, Object> r : mine) {
            ops.setLineupStatus(num(r.get("id")), 1, team);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("match_id", matchId);
        res.put("team_id", team);
        res.put("player_count", mine.size());
        res.put("starters", starters);
        res.put("tip", "出场阵容已提交并锁定，裁判赛前核对将按这份阵容执行");
        return res;
    }

    @Transactional
    public Map<String, Object> withdrawLineup(long matchId) {
        Perm.require("lineup.submit");
        long team = myTeam();
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        if (num(m.get("home_team_id")) != team && num(m.get("away_team_id")) != team)
            throw new BizException("撤回被拦下：本队不是这场比赛的参赛方");
        if (num(m.get("match_status")) >= 2)
            throw new BizException("撤回被拦下：比赛已经开始，出场阵容不可再改");
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("match_id", matchId);
        cond.put("team_id", team);
        int n = 0;
        for (Map<String, Object> r : crud.list("d32_lineup", cond,
                null, Collections.emptyList(), "id", 200, 0)) {
            if (num(r.get("lineup_status")) == 1) {
                ops.setLineupStatus(num(r.get("id")), 0, team);
                n++;
            }
        }
        if (n == 0) throw new BizException("没有已提交的出场阵容可以撤回");
        return Map.of("match_id", matchId, "withdrawn", n, "tip", "已撤回提交，可调整后重新提交");
    }
}

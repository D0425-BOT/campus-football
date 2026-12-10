package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.*;
import com.campus.football.util.AuthContext;
import com.campus.football.util.NoGen;
import com.campus.football.util.Perm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

/** 成绩六态逐级流转（待开赛→进行中→待确认→已确认→已公示→已归档），带 status 条件乐观锁；公示期 48 小时 */
@Service
public class ScoreService {
    private final BizMapper biz;
    private final FlowMapper flow;
    private final CrudService crud;
    private final RuleService rule;
    private static final List<String> STATES = Arrays.asList(
            "待开赛", "进行中", "待确认", "已确认", "已公示", "已归档");
    public ScoreService(BizMapper biz, FlowMapper flow, CrudService crud, RuleService rule) {
        this.biz = biz; this.flow = flow; this.crud = crud; this.rule = rule;
    }

    public List<Map<String, Object>> matches(long eventId) {
        // 教练未绑定执教队伍时，teamScope()=0 是「不过滤」哨兵，SQL 会放行全量比赛；
        // 必须在传参前拦下，绝不能把 0 透传下去（与 qualifications/scores 口径一致）。
        long teamId = AuthContext.teamScope();
        if (AuthContext.is("COACH") && teamId <= 0) return Collections.emptyList();
        return flow.matchFlowDetail(eventId, AuthContext.collegeScope(), teamId);
    }
    public List<Map<String, Object>> scores(long eventId) {
        // 数据范围：学院限本院、教练限本队、学生限本人所在队伍（需求 Must have）
        // 同样要拦教练未绑队：teamId=0 哨兵会让 scoreDetail 返回全部成绩。
        long teamId = AuthContext.teamScope();
        if (AuthContext.is("COACH") && teamId <= 0) return Collections.emptyList();
        return biz.scoreDetail(eventId,
                com.campus.football.util.AuthContext.collegeScope(),
                teamId,
                com.campus.football.util.AuthContext.userScope());
    }
    public List<String> states() { return STATES; }

    private static int intOf(Object o) { return o == null ? 0 : ((Number) o).intValue(); }
    private long collegeOf(long teamId) {
        if (teamId == 0) return 0L;
        // 确认成绩需要读参赛双方队伍的学院归属，属于跨院业务查询。
        // 必须走专用 Mapper，不能走通用 CRUD（学院端行级守卫只允许读本院队伍，会误拦对方学院）。
        Long c = biz.collegeIdOfTeam(teamId);
        return c == null ? 0L : c;
    }

    /**
     * 学院端核对确认：参赛双方学院各确认一次，双方都确认后成绩才流转到「已确认」。
     * 总学院管理员（org_id=0）不能代替分院确认；同院两队的内战一次确认即代表双方。
     */
    @Transactional
    public Map<String, Object> confirm(long scoreId) {
        long myCollege = AuthContext.collegeScope();
        if (myCollege == 0L)
            throw new BizException("确认被拦下：总学院管理员不能代替分院确认，请用本院管理员账号操作");
        Map<String, Object> sc = crud.get("d21_score", scoreId);
        if (sc == null) throw new BizException("确认被拦下：成绩记录不存在");
        if (!"待确认".equals(String.valueOf(sc.get("score_status"))))
            throw new BizException("确认被拦下：只有「待确认」的成绩需要确认（当前 "
                    + sc.get("score_status") + "）");
        long matchId = sc.get("match_id") == null ? 0L : ((Number) sc.get("match_id")).longValue();
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        if (m == null) throw new BizException("确认被拦下：找不到对应比赛");
        long homeTeam = m.get("home_team_id") == null ? 0L : ((Number) m.get("home_team_id")).longValue();
        long awayTeam = m.get("away_team_id") == null ? 0L : ((Number) m.get("away_team_id")).longValue();
        long hc = collegeOf(homeTeam), ac = collegeOf(awayTeam);
        boolean homeSide = hc == myCollege, awaySide = ac == myCollege;
        if (!homeSide && !awaySide)
            throw new BizException("确认被拦下：比赛 #" + matchId + " 不属于你的学院，只有参赛双方学院可以确认成绩");
        if ((!homeSide || intOf(sc.get("home_confirm_status")) == 1)
                && (!awaySide || intOf(sc.get("away_confirm_status")) == 1))
            throw new BizException("本院已完成确认，正在等待对方学院确认");
        String side = homeSide && awaySide ? "BOTH" : (homeSide ? "HOME" : "AWAY");
        Long uid = AuthContext.userId();
        flow.stampCollegeConfirm(scoreId, side, uid == null ? 0L : uid);
        Map<String, Object> after = crud.get("d21_score", scoreId);
        if (intOf(after.get("home_confirm_status")) == 1 && intOf(after.get("away_confirm_status")) == 1)
            return advanceConfirmed(scoreId);
        return crud.get("d21_score", scoreId);
    }

    /** 双方确认完成后推进到「已确认」；不走 transition 的委托，避免递归 */
    private Map<String, Object> advanceConfirmed(long scoreId) {
        Map<String, Object> sc = crud.get("d21_score", scoreId);
        String cur = String.valueOf(sc.get("score_status"));
        if (!"待确认".equals(cur))
            throw new BizException("流转被拦下：当前成绩状态为「" + cur + "」，不能确认");
        long version = sc.get("status_version") == null ? 0 : ((Number) sc.get("status_version")).longValue();
        int n = biz.scoreTransition(scoreId, cur, "已确认", version);
        if (n == 0) throw new BizException("流转失败：数据已被他人修改（乐观锁冲突），请刷新后重试");
        flow.stampConfirm(scoreId);
        return crud.get("d21_score", scoreId);
    }

    /** 裁判只能为本人被指派的比赛录分；d16 存裁判档案编号，需先把账号换算成档案编号 */
    private void assertMyMatch(long matchId) {
        if (!AuthContext.is("REFEREE")) return;
        Long me = AuthContext.userId();
        Long rid = me == null ? null : biz.refereeIdOf(me);
        if (rid == null) throw new BizException("当前账号尚未登记裁判档案，无法录入比分");
        if (biz.countMyAssign(matchId, rid) == 0)
            throw new BizException("录入被拦下：比赛#" + matchId + " 没有指派给你，裁判只能录入本人执裁的比赛");
    }

    /** 裁判录入赛况：生成/更新比分，同时把成绩推进到「待确认」，并写比赛记录单 */
    @Transactional
    public Map<String, Object> record(long matchId, int home, int away, String reason) {
        if (home < 0 || away < 0) throw new BizException("比分不能为负数");
        assertMyMatch(matchId);
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        Object evId = m.get("event_id");
        if (evId != null) crud.assertEventOpen(((Number) evId).longValue());
        if (((Number) m.getOrDefault("publish_status", 0)).intValue() != 1)
            throw new BizException("录入被拦下：赛程尚未发布");
        // 比赛必须处于「进行中(2)」或「待确认(3)」：待开赛不可抢录，已确认须先走回退
        int ms = ((Number) m.getOrDefault("match_status", 0)).intValue();
        if (ms != 2 && ms != 3)
            throw new BizException("录入被拦下：当前比赛状态不是「进行中 / 待确认」，不可录入比分（当前值 " + ms + "）");
        Map<String, Object> sc = flow.scoreByMatch(matchId);
        if (sc == null) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("match_id", matchId);
            d.put("season_id", m.get("season_id"));
            d.put("event_id", m.get("event_id"));
            d.put("home_score", home);
            d.put("away_score", away);
            d.put("score_status", "待确认");
            d.put("status_version", 0);
            sc = crud.create("d21_score", d);
        } else {
            String st = String.valueOf(sc.get("score_status"));
            // 只允许改「待确认」的成绩；已确认须先走回退流程，符合六态逐级流转
            if (!"待确认".equals(st))
                throw new BizException("录入被拦下：当前成绩状态为「" + st + "」，不可直接修改比分，请先走成绩回退流程");
            // 四端改进第 10 条：待确认状态下覆盖比分必须填原因、最多改 2 次、每笔都留痕
            Perm.require("score.modify");
            if (reason == null || reason.trim().length() < 4)
                throw new BizException("比分修改被拦下：请填写修改原因（不少于 4 个字），便于留痕追溯");
            long changed = crud.count("d37_message", Collections.emptyMap(),
                    "比分修改：比赛#" + matchId, Arrays.asList("title"));
            if (changed >= 2)
                throw new BizException("比分修改被拦下：本场比分已修改 2 次，如需更正请走学校端成绩回退流程");
            int oldHome = sc.get("home_score") == null ? 0 : ((Number) sc.get("home_score")).intValue();
            int oldAway = sc.get("away_score") == null ? 0 : ((Number) sc.get("away_score")).intValue();
            long sid = ((Number) sc.get("id")).longValue();
            flow.updateScoreValue(sid, home, away);
            // 比分改了，之前任何学院的确认都作废，双方需重新核对确认
            flow.resetCollegeConfirm(sid);
            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("msg_no", NoGen.of("SC"));
            msg.put("sender_id", AuthContext.userId());
            msg.put("receiver_id", null);
            msg.put("msg_type", 1);
            msg.put("title", "比分修改：比赛#" + matchId);
            msg.put("content", "比赛#" + matchId + " 比分 " + oldHome + ":" + oldAway + " → " + home + ":"
                    + away + "，操作人 " + AuthContext.userId() + "，原因：" + reason.trim());
            msg.put("read_status", 0);
            msg.put("send_time", LocalDateTime.now().withNano(0).toString().replace("T", " "));
            crud.create("d37_message", msg);
            sc = flow.scoreByMatch(matchId);
        }
        Map<String, Object> recCond = new LinkedHashMap<>(); recCond.put("match_id", matchId);
        if (crud.count("d17_match_record", recCond, null, Collections.emptyList()) == 0) {
            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("match_id", matchId);
            rec.put("home_score", home);
            rec.put("away_score", away);
            rec.put("record_status", 0);
            rec.put("referee_sign", 0);
            rec.put("home_captain_sign", 0);
            rec.put("away_captain_sign", 0);
            rec.put("match_end_time", LocalDateTime.now().withNano(0).toString().replace("T", " "));
            crud.create("d17_match_record", rec);
        }
        // 带状态条件推进，避免与赛前核对等操作并发覆盖
        flow.setMatchStatusIf(matchId, ms, 3);
        // 现实口径：比赛实际打完（进行中→待确认）即核销该球员本场应执行的停赛一场。
        // 只在首次由「进行中」推进时核销；比分修改（ms=3 重录）不重复核销。
        if (ms == 2) consumeSuspensions(matchId);
        return sc;
    }

    /** 自动核销：本场完赛后，把「触发场次之后、上次执行之后、本队第一场已完赛」的停赛各消耗一场 */
    private void consumeSuspensions(long matchId) {
        List<Map<String, Object>> due = flow.suspensionsToConsume(matchId);
        for (Map<String, Object> s : due) {
            long id = ((Number) s.get("id")).longValue();
            int rounds = ((Number) s.get("suspend_rounds")).intValue();
            if (rounds > 1) flow.decrementSuspension(id, matchId);
            else flow.completeSuspension(id, matchId);
        }
    }

    /** 六态逐级流转：只允许前进一级，跳级直接拦下；带 status_version 乐观锁 */
    @Transactional
    public Map<String, Object> transition(long scoreId, String next) {
        // 待确认 → 已确认 必须走双方学院分别确认，不允许直接调用流转接口绕过
        if ("已确认".equals(next)) return confirm(scoreId);
        Map<String, Object> sc = crud.get("d21_score", scoreId);
        String cur = String.valueOf(sc.get("score_status"));
        int ci = STATES.indexOf(cur), ni = STATES.indexOf(next);
        if (ni < 0) throw new BizException("目标状态不合法");
        if (ci < 0) throw new BizException("当前状态异常：" + cur);
        if (ni != ci + 1)
            throw new BizException("流转被拦下：成绩必须逐级流转（" + String.join(" → ", STATES)
                    + "），不能从「" + cur + "」跳到「" + next + "」");
        long version = sc.get("status_version") == null ? 0 : ((Number) sc.get("status_version")).longValue();
        int n = biz.scoreTransition(scoreId, cur, next, version);
        if (n == 0) throw new BizException("流转失败：数据已被他人修改（乐观锁冲突），请刷新后重试");

        if ("已确认".equals(next)) flow.stampConfirm(scoreId);
        if ("已归档".equals(next)) assertArchivable(sc, scoreId);
        return crud.get("d21_score", scoreId);
    }

    /**
     * 现实口径：归档=成绩正式生效，必须在「公示期结束 + 48 小时申诉窗口关闭」且无在途申诉之后。
     * 公示结束只是能看出结果，申诉窗口内还能翻案，提前归档等于剥夺申诉权。
     */
    private void assertArchivable(Map<String, Object> sc, long scoreId) {
        Map<String, Object> p = publicityOf(sc);
        if (p != null) {
            LocalDateTime end = com.campus.football.util.TimeUtil.toLocalDateTime(p.get("appeal_deadline_time"));
            if (end == null) end = com.campus.football.util.TimeUtil.toLocalDateTime(p.get("publicity_end_time"));
            if (end != null && LocalDateTime.now().isBefore(end))
                throw new BizException("归档被拦下：公示期 " + rule.publicityHours()
                        + " 小时及其后的 " + rule.appealHours()
                        + " 小时申诉窗口尚未结束（申诉截止 "
                        + com.campus.football.util.TimeUtil.toDbString(end)
                        + "），期满且无申诉才能归档");
        }
        long matchId = sc.get("match_id") == null ? 0 : ((Number) sc.get("match_id")).longValue();
        int pending = biz.pendingAppealsOfMatch(matchId);
        if (pending > 0)
            throw new BizException("归档被拦下：本场还有 " + pending
                    + " 件申诉未裁定，须先完成裁定再归档");
        flow.stampArchive(scoreId);
    }

    /**
     * 取该成绩对应的公示记录：优先用 d21_score.publish_time 精确匹配（发布时与公示表同一时刻写入），
     * 避免同一赛季多赛事分别公示时「按 season_id 取最新一条」拿错公示期。
     * 历史数据 publish_time 缺失或匹配不到时回退到赛季最新公示，保证旧流程不受影响。
     */
    private Map<String, Object> publicityOf(Map<String, Object> sc) {
        long seasonId = sc.get("season_id") == null ? 1L : ((Number) sc.get("season_id")).longValue();
        String publishTime = com.campus.football.util.TimeUtil.toDbString(
                com.campus.football.util.TimeUtil.toLocalDateTime(sc.get("publish_time")));
        Map<String, Object> p = publishTime == null ? null : flow.publicityOfScore(seasonId, publishTime);
        return p != null ? p : flow.latestPublicity(seasonId);
    }

    /** 发布公示：写 d22_publicity，公示期 48h，申诉截止 = 公示结束后 48h */
    @Transactional
    public Map<String, Object> publish(long scoreId) {
        Map<String, Object> sc = crud.get("d21_score", scoreId);
        if (!"已确认".equals(String.valueOf(sc.get("score_status"))))
            throw new BizException("公示被拦下：成绩必须先到「已确认」状态");
        LocalDateTime now = LocalDateTime.now().withNano(0);
        LocalDateTime pubEnd = now.plusHours(rule.publicityHours());
        LocalDateTime appealEnd = pubEnd.plusHours(rule.appealHours());
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("publish_no", NoGen.of("P"));
        d.put("season_id", sc.get("season_id"));
        d.put("publish_scope", "全校");
        d.put("operator_id", 1);
        d.put("publish_time", now.toString().replace("T", " "));
        d.put("publicity_start_time", now.toString().replace("T", " "));
        d.put("publicity_end_time", pubEnd.toString().replace("T", " "));
        d.put("appeal_deadline_time", appealEnd.toString().replace("T", " "));
        d.put("pause_flag", 0);
        d.put("appeal_count", 0);
        crud.create("d22_publicity", d);
        // 回写成绩表的公示时间（publish_time 只表示公示发布，不再被确认操作误写）
        flow.stampPublish(scoreId, now.toString().replace("T", " "));
        return transition(scoreId, "已公示");
    }

    /**
     * 成绩回退 / 撤销公示（图 1-20）：只允许退一级，必须填原因并留痕。
     * 已确认 → 待确认（学院撤销确认）；已公示 → 已确认（学校撤销公示，须在公示期内）。
     * 已归档属冻结数据，不允许回退。
     */
    @Transactional
    public Map<String, Object> rollback(long scoreId, String reason) {
        if (reason == null || reason.trim().length() < 5)
            throw new BizException("回退被拦下：必须填写退回原因（不少于 5 个字），便于留痕追溯");
        Map<String, Object> sc = crud.get("d21_score", scoreId);
        String cur = String.valueOf(sc.get("score_status"));
        if (!"已确认".equals(cur) && !"已公示".equals(cur))
            throw new BizException("回退被拦下：当前状态为「" + cur
                    + "」，只有「已确认」「已公示」可以退回上一级（已归档为冻结数据，不可回退）");
        if ("已公示".equals(cur)) assertPublicityOpen(sc);
        doRollback(scoreId, cur, reason);
        return crud.get("d21_score", scoreId);
    }

    /** 公示是否仍在可撤销窗口内（撤销公示 / 裁定自动回退共用） */
    private void assertPublicityOpen(Map<String, Object> sc) {
        Map<String, Object> p = publicityOf(sc);
        if (p != null) {
            LocalDateTime end = com.campus.football.util.TimeUtil.toLocalDateTime(p.get("publicity_end_time"));
            if (end != null && LocalDateTime.now().isAfter(end))
                throw new BizException("撤销公示被拦下：公示期已于 "
                        + com.campus.football.util.TimeUtil.toDbString(end)
                        + " 结束，公示结束后只能归档，不能再撤销");
        }
    }

    /** 回退核心：带乐观锁退回一级，双方确认标记按需清零，消息留痕 */
    private void doRollback(long scoreId, String cur, String reason) {
        String prev = "已确认".equals(cur) ? "待确认" : "已确认";
        Map<String, Object> sc = crud.get("d21_score", scoreId);
        long version = sc.get("status_version") == null ? 0 : ((Number) sc.get("status_version")).longValue();
        int n = biz.scoreTransition(scoreId, cur, prev, version);
        if (n == 0) throw new BizException("回退失败：数据已被他人修改（乐观锁冲突），请刷新后重试");
        if ("已确认".equals(cur)) flow.resetCollegeConfirm(scoreId);

        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("msg_no", NoGen.of("RB"));
        msg.put("sender_id", com.campus.football.util.AuthContext.userId());
        msg.put("receiver_id", null);
        msg.put("msg_type", 3);
        msg.put("title", "成绩回退：" + cur + " → " + prev);
        msg.put("content", "比赛成绩（score_id=" + scoreId + "）已回退，原因：" + reason.trim());
        msg.put("read_status", 0);
        msg.put("send_time", LocalDateTime.now().withNano(0).toString().replace("T", " "));
        crud.create("d37_message", msg);
    }

    /**
     * 裁定改判专用：先判断可否回退，能则回退返回 true；否则返回 false 且不抛异常。
     * 绝不把 BizException 带进裁定事务——内层事务一旦标记 rollback-only，
     * 外层即使 catch 了也会在提交时抛 UnexpectedRollbackException，连带裁定一起回滚（曾经的 500 根因）。
     */
    public boolean autoRollbackForVerdict(long scoreId, String reason) {
        Map<String, Object> sc = crud.get("d21_score", scoreId);
        if (sc == null) return false;
        String cur = String.valueOf(sc.get("score_status"));
        if (!"已确认".equals(cur) && !"已公示".equals(cur)) return false;
        if ("已公示".equals(cur)) {
            Map<String, Object> p = publicityOf(sc);
            if (p != null) {
                LocalDateTime end = com.campus.football.util.TimeUtil.toLocalDateTime(p.get("publicity_end_time"));
                if (end != null && LocalDateTime.now().isAfter(end)) return false;
            }
        }
        try {
            doRollback(scoreId, cur, reason);
            return true;
        } catch (BizException e) {
            return false;
        }
    }
}

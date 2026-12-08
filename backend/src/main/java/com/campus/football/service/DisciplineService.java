package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.*;
import com.campus.football.util.AuthContext;
import com.campus.football.util.NoGen;
import com.campus.football.util.Perm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** 判罚 → 停赛（黄牌累计2张停1场、红牌停1场，按 球员×赛事 累计不跨赛事；赛季仅汇总展示）→ 申诉 48h → 裁定回写 */
@Service
public class DisciplineService {
    private final CrudService crud;
    private final BizMapper biz;
    private final FlowMapper flow;
    private final RuleService rule;
    private final ScoreService scoreService;
    private final MatchOpsService matchOps;
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public DisciplineService(CrudService crud, BizMapper biz, FlowMapper flow, RuleService rule,
                             ScoreService scoreService, MatchOpsService matchOps) {
        this.crud = crud; this.biz = biz; this.flow = flow; this.rule = rule;
        this.scoreService = scoreService; this.matchOps = matchOps;
    }

    public List<Map<String, Object>> fouls() {
        return flow.foulDetail(com.campus.football.util.AuthContext.userScope(),
                               com.campus.football.util.AuthContext.teamScope());
    }
    public List<Map<String, Object>> suspensions() {
        return biz.suspensionDetail(com.campus.football.util.AuthContext.userScope());
    }
    public List<Map<String, Object>> seasonSummary() { return biz.suspensionSeasonSummary(); }
    public List<Map<String, Object>> appeals() {
        // 学生只看本人申诉，学院看本院相关比赛，学校看全部
        return biz.appealDetail(AuthContext.collegeScope(), AuthContext.userScope());
    }
    public List<Map<String, Object>> verdicts() { return flow.verdictDetail(); }

    /** 裁判录入口径：新增一张牌，自动按「球员×赛事」结算停赛 */
    @Transactional
    public Map<String, Object> addCard(Map<String, Object> body) {
        long matchId = lng(body.get("match_id"), 0);
        long playerId = lng(body.get("player_id"), 0);
        int cardType = intOf(body.get("card_type"), 1);
        if (matchId <= 0 || playerId <= 0) throw new BizException("比赛与球员不能为空");
        if (cardType != 1 && cardType != 2) throw new BizException("牌型只能是黄牌(1)或红牌(2)");
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        long eventId = ((Number) m.get("event_id")).longValue();
        long seasonId = ((Number) m.get("season_id")).longValue();
        // 四端改进第 8 条：判罚与进球事件共用同一份名单校验，防止给没上场的人凭空录牌触发停赛
        matchOps.assertPlayerInMatch(matchId, playerId);

        // 裁判只能给本人被指派的比赛录牌；d19.referee_id 存裁判档案编号，不是账号编号
        long refereeId = resolveRefereeId(matchId);

        Map<String, Object> d = new LinkedHashMap<>();
        d.put("match_id", matchId);
        d.put("player_id", playerId);
        d.put("event_id", eventId);
        d.put("season_id", seasonId);
        d.put("card_type", cardType);
        d.put("foul_desc", String.valueOf(body.getOrDefault("foul_desc", cardType == 1 ? "黄牌" : "红牌")));
        d.put("referee_id", refereeId);
        d.put("foul_minute", intOf(body.get("foul_minute"), 0));
        Map<String, Object> foul = crud.create("d19_foul_record", d);
        long foulId = ((Number) foul.get("id")).longValue();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("foul", foul);
        result.put("card_accumulation", biz.cardAccumulation(playerId, eventId));
        result.put("suspension", settle(playerId, eventId, seasonId, matchId, cardType, foulId));
        return result;
    }

    /** 判罚录入的裁判归属：裁判端强制取本人档案，且必须是本人被指派的比赛；学校端可代录（默认 1 号裁判） */
    private long resolveRefereeId(long matchId) {
        if (!AuthContext.is("REFEREE")) return 1L;
        Long me = AuthContext.userId();
        Long rid = me == null ? null : biz.refereeIdOf(me);
        if (rid == null) throw new BizException("当前账号尚未登记裁判档案（d07_referee），无法录入判罚");
        if (biz.countMyAssign(matchId, rid) == 0)
            throw new BizException("判罚录入被拦下：比赛#" + matchId + " 没有指派给你，裁判只能为本人被指派的比赛录牌");
        return rid;
    }

    /** 停赛结算：只在当前 event_id 内累计，绝不跨赛事；season_id 仅写入供汇总视图展示 */
    private Object settle(long playerId, long eventId, long seasonId, long matchId, int cardType, long foulId) {
        Map<String, Object> acc = biz.cardAccumulation(playerId, eventId);
        int yellow = acc == null ? 0 : ((Number) acc.getOrDefault("yellow_cards", 0)).intValue();
        int red = acc == null ? 0 : ((Number) acc.getOrDefault("red_cards", 0)).intValue();
        int rounds = 0;
        String source = "MATCH-" + matchId;
        if (cardType == 2) {
            rounds = rule.redSuspendRounds();
            source = "RED-" + foulId;
        } else if (yellow > 0 && yellow % rule.cardLimit() == 0) {
            rounds = rule.suspendRounds();
            source = "YELLOW-" + (yellow / rule.cardLimit()) + "-" + eventId;
        }
        if (rounds <= 0) return null;
        if (flow.suspensionExists(playerId, eventId, source) > 0) return null;

        Map<String, Object> s = new LinkedHashMap<>();
        s.put("player_id", playerId);
        s.put("event_id", eventId);
        s.put("season_id", seasonId);
        s.put("match_id", matchId);
        s.put("suspend_rounds", rounds);
        s.put("source_card", cardType == 2 ? "红牌" : "黄牌累计" + yellow + "张");
        s.put("exec_status", 0);
        s.put("card_count", yellow);
        s.put("source_match_ids", source);
        s.put("waived", 0);
        return crud.create("d20_suspension", s);
    }

    /** 申诉提交：起算点 = 比赛结束或公示结束后 48 小时内；同一事项只可申诉一次 */
    @Transactional
    public Map<String, Object> submitAppeal(Map<String, Object> body) {
        long matchId = lng(body.get("match_id"), 0);
        int appealType = intOf(body.get("appeal_type"), 1);
        long applicantId = AuthContext.userId() == null ? lng(body.get("applicant_id"), 5) : AuthContext.userId();
        if (matchId <= 0) throw new BizException("比赛不能为空");
        String reason = String.valueOf(body.getOrDefault("reason", ""));
        if (reason.isBlank()) throw new BizException("申诉理由不能为空");

        if (biz.appealDuplicate(matchId, applicantId, appealType) > 0)
            throw new BizException("申诉被拦下：同一事项只可申诉一次");
        // 四端改进第 17 条：只有本场双方名单里的当事人才有申诉资格
        if (biz.appealEligible(matchId, applicantId) == 0)
            throw new BizException("申诉被拦下：只能对本人参赛的比赛提出申诉");

        Map<String, Object> base = flow.appealBase(matchId);
        if (base == null) throw new BizException("比赛不存在");
        // 基线 v2：成绩申诉(2)按「公示结束」起算；判罚/资格申诉(1/3)按「比赛结束」起算。两者窗口均 48 小时。
        LocalDateTime baseTime = null;
        String baseType;
        if (appealType == 2) {
            baseType = "公示结束";
            baseTime = com.campus.football.util.TimeUtil.toLocalDateTime(base.get("publicity_end_time"));
            if (baseTime == null)
                throw new BizException("申诉被拦下：成绩尚未公示，成绩申诉须从公示结束后起算 48 小时");
        } else {
            baseType = "比赛结束";
            baseTime = com.campus.football.util.TimeUtil.toLocalDateTime(base.get("match_end_time"));
            if (baseTime == null)
                throw new BizException("申诉被拦下：比赛尚未结束，无法起算 48 小时");
        }
        LocalDateTime deadline = baseTime.plusHours(rule.appealHours());
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(deadline))
            throw new BizException("申诉被拦下：已超过 " + rule.appealHours() + " 小时时限（起算点："
                    + baseType + " " + baseTime.format(F) + "，截止 " + deadline.format(F) + "）");

        Map<String, Object> d = new LinkedHashMap<>();
        d.put("appeal_no", NoGen.of("A"));
        d.put("match_id", matchId);
        d.put("applicant_id", applicantId);
        d.put("appeal_type", appealType);
        d.put("reason", reason);
        d.put("appeal_status", 0);
        d.put("submit_time", now.withNano(0).toString().replace("T", " "));
        d.put("base_type", baseType);
        d.put("base_time", baseTime.toString().replace("T", " "));
        d.put("deadline_time", deadline.toString().replace("T", " "));
        return crud.create("d24_appeal", d);
    }

    /**
     * 学校受理申诉：待受理(0) → 已受理(1)。现实里受理是裁定前的独立动作，
     * 受理时才在公示上记一件申诉并暂停公示，裁定阶段不再重复计数。
     */
    @Transactional
    public Map<String, Object> acceptAppeal(long appealId, boolean accept) {
        Perm.require("disc.verdict");
        Map<String, Object> a = crud.get("d24_appeal", appealId);
        if (a == null) throw new BizException("受理失败：申诉不存在");
        int st = ((Number) a.getOrDefault("appeal_status", 0)).intValue();
        if (st != 0) throw new BizException("受理被拦下：该申诉已受理或已裁定，不能重复处理");
        long matchId = ((Number) a.get("match_id")).longValue();
        Map<String, Object> base = flow.appealBase(matchId);
        if (accept) {
            if (flow.acceptAppeal(appealId) == 0)
                throw new BizException("受理失败：数据已被他人处理，请刷新后重试");
            if (base != null && base.get("publish_time") != null && base.get("season_id") != null) {
                flow.bumpPublicityAppeal(((Number) base.get("season_id")).longValue(),
                        String.valueOf(base.get("publish_time")));
            }
            flow.finishTodo(4, appealId);
        } else {
            if (flow.rejectAppeal(appealId) == 0)
                throw new BizException("处理失败：数据已被他人处理，请刷新后重试");
            flow.finishTodo(4, appealId);
        }
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("msg_no", NoGen.of("AA"));
        msg.put("receiver_id", a.get("applicant_id"));
        msg.put("msg_type", 5);
        msg.put("title", (accept ? "申诉已受理：" : "申诉不予受理：") + str(a.get("appeal_no")));
        msg.put("content", "你提交的申诉「" + str(a.get("appeal_no")) + "」"
                + (accept ? "学校已受理，将组织复核并作出裁定" : "经审查不予受理，如有异议请联系学校"));
        msg.put("read_status", 0);
        msg.put("send_time", java.time.LocalDateTime.now().withNano(0).toString().replace("T", " "));
        crud.create("d37_message", msg);
        return crud.get("d24_appeal", appealId);
    }

    /** 学校裁定：维持 / 改判 / 撤销；改判回写成绩与停赛 */
    @Transactional
    public Map<String, Object> verdict(long appealId, String verdictType, String text, boolean changed) {
        Map<String, Object> a = crud.get("d24_appeal", appealId);
        if (((Number) a.getOrDefault("appeal_status", 0)).intValue() >= 2)
            throw new BizException("该申诉已裁定，不能重复裁定");
        if (!Arrays.asList("维持", "改判", "撤销").contains(verdictType))
            throw new BizException("裁定类型只能是 维持 / 改判 / 撤销");

        Map<String, Object> v = new LinkedHashMap<>();
        v.put("appeal_id", appealId);
        v.put("reviewer_id", AuthContext.userId() == null ? 1L : AuthContext.userId());
        v.put("verdict", text);
        v.put("verdict_type", verdictType);
        v.put("changed", changed ? 1 : 0);
        v.put("score_rollback_flag", 0);
        v.put("suspension_waived_flag", 0);
        Map<String, Object> saved = crud.create("d25_verdict", v);
        flow.appealStatus(appealId, 2);

        if (changed) {
            long matchId = ((Number) a.get("match_id")).longValue();
            Map<String, Object> sc = flow.scoreByMatch(matchId);
            // 裁定与成绩更正解耦：只有「已确认 / 已公示」能自动回退；已归档等冻结状态
            // 裁定照常成立，只是不自动改分，另发消息告知学校端人工更正。
            boolean rolledBack = false;
            if (sc != null)
                rolledBack = scoreService.autoRollbackForVerdict(((Number) sc.get("id")).longValue(),
                        "申诉改判：" + (text == null ? "" : text));
            Map<String, Object> patch = new LinkedHashMap<>();
            patch.put("score_rollback_flag", rolledBack ? 1 : 0);
            crud.update("d25_verdict", ((Number) saved.get("id")).longValue(), patch);
            if (!rolledBack) {
                Map<String, Object> msg = new LinkedHashMap<>();
                msg.put("msg_no", NoGen.of("VJ"));
                msg.put("receiver_id", null);
                msg.put("msg_type", 1);
                msg.put("title", "改判裁定已生效，成绩需人工更正：比赛#" + matchId);
                msg.put("content", "申诉 #" + appealId + " 改判成立，但成绩处于「"
                        + (sc == null ? "无成绩" : sc.get("score_status"))
                        + "」，系统未自动改分。请学校端核对裁定后手动调整成绩。裁定：" + (text == null ? "" : text));
                msg.put("read_status", 0);
                msg.put("send_time", java.time.LocalDateTime.now().withNano(0).toString().replace("T", " "));
                crud.create("d37_message", msg);
            }
        }
        if ("撤销".equals(verdictType)) {
            // 按比赛编号精确豁免该场产生的未执行停赛。source_card 存的是 RED-/YELLOW- 前缀，
            // 旧代码只匹配 "MATCH-" 永不成立，导致撤销裁定不豁免停赛（业务闭环断裂）。
            Map<String, Object> cond = new LinkedHashMap<>();
            cond.put("match_id", a.get("match_id"));
            cond.put("waived", 0);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> list = crud.list("d20_suspension", cond, null,
                    Collections.emptyList(), "id desc", 100, 0);
            for (Map<String, Object> s : list)
                flow.waiveSuspension(((Number) s.get("id")).longValue());
        }
        flow.finishTodo(4, appealId);
        return saved;
    }

    /**
     * 违纪案件跨院转交（图 1-28）：学校端把案件转给另一学院核查，或接收学院填写核查意见。
     * 转交只改状态与字段、不删除原上报，任何一端都不能绕过权限直接改这些字段。
     */
    @Transactional
    public Map<String, Object> transfer(long reportId, Long toOrgId, String reason, String opinion) {
        Map<String, Object> r = crud.get("d26_discipline_report", reportId);
        int status = r.get("transfer_status") == null ? 0 : ((Number) r.get("transfer_status")).intValue();
        int handle = r.get("handle_status") == null ? 0 : ((Number) r.get("handle_status")).intValue();

        Map<String, Object> patch = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        String stamp = java.time.LocalDateTime.now().withNano(0).toString().replace("T", " ");

        if (AuthContext.is("SCHOOL")) {
            Perm.require("disc.transfer");
            if (toOrgId == null || toOrgId <= 0) throw new BizException("请选择接收核查的学院");
            if (biz.collegeExists(toOrgId) == 0) throw new BizException("接收学院不存在，请重新选择");
            String why = reason == null ? "" : reason.trim();
            if (why.length() < 2) throw new BizException("转交原因请写得具体些（至少 2 个字）");
            patch.put("transfer_from_org", r.get("team_id") == null ? null : biz.collegeIdOfTeam(lng(r.get("team_id"), 0)));
            patch.put("transfer_to_org", toOrgId);
            patch.put("transfer_status", 1);
            patch.put("transfer_time", stamp);
            patch.put("transfer_reason", why);
            patch.put("check_opinion", null);
            patch.put("check_time", null);
            patch.put("handle_status", 3); // 3=核查中
            // 通知接收学院负责人（找不到负责人时仍完成转交，只是不通知）
            Long receiver = biz.collegeAdminUserId(toOrgId);
            if (receiver != null) {
                Map<String, Object> msg = new LinkedHashMap<>();
                msg.put("msg_no", NoGen.of("M"));
                msg.put("receiver_id", receiver);
                msg.put("msg_type", 1);
                msg.put("title", "跨院核查待办：违纪报告 #" + reportId);
                msg.put("content", "有一起违纪案件转给你院核查，原因：" + why + "。请到「纪律停赛与申诉」页填写核查意见。");
                msg.put("send_time", stamp);
                crud.create("d37_message", msg);
            }
        } else if (AuthContext.is("COLLEGE")) {
            Perm.require("disc.check");
            if (status != 1) throw new BizException("核查被拦下：该案件当前不在待核查状态");
            long myOrg = AuthContext.collegeScope();
            long target = r.get("transfer_to_org") == null ? 0 : lng(r.get("transfer_to_org"), 0);
            if (myOrg == 0 || target != myOrg)
                throw new BizException("核查被拦下：这件案件是转给其他学院的，你没有核查权限");
            String text = opinion == null ? "" : opinion.trim();
            if (text.length() < 4) throw new BizException("核查意见请写得具体些（至少 4 个字）");
            patch.put("transfer_status", 2);
            patch.put("check_opinion", text);
            patch.put("check_time", stamp);
            patch.put("handle_status", 4); // 4=核查完成，待学校结案
        } else {
            throw new BizException("只有学校端能发起跨院转交、学院端能填写核查意见");
        }
        return crud.updateBusiness("d26_discipline_report", reportId, patch);
    }

    /** 违纪案件列表（含转交信息），学校看全部、学院看本院上报或转给本院核查的 */
    public List<Map<String, Object>> disciplineReports() {
        return biz.disciplineReportDetail(AuthContext.collegeScope());
    }

    /**
     * 学校结案：核查完成(4)后必须给出处理决定（警告/停赛/扣分/取消资格等）才能结案(5)，
     * 案件走到终态；不新增表，决定/时间/经办人落在 d26 补充列。
     */
    @Transactional
    public Map<String, Object> closeCase(long reportId, String result) {
        Perm.require("disc.transfer");
        Map<String, Object> r = crud.get("d26_discipline_report", reportId);
        if (r == null) throw new BizException("结案失败：违纪案件不存在");
        int handle = r.get("handle_status") == null ? 0 : ((Number) r.get("handle_status")).intValue();
        if (handle == 5) throw new BizException("该案件已结案，不能重复结案");
        if (handle != 4)
            throw new BizException("结案被拦下：案件尚未完成学院核查（当前状态 " + handle
                    + "），须先完成核查再结案");
        String decision = result == null ? "" : result.trim();
        if (decision.length() < 4)
            throw new BizException("结案被拦下：必须填写处理决定（不少于 4 个字），如警告 / 停赛 1 场 / 扣分");
        long by = AuthContext.userId() == null ? 1L : AuthContext.userId();
        if (flow.closeCase(reportId, decision, by) == 0)
            throw new BizException("结案失败：数据已被他人处理，请刷新后重试");

        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("msg_no", NoGen.of("DC"));
        msg.put("receiver_id", r.get("reporter_id"));
        msg.put("msg_type", 5);
        msg.put("title", "违纪案件已结案：#" + reportId);
        msg.put("content", "违纪案件「" + str(r.get("report_no")) + "」已由学校结案，处理决定：" + decision);
        msg.put("read_status", 0);
        msg.put("send_time", java.time.LocalDateTime.now().withNano(0).toString().replace("T", " "));
        crud.create("d37_message", msg);
        return crud.get("d26_discipline_report", reportId);
    }

    /**
     * 申诉处理进度（图 1-21）：把提交 → 受理 → 裁定拼成可读时间线，让流程看得见。
     * 48 小时申诉时限与公示期都是硬规则，不提供延长入口；这里只展示时限与当前节点。
     */
    public List<Map<String, Object>> appealTimeline() {
        List<Map<String, Object>> rows = biz.appealTimeline(AuthContext.collegeScope(), AuthContext.userScope());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> a : rows) {
            Map<String, Object> item = new LinkedHashMap<>(a);
            int status = a.get("appeal_status") == null ? 0 : ((Number) a.get("appeal_status")).intValue();
            item.put("status_text", status >= 2 ? "已裁定" : status == 1 ? "已受理" : "待受理");
            List<Map<String, Object>> steps = new ArrayList<>();
            steps.add(step("已提交申诉", str(a.get("submit_time")), "申请人已提交，进入 48 小时受理窗口", "done"));
            if (a.get("accept_time") != null)
                steps.add(step("学校已受理", str(a.get("accept_time")), "受理后由学校组织复核", "done"));
            else if (status >= 1)
                steps.add(step("学校已受理", null, "学校正在复核", "doing"));
            if (a.get("verdict_time") != null) {
                String v = str(a.get("verdict_type"));
                String detail = "裁定结论：" + v + (a.get("changed") != null && ((Number) a.get("changed")).intValue() == 1
                        ? "（已回退成绩）" : "");
                steps.add(step("裁定已作出：" + v, str(a.get("verdict_time")), detail + "；裁定人：" + str(a.get("reviewer_name")), "done"));
            } else {
                steps.add(step("等待裁定", null, "裁定后结果会同步到成绩与停赛记录", "todo"));
            }
            item.put("steps", steps);
            item.put("deadline_hint", "申诉须在" + str(a.get("base_type")) + "后 48 小时内提交，截止 "
                    + str(a.get("deadline_time")) + "；时限不可延长");
            out.add(item);
        }
        return out;
    }
    private static Map<String, Object> step(String title, String time, String desc, String state) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("title", title); s.put("time", time); s.put("desc", desc); s.put("state", state);
        return s;
    }

    static String str(Object o) { return o == null ? "" : String.valueOf(o); }
    static long lng(Object o, long def) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return def; } }
    static int intOf(Object o, int def) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }
}

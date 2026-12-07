package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.*;
import com.campus.football.util.AuthContext;
import com.campus.football.util.NoGen;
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
            // 改判回退走 ScoreService.rollback：自动逐级流转 + 乐观锁 + 消息留痕，
            // 不再用 flow.rollbackScore 跳级绕过六态校验
            Map<String, Object> sc = flow.scoreByMatch(matchId);
            if (sc != null) {
                try {
                    scoreService.rollback(((Number) sc.get("id")).longValue(),
                            "申诉改判：" + (text == null ? "" : text));
                } catch (BizException ignore) {
                    // 成绩状态不满足回退条件（如已归档冻结）时，裁定仍成立，仅不回退成绩
                }
            }
            Map<String, Object> patch = new LinkedHashMap<>();
            patch.put("score_rollback_flag", 1);
            crud.update("d25_verdict", ((Number) saved.get("id")).longValue(), patch);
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

    static long lng(Object o, long def) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return def; } }
    static int intOf(Object o, int def) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }
}

package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.BizMapper;
import com.campus.football.mapper.MatchOpsMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.Dict;
import com.campus.football.util.NoGen;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 裁判端执裁管理服务（P16—P18）：
 * 赛前核对（图 1-30 / 场景 CJ-004）、比赛事件（图 1-31）、异常上报（图 1-32）、
 * 记录单三签报送（图 1-33）、执裁档案（图 1-34）、任务确认与变更（图 1-29）。
 */
@Service
public class MatchOpsService {
    private final MatchOpsMapper ops;
    private final CrudService crud;
    private final BizMapper biz;
    public MatchOpsService(MatchOpsMapper ops, CrudService crud, BizMapper biz) {
        this.ops = ops; this.crud = crud; this.biz = biz;
    }

    /** 合法的事件类型：进球类与流程类写 d18；红黄牌仍走 d19（触发停赛结算） */
    private static final List<String> EVENT_TYPES = Arrays.asList(
            "进球", "点球", "乌龙球", "助攻", "换人", "补时", "异常");

    /** 图 1-32 异常事件分类 */
    private static final List<String> ABNORMAL_TYPES = Arrays.asList(
            "场外人员闯入", "天气中断", "球队罢赛", "设施故障", "其他突发");

    private static long me() { Long id = AuthContext.userId(); return id == null ? -1L : id; }

    /** 登录账号对应的裁判档案编号（d07_referee.id）：d16/d19 存的都是裁判编号，不是账号编号 */
    private long myRefereeId() {
        Long rid = biz.refereeIdOf(me());
        if (rid == null) throw new BizException("当前账号尚未登记裁判档案（d07_referee），无法执行执裁操作");
        return rid;
    }

    /** 裁判端数据范围：只能处理本人被指派的比赛；学校端不受限 */
    private void assertMyMatch(long matchId) {
        if (!AuthContext.is("REFEREE")) return;
        if (biz.countMyAssign(matchId, myRefereeId()) == 0)
            throw new BizException("操作被拦下：比赛#" + matchId + " 没有指派给你，裁判只能处理本人被指派的比赛");
    }

    /* ================= 赛前核对 ================= */

    public Map<String, Object> precheck(long matchId) {
        assertMyMatch(matchId);
        Map<String, Object> m = ops.matchInfo(matchId);
        if (m == null) throw new BizException("比赛不存在");
        long eventId = ((Number) m.get("event_id")).longValue();
        long homeId = ((Number) m.get("home_team_id")).longValue();
        long awayId = ((Number) m.get("away_team_id")).longValue();

        List<Map<String, Object>> home = ops.rosterOf(homeId, eventId);
        List<Map<String, Object>> away = ops.rosterOf(awayId, eventId);
        List<Map<String, Object>> sus = ops.activeSuspensions(eventId);

        Map<Long, String> susMap = new LinkedHashMap<>();
        for (Map<String, Object> s : sus)
            susMap.put(((Number) s.get("player_id")).longValue(),
                    String.valueOf(s.get("source_card")) + " · 停 " + s.get("suspend_rounds") + " 场");

        List<Map<String, Object>> conflicts = new ArrayList<>();
        for (Map<String, Object> r : home) collectConflict(conflicts, r, susMap, String.valueOf(m.get("home_name")));
        for (Map<String, Object> r : away) collectConflict(conflicts, r, susMap, String.valueOf(m.get("away_name")));

        int st = ((Number) m.getOrDefault("match_status", 1)).intValue();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("match", m);
        res.put("home_roster", home);
        res.put("away_roster", away);
        res.put("suspensions", sus);
        res.put("conflicts", conflicts);
        res.put("match_status", st);
        res.put("event_id", eventId);
        res.put("can_start", st == 1 && conflicts.isEmpty());
        res.put("tip", conflicts.isEmpty()
                ? "双方名单未命中停赛名单，核对无误后可开赛"
                : "检出 " + conflicts.size() + " 名停赛球员仍在名单中，须先替换才能开赛");
        return res;
    }

    private void collectConflict(List<Map<String, Object>> out, Map<String, Object> r,
                                 Map<Long, String> susMap, String teamName) {
        long uid = ((Number) r.get("user_id")).longValue();
        if (susMap.containsKey(uid)) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("user_id", uid);
            c.put("player_name", r.get("player_name"));
            c.put("jersey_no", r.get("jersey_no"));
            c.put("team_name", teamName);
            c.put("reason", susMap.get(uid));
            out.add(c);
        }
    }

    /** 确认可以开赛：待开赛(1) → 进行中(2)；有停赛冲突或未指派裁判一律拦下 */
    @Transactional
    public Map<String, Object> confirmStart(long matchId) {
        Map<String, Object> pre = precheck(matchId);
        Object evId = pre.get("event_id");
        if (evId != null) crud.assertEventOpen(((Number) evId).longValue());
        int st = (int) pre.get("match_status");
        if (st != 1)
            throw new BizException("开赛被拦下：当前比赛状态不是「待开赛」（当前值 " + st + "），不能重复开赛");
        List<?> conflicts = (List<?>) pre.get("conflicts");
        if (!conflicts.isEmpty())
            throw new BizException("开赛被拦下：有 " + conflicts.size()
                    + " 名停赛球员仍在出场名单中，须先替换；停赛未执行完毕的球员不得上场");
        if (ops.setMatchStatus(matchId, 2, 1) == 0)
            throw new BizException("开赛失败：比赛状态已被他人更新，请刷新后重试");
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("match_id", matchId);
        res.put("match_status", 2);
        res.put("tip", "赛前核对通过，比赛已置为「进行中」，可开始录入赛况");
        return res;
    }

    /* ================= 比赛事件 ================= */

    public List<Map<String, Object>> events(long matchId) {
        List<Map<String, Object>> list = ops.events(matchId);
        for (Map<String, Object> e : list) {
            e.put("event_type_code", e.get("event_type"));
            e.put("event_type", Dict.labelOf(Dict.EVENT_TYPE, e.get("event_type")));
        }
        return list;
    }

    @Transactional
    public Map<String, Object> addEvent(long matchId, int minute, String type, long playerId, long teamId) {
        assertMyMatch(matchId);
        Map<String, Object> m = ops.matchInfo(matchId);
        if (m == null) throw new BizException("比赛不存在");
        int st = ((Number) m.getOrDefault("match_status", 1)).intValue();
        if (st != 2) throw new BizException("事件录入被拦下：只有「进行中」的比赛才能录入事件（当前状态 " + st + "）");
        if (minute < 0 || minute > 120) throw new BizException("事件录入被拦下：比赛时间须在 0—120 分钟之间");
        if (!EVENT_TYPES.contains(type))
            throw new BizException("事件录入被拦下：事件类型只能是 " + String.join(" / ", EVENT_TYPES));
        // d18.event_type 是 TINYINT，入库前转码（1 进球 / 2 点球 / 3 乌龙球 / 4 助攻 / 5 换人 / 6 补时 / 7 异常）
        int typeCode = Dict.EVENT_TYPE.get(type);

        if (playerId > 0 && !"补时".equals(type)) {
            long eventId = ((Number) m.get("event_id")).longValue();
            long homeId = ((Number) m.get("home_team_id")).longValue();
            long awayId = ((Number) m.get("away_team_id")).longValue();
            boolean inHome = ops.rosterOf(homeId, eventId).stream()
                    .anyMatch(r -> ((Number) r.get("user_id")).longValue() == playerId);
            boolean inAway = ops.rosterOf(awayId, eventId).stream()
                    .anyMatch(r -> ((Number) r.get("user_id")).longValue() == playerId);
            if (!inHome && !inAway)
                throw new BizException("事件录入被拦下：该球员不在本场双方出场名单中，请先核实换人记录");
        }

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("matchId", matchId);
        row.put("minute", minute);
        row.put("eventType", typeCode);
        row.put("playerId", playerId > 0 ? playerId : null);
        row.put("teamId", teamId > 0 ? teamId : null);
        ops.insertEvent(row);
        // 主键回填在 Map 参数上不可靠，直接按本场事件取最大 id 即为刚插入的这条
        return events(matchId).stream()
                .max(Comparator.comparingLong(e -> ((Number) e.get("id")).longValue()))
                .orElse(row);
    }

    /** 异常事件上报（图 1-32）：写 d18 事件流水（event_type=7），并在 d37 通知学校端裁定 */
    @Transactional
    public Map<String, Object> abnormal(long matchId, String type, String desc, boolean abort) {
        assertMyMatch(matchId);
        Map<String, Object> m = ops.matchInfo(matchId);
        if (m == null) throw new BizException("比赛不存在");
        if (type == null || type.trim().isEmpty())
            throw new BizException("请选择异常类型（" + String.join(" / ", ABNORMAL_TYPES) + "）");
        if (!ABNORMAL_TYPES.contains(type.trim()))
            throw new BizException("异常上报被拦下：异常类型只能是 " + String.join(" / ", ABNORMAL_TYPES));
        String reason = desc == null ? "" : desc.trim();
        if (reason.length() < 4)
            throw new BizException("异常上报被拦下：异常说明不少于 4 个字，须写清时间、位置与经过");

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("matchId", matchId);
        row.put("minute", 0);
        row.put("eventType", Dict.EVENT_TYPE.get("异常"));
        row.put("playerId", null);
        row.put("teamId", null);
        ops.insertEvent(row);
        if (abort) ops.setMatchStatus(matchId, 4, 2);

        // d18 无备注列，异常的类型与经过落到 d37_message，作为可追溯载体，不新增表
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("msg_no", NoGen.of("AB"));
        msg.put("sender_id", me());
        msg.put("receiver_id", null);
        msg.put("msg_type", 4);
        msg.put("title", "异常上报：比赛#" + matchId + " · " + type.trim());
        msg.put("content", "比赛#" + matchId + " 上报「" + type.trim() + "」：" + reason
                + (abort ? "。比赛已中止并挂起，待学校端裁定重赛 / 判负 / 维持比分。" : "。比赛继续进行。"));
        msg.put("read_status", 0);
        msg.put("send_time", LocalDateTime.now().withNano(0).toString().replace("T", " "));
        crud.create("d37_message", msg);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("match_id", matchId);
        res.put("event_type", type.trim());
        res.put("desc", reason);
        res.put("abort", abort);
        res.put("match_status", abort ? 4 : 2);
        res.put("tip", abort
                ? "比赛已中止并挂起（状态 4），已通知学校端裁定重赛 / 判负 / 维持比分；异常记录不可删除"
                : "异常已记录并通知学校端，比赛继续进行");
        return res;
    }

    /* ================= 记录单 ================= */

    public Map<String, Object> recordSheet(long matchId) {
        Map<String, Object> sheet = ops.recordSheet(matchId);
        Map<String, Object> m = ops.matchInfo(matchId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sheet", sheet);
        res.put("match", m);
        res.put("events", events(matchId));
        if (sheet != null) {
            boolean all = sheet.get("referee_sign_time") != null
                    && sheet.get("home_sign_time") != null
                    && sheet.get("away_sign_time") != null;
            res.put("all_signed", all);
            res.put("can_submit", all && ((Number) sheet.getOrDefault("check_status", 0)).intValue() == 0);
        }
        return res;
    }

    @Transactional
    public Map<String, Object> generateSheet(long matchId) {
        assertMyMatch(matchId);
        Map<String, Object> exist = ops.recordSheet(matchId);
        if (exist != null) return recordSheet(matchId);
        Map<String, Object> m = ops.matchInfo(matchId);
        if (m == null) throw new BizException("比赛不存在");

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("matchId", matchId);
        row.put("recorderId", me());
        row.put("homeCaptainId", null);
        row.put("awayCaptainId", null);
        ops.insertRecordSheet(row);
        return recordSheet(matchId);
    }

    @Transactional
    public Map<String, Object> signSheet(long recordId, String role) {
        Map<String, Object> sheet = ops.recordSheetById(recordId);
        if (sheet == null) throw new BizException("记录单不存在，请先生成");
        if (((Number) sheet.getOrDefault("locked", 0)).intValue() == 1)
            throw new BizException("签字被拦下：记录单已报送锁定，如需更正须走学校端回退流程");
        // 用记录单反查比赛，校验裁判只能签本人执裁的比赛
        assertMyMatch(((Number) sheet.get("match_id")).longValue());
        switch (role == null ? "" : role) {
            case "referee": ops.signReferee(recordId); break;
            case "home":    ops.signHome(recordId); break;
            case "away":    ops.signAway(recordId); break;
            default: throw new BizException("签字角色只能是 referee / home / away");
        }
        return ops.recordSheetById(recordId);
    }

    @Transactional
    public Map<String, Object> submitSheet(long recordId) {
        Map<String, Object> sheet = ops.recordSheetById(recordId);
        if (sheet == null) throw new BizException("记录单不存在，请先生成");
        assertMyMatch(((Number) sheet.get("match_id")).longValue());
        if (((Number) sheet.getOrDefault("locked", 0)).intValue() == 1)
            throw new BizException("报送被拦下：该记录单已报送，不可重复提交");
        boolean all = sheet.get("referee_sign_time") != null
                && sheet.get("home_sign_time") != null
                && sheet.get("away_sign_time") != null;
        if (!all)
            throw new BizException("报送被拦下：裁判与双方队长三方签字齐全后才能报送");
        ops.submitRecordSheet(recordId);
        return ops.recordSheetById(recordId);
    }

    /* ================= 执裁档案 ================= */

    public Map<String, Object> refereeStats(Long refereeId) {
        long rid;
        if (refereeId != null && refereeId > 0) rid = refereeId;          // 学校端按指定裁判查看
        else if (AuthContext.is("REFEREE")) rid = myRefereeId();          // 裁判端只看本人档案
        else throw new BizException("请指定要查看的裁判编号");
        int assigned = ops.assignedCount(rid);
        int recorded = ops.recordedMatchCount(rid);
        int total = ops.cardCount(rid);
        int yellow = ops.cardCountByType(rid, 1);
        int red = ops.cardCountByType(rid, 2);
        int overruled = ops.overruledCount(rid);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("referee_id", rid);
        res.put("referee_name", AuthContext.is("REFEREE") ? "本人" : "裁判 #" + rid);
        res.put("assigned_count", assigned);
        res.put("recorded_count", recorded);
        res.put("card_total", total);
        res.put("yellow_count", yellow);
        res.put("red_count", red);
        res.put("overruled_count", overruled);
        res.put("avg_card", recorded == 0 ? 0.0 : Math.round(total * 100.0 / recorded) / 100.0);
        res.put("overrule_rate", assigned == 0 ? 0.0 : Math.round(overruled * 10000.0 / assigned) / 100.0);
        res.put("time", LocalDateTime.now().withNano(0).toString().replace("T", " "));
        return res;
    }

    /* ================= 任务确认与变更 ================= */

    public List<Map<String, Object>> myTasks() { return ops.myTasks(myRefereeId()); }

    @Transactional
    public Map<String, Object> confirmTask(long id) {
        int n = ops.confirmTask(id, myRefereeId());
        if (n == 0) throw new BizException("任务确认失败：任务不存在或不属于当前裁判");
        return Map.of("id", id, "tip", "执裁任务已确认，将进入赛前提醒名单");
    }

    @Transactional
    public Map<String, Object> applyChange(long id, String reason) {
        if (reason == null || reason.trim().length() < 5)
            throw new BizException("变更申请被拦下：须说明具体原因（不少于 5 个字）");
        int n = ops.applyChange(id, myRefereeId(), reason.trim());
        if (n == 0) throw new BizException("变更申请失败：任务不存在或不属于当前裁判");
        return Map.of("id", id, "tip", "变更申请已提交，待学校端改派后生效");
    }
}

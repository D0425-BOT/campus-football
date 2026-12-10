package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.*;
import com.campus.football.util.AuthContext;
import com.campus.football.util.TimeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** 抽签编排 + 三条硬约束校验 + 冲突清零才可发布 + 裁判指派（同日不连执，无场次上限） */
@Service
public class ScheduleService {
    private final CrudService crud;
    private final BizMapper biz;
    private final FlowMapper flow;
    private final RuleService rule;
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public ScheduleService(CrudService crud, BizMapper biz, FlowMapper flow, RuleService rule) {
        this.crud = crud; this.biz = biz; this.flow = flow; this.rule = rule;
    }

    public List<Map<String, Object>> schedules(long eventId) { return biz.scheduleDetail(eventId); }
    public List<Map<String, Object>> assigns() { return flow.refereeAssignDetail(); }

    /** 同日不连续执裁的最小间隔（分钟）；确认截止为指派后 24 小时 */
    private static final int REF_GAP_MINUTES = 90;
    private static final int CONFIRM_HOURS = 24;

    /** 该赛事按赛制每场应派裁判人数（取自所属赛季规则表） */
    private int requiredReferees(long eventId) {
        try {
            Map<String, Object> ev = crud.get("d10_event", eventId);
            if (ev == null) return 0;
            return rule.refereesRequired(lng(ev.get("season_id")),
                    ((Number) ev.getOrDefault("event_type", 0)).intValue());
        } catch (Exception e) { return 0; }
    }

    /** 指派记录列表：补上中文状态、角色与来源批次，便于在列表里追溯 */
    public List<Map<String, Object>> assigns(long eventId) {
        List<Map<String, Object>> list = flow.refereeAssignDetailOfEvent(eventId);
        for (Map<String, Object> r : list) {
            r.put("batch_no", parseBatch(r.get("change_reason")));
            r.put("status_text", statusText(((Number) r.getOrDefault("assign_status", 0)).intValue()));
            r.put("role_text", roleText(((Number) r.getOrDefault("role_type", 0)).intValue()));
        }
        return list;
    }

    /** 一键指派工作台的「待指派事项」列表：赛程 + 应派/已派人数 + 风险提示 */
    public List<Map<String, Object>> assignPending(long eventId) {
        List<Map<String, Object>> list = flow.assignPending(eventId);
        int required = requiredReferees(eventId);
        for (Map<String, Object> r : list) {
            int already = (int) lng(r.get("assigned_count"));
            boolean assigned = required > 0 ? already >= required : r.get("assign_id") != null;
            r.put("required_count", required);
            r.put("assigned_count", already);
            r.put("assigned", assigned);
            r.put("pending", !assigned);
            r.put("batch_no", parseBatch(r.get("change_reason")));
            r.put("status_text", assigned
                    ? statusText(((Number) r.getOrDefault("assign_status", 0)).intValue()) : "待指派");
            List<String> blocked = new ArrayList<>();
            if (TimeUtil.toLocalDateTime(r.get("match_time")) == null)
                blocked.add("比赛时间为空，无法校验连执");
            if (((Number) r.getOrDefault("publish_status", 0)).intValue() == 0)
                blocked.add("赛程尚未发布，建议先发布再指派");
            r.put("blocked", blocked);
        }
        return list;
    }

    /**
     * 一键自动指派：按赛事赛制为「选中 / 筛选出的场次」配足裁判（十一人制 3 人、五人制 1 人）。
     * 已有裁判的场次只补缺口角色，不覆盖、不在同场复用同一人；单场失败不影响其它场次。
     */
    public Map<String, Object> assignAuto(long eventId, List<Long> matchIds) {
        if (eventId <= 0) throw new BizException("请先选择赛事");
        Map<String, Object> event;
        try { event = crud.get("d10_event", eventId); }
        catch (Exception e) { throw new BizException("赛事 #" + eventId + " 不存在，请重新选择"); }

        int eventType = ((Number) event.getOrDefault("event_type", 0)).intValue();
        int required = rule.refereesRequired(lng(event.get("season_id")), eventType);
        List<Integer> rolePlan = rule.refereeRoles(eventType);
        if (required <= 0 || rolePlan.isEmpty())
            throw new BizException("该赛事的赛制未配置应派裁判人数，请先在竞赛规程中补齐");

        // 当前规则来自该赛事所属赛季的 d09_rule；同日上限为空表示不限（基线 v2 已取消上限）
        Integer dailyLimit = null;
        try {
            Object v = rule.current(lng(event.get("season_id"))).get("referee_daily_limit");
            if (v instanceof Number n && n.intValue() > 0) dailyLimit = n.intValue();
        } catch (Exception ignored) { /* 规则缺失时按「不限」处理 */ }

        List<Map<String, Object>> all = flow.assignPending(eventId);
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> r : all) byId.put(lng(r.get("match_id")), r);

        List<String> warnings = new ArrayList<>();
        Set<Long> selected = new LinkedHashSet<>();
        if (matchIds == null || matchIds.isEmpty()) {
            for (Map<String, Object> r : all)
                if (Boolean.TRUE.equals(r.get("pending"))) selected.add(lng(r.get("match_id")));
        } else {
            int invalid = 0;
            for (Long id : matchIds) {
                if (id == null || !byId.containsKey(id)) { invalid++; continue; }
                selected.add(id);
            }
            if (invalid > 0) warnings.add("已忽略 " + invalid + " 条不属于当前赛事的场次");
        }
        if (selected.isEmpty()) {
            String prefix = warnings.isEmpty() ? "" : String.join("；", warnings) + "；";
            throw new BizException(prefix + "当前没有需要补派裁判的比赛：每场都已按赛制配足裁判，"
                    + "或所选场次不属于当前赛事 / 筛选结果为空");
        }

        List<Map<String, Object>> refs = crud.list("d07_referee", new LinkedHashMap<>(), null,
                Collections.emptyList(), "id asc", 200, 0);
        if (refs.isEmpty())
            throw new BizException("一键指派失败：裁判档案为空，请先在「赛季与基础数据 → 裁判档案」登记裁判");
        // 补上裁判姓名，供结果反馈展示
        for (Map<String, Object> r : refs) {
            String name = "";
            try {
                Map<String, Object> acc = crud.get("d01_account", lng(r.get("user_id")));
                name = String.valueOf(acc.getOrDefault("user_name", ""));
            } catch (Exception ignored) { /* 账号缺失时留空，不影响指派 */ }
            r.put("referee_name", name);
        }

        // 历史负载（含本批次之外所有已存在的指派）：用于同日上限校验与最终兜底排序
        Map<String, Integer> dayLoad = new HashMap<>();
        Map<Long, Integer> totalLoad = new HashMap<>();
        for (Map<String, Object> l : flow.refereeLoadByDay()) {
            long rid = lng(l.get("referee_id"));
            int cnt = ((Number) l.getOrDefault("cnt", 0)).intValue();
            dayLoad.merge(rid + "|" + String.valueOf(l.get("day_no")), cnt, Integer::sum);
            totalLoad.merge(rid, cnt, Integer::sum);
        }
        // 本批次负载：排序时优先参考，保证「这一次一键指派」在 4 名裁判之间尽量均匀，
        // 不会被历史累计场次把某位裁判长期压在队尾（历史负载只作为次要权重）。
        Map<String, Integer> batchDayLoad = new HashMap<>();
        Map<Long, Integer> batchTotalLoad = new HashMap<>();

        String batch = newBatch();
        List<Map<String, Object>> targets = new ArrayList<>();
        for (Long id : selected) targets.add(byId.get(id));
        targets.sort((a, b) -> {
            String ta = String.valueOf(a.get("match_time") == null ? "" : a.get("match_time"));
            String tb = String.valueOf(b.get("match_time") == null ? "" : b.get("match_time"));
            int c = ta.compareTo(tb);
            return c != 0 ? c : Long.compare(lng(a.get("match_id")), lng(b.get("match_id")));
        });

        List<Map<String, Object>> items = new ArrayList<>();
        int assigned = 0, skipped = 0, failed = 0;
        LocalDateTime now = LocalDateTime.now();
        String assignTime = now.format(F), deadline = now.plusHours(CONFIRM_HOURS).format(F);

        for (Map<String, Object> t : targets) {
            long matchId = lng(t.get("match_id"));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("match_id", matchId);
            item.put("match_no", t.get("match_no"));
            item.put("match_time", t.get("match_time"));

            item.put("required_count", required);
            int already = (int) lng(t.get("assigned_count"));
            int need = Math.max(0, required - already);
            if (need == 0) {
                skipped++;
                item.put("status", "skipped");
                item.put("assigned_count", already);
                item.put("referee_no", t.get("main_referee_no"));
                item.put("reason", "该场次裁判已配足 " + already + "/" + required + " 人，不重复指派");
                items.add(item);
                continue;
            }
            LocalDateTime mt = TimeUtil.toLocalDateTime(t.get("match_time"));
            if (mt == null) {
                failed++;
                item.put("status", "failed");
                item.put("assigned_count", already);
                item.put("reason", "失败：比赛时间为空或格式不正确，无法校验连执");
                items.add(item);
                continue;
            }
            String ts = TimeUtil.toDbString(mt);
            String day = mt.toLocalDate().toString();

            // 已有指派：同一场不再复用同一名裁判；按「角色计数缺口」补齐（十一人制 1主裁+2助理，五人制 1主裁）。
            // 关键：不能用 Set 存已有角色——两名助理会被压成一个，导致 11 人制永远补不到 3 人。
            List<Map<String, Object>> old = flow.assignRolesOf(matchId);
            Set<Long> usedRefs = new HashSet<>();
            Map<Integer, Integer> haveRoles = new HashMap<>();
            for (Map<String, Object> x : old) {
                usedRefs.add(lng(x.get("referee_id")));
                int r = ((Number) x.getOrDefault("role_type", 0)).intValue();
                haveRoles.merge(r, 1, Integer::sum);
            }
            Map<Integer, Integer> planRoles = new HashMap<>();
            for (Integer r : rolePlan) planRoles.merge(r, 1, Integer::sum);
            // 按 rolePlan 顺序展开缺口：先补主裁再补助理；每角色缺几个补几个
            List<Integer> todoRoles = new ArrayList<>();
            for (Integer r : rolePlan) {
                int gap = planRoles.get(r) - haveRoles.getOrDefault(r, 0);
                for (int i = 0; i < gap; i++) todoRoles.add(r);
            }
            // 超配兜底：已有非法角色导致缺口总数 > 人数缺口时，只补 need 个，避免超过赛制人数
            if (todoRoles.size() > need) todoRoles = new ArrayList<>(todoRoles.subList(0, need));
            if (todoRoles.isEmpty()) {
                skipped++;
                item.put("status", "skipped");
                item.put("assigned_count", already);
                item.put("reason", "现有裁判人数已够，但角色构成与赛制不符（如缺主裁、助理超配）；"
                        + "请先删除多余或错误的指派，再重新补派");
                items.add(item);
                continue;
            }

            // 候选排序：本批次当日 → 本批次累计 → 历史当日 → 历史累计 → id
            List<Map<String, Object>> pool = new ArrayList<>(refs);
            pool.sort((x, y) -> {
                long xid = lng(x.get("id")), yid = lng(y.get("id"));
                int c = Integer.compare(batchDayLoad.getOrDefault(xid + "|" + day, 0),
                        batchDayLoad.getOrDefault(yid + "|" + day, 0));
                if (c != 0) return c;
                c = Integer.compare(batchTotalLoad.getOrDefault(xid, 0), batchTotalLoad.getOrDefault(yid, 0));
                if (c != 0) return c;
                c = Integer.compare(dayLoad.getOrDefault(xid + "|" + day, 0),
                        dayLoad.getOrDefault(yid + "|" + day, 0));
                if (c != 0) return c;
                c = Integer.compare(totalLoad.getOrDefault(xid, 0), totalLoad.getOrDefault(yid, 0));
                if (c != 0) return c;
                return Long.compare(xid, yid);
            });

            int okCount = 0, badCount = 0;
            List<String> okNos = new ArrayList<>();
            List<String> problems = new ArrayList<>();
            for (Integer role : todoRoles) {
                Map<String, Object> chosen = null;
                String lastReason = "所有裁判都不满足当前规则";
                for (Map<String, Object> cand : pool) {
                    long rid = lng(cand.get("id"));
                    if (usedRefs.contains(rid)) { lastReason = "该裁判已在本场指派"; continue; }
                    // 冲突校验：同日两场间隔必须 ≥90 分钟（含本批次刚提交的前几场）
                    if (biz.refereeContinuous(rid, ts, matchId) > 0) {
                        lastReason = "同日连执间隔不足 " + REF_GAP_MINUTES + " 分钟"; continue;
                    }
                    if (dailyLimit != null && dayLoad.getOrDefault(rid + "|" + day, 0) >= dailyLimit) {
                        lastReason = "已达同日场次上限 " + dailyLimit + " 场"; continue;
                    }
                    chosen = cand; break;
                }
                if (chosen == null) { badCount++; problems.add("无可用裁判（" + lastReason + "）"); continue; }

                long rid = lng(chosen.get("id"));
                try {
                    Map<String, Object> d = new LinkedHashMap<>();
                    d.put("match_id", matchId);
                    d.put("referee_id", rid);
                    d.put("role_type", role);
                    d.put("assign_status", 0);   // 待裁判确认
                    d.put("assign_time", assignTime);
                    d.put("confirm_deadline", deadline);
                    d.put("change_reason", "一键自动指派｜批次 " + batch + "｜赛制需" + required
                            + "人｜同日连执≥" + REF_GAP_MINUTES + "分钟、按当前负载均衡");
                    Map<String, Object> created = crud.create("d16_referee_assign", d);
                    long assignId = lng(created.get("id"));
                    usedRefs.add(rid);
                    dayLoad.merge(rid + "|" + day, 1, Integer::sum);
                    totalLoad.merge(rid, 1, Integer::sum);
                    batchDayLoad.merge(rid + "|" + day, 1, Integer::sum);
                    batchTotalLoad.merge(rid, 1, Integer::sum);
                    boolean todo = createAssignTodo(chosen, assignId, batch, deadline);
                    okCount++;
                    okNos.add(chosen.get("referee_no") + "(" + (role == 1 ? "主裁" : "助理") + ")" + (todo ? "" : "[未生成待办]"));
                } catch (Exception e) {
                    badCount++;
                    problems.add("写入指派记录被拦下（" + brief(e.getMessage()) + "）");
                }
            }
            assigned += okCount;
            failed += badCount;
            item.put("assigned_count", already + okCount);
            item.put("referee_no", String.join("、", okNos));
            item.put("status", badCount == 0 ? "assigned" : (okCount > 0 ? "partial" : "failed"));
            item.put("reason", problems.isEmpty() ? "按赛制已配足裁判" : String.join("；", problems));
            items.add(item);
        }

        Map<String, Object> ruleInfo = new LinkedHashMap<>();
        ruleInfo.put("role", eventType == 1 ? "十一人制：1主裁 + 2助理" : "五人制：1主裁");
        ruleInfo.put("required", required);
        ruleInfo.put("gap_minutes", REF_GAP_MINUTES);
        ruleInfo.put("daily_limit", dailyLimit == null ? "不限" : dailyLimit);
        ruleInfo.put("confirm_hours", CONFIRM_HOURS);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("batch", batch);
        res.put("event_id", eventId);
        res.put("event_name", event.get("event_name"));
        res.put("total", items.size());
        res.put("assigned", assigned);
        res.put("skipped", skipped);
        res.put("failed", failed);
        res.put("rule", ruleInfo);
        res.put("items", items);
        res.put("warnings", warnings);
        res.put("msg", "一键指派完成：成功 " + assigned + " 人次，跳过 " + skipped + " 场，失败 "
                + failed + " 人次（批次 " + batch + "）");
        return res;
    }

    // ---------- 参赛队伍维护（抽签前置） ----------
    /** 列出该赛事已通过报名的队伍，标记是否已入组 */
    public List<Map<String, Object>> groupCandidates(long eventId) {
        assertEventOpen(eventId);
        return biz.groupCandidates(eventId);
    }

    /** 把队伍加入赛事分组：必须已通过报名审核、赛事未停用 */
    @Transactional
    public Map<String, Object> groupAdd(long eventId, String groupNo, long teamId) {
        assertEventOpen(eventId);
        if (teamId <= 0) throw new BizException("请选择要加入的队伍");
        if (biz.approvedTeamOfEvent(eventId, teamId) == 0)
            throw new BizException("该队伍尚未通过本赛事的报名审核，不能加入分组");
        String g = (groupNo == null || groupNo.isBlank()) ? "A" : groupNo.trim().toUpperCase();
        try { biz.addGroupTeam(eventId, g, teamId); }
        catch (Exception e) { throw new BizException("加入失败：该队伍已在分组中"); }
        return Map.of("msg", "已加入 " + g + " 组");
    }

    /** 把队伍移出赛事分组：已发布赛程的赛事不允许改动 */
    @Transactional
    public Map<String, Object> groupRemove(long eventId, long teamId) {
        assertEventOpen(eventId);
        if (flow.publishedSchedulesOf(eventId) > 0)
            throw new BizException("该赛事已有发布的赛程，不能再调整参赛队伍");
        biz.removeGroupTeam(eventId, teamId);
        return Map.of("msg", "已移出分组");
    }

    /** 赛事必须存在且未停用 */
    private void assertEventOpen(long eventId) {
        Map<String, Object> ev = crud.get("d10_event", eventId);
        if (ev == null) throw new BizException("赛事不存在，请先选择赛事");
        if (num(ev.get("status")) != 1)
            throw new BizException("该赛事已停用，不能再调整参赛队伍");
    }
    private static long num(Object o) {
        if (o == null) return 0;
        try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; }
    }

    /** 校验一条赛程是否满足三约束，返回冲突说明列表（空 = 通过） */
    public List<String> validate(long venueId, long homeId, long awayId, long refereeId,
                                 String matchTime, int slotMinutes, long selfId) {
        List<String> errors = new ArrayList<>();
        if (homeId == awayId) errors.add("主队与客队不能相同");
        LocalDateTime mt;
        try { mt = LocalDateTime.parse(normalize(matchTime), F); }
        catch (Exception e) { throw new BizException("开赛时间格式应为 yyyy-MM-dd HH:mm:ss"); }
        LocalDateTime st = mt, et = mt.plusMinutes(slotMinutes <= 0 ? 90 : slotMinutes);
        String start = st.format(F), end = et.format(F);

        // 约束 1：同一场地同一时段只排一场
        if (biz.venueConflict(venueId, start, end, selfId) > 0)
            errors.add("约束1冲突：同一场地同一时段已有一场比赛");

        // 约束 2：同一裁判同日不连续执裁两场（不设同日场次上限）
        if (refereeId > 0 && biz.refereeContinuous(refereeId, start, selfId) > 0)
            errors.add("约束2冲突：该裁判同日不连续执裁两场（间隔需 ≥90 分钟）");

        // 约束 3：同队两场间隔 ≥ 48 小时
        if (biz.teamIntervalConflict(homeId, awayId, start, rule.minIntervalHours(), selfId) > 0)
            errors.add("约束3冲突：同队两场间隔必须 ≥ " + rule.minIntervalHours() + " 小时");
        return errors;
    }

    /** 新增/修改赛程前的校验入口，冲突直接抛异常（前端能看到「违规被拦住」） */
    public void assertValid(long venueId, long homeId, long awayId, long refereeId,
                            String matchTime, int slotMinutes, long selfId) {
        List<String> errs = validate(venueId, homeId, awayId, refereeId, matchTime, slotMinutes, selfId);
        if (!errs.isEmpty()) throw new BizException("编排被拦下：\n· " + String.join("\n· ", errs));
    }

    /** 冲突校验：优先带入赛程表中该场地+对阵的已有时间；没有才推荐最早可用时间 */
    public Map<String, Object> suggestTime(long eventId, long venueId, long homeId, long awayId, String startDate) {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("event_id", eventId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> existing = (List<Map<String, Object>>)
                crud.list("d15_schedule", cond, null, Collections.emptyList(), "id asc", 500, 0);
        String target = pairKey(homeId, awayId);
        Map<String, Object> hit = null;
        for (Map<String, Object> s : existing) {
            long h = lng(s.get("home_team_id")), a = lng(s.get("away_team_id"));
            if (lng(s.get("venue_id")) == venueId && target.equals(pairKey(h, a))) {
                String t = normalize(String.valueOf(s.getOrDefault("match_time", "")));
                if (hit == null || t.compareTo(normalize(String.valueOf(hit.getOrDefault("match_time", "")))) < 0) hit = s;
            }
        }
        if (hit != null) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("match_time", normalize(String.valueOf(hit.getOrDefault("match_time", ""))));
            r.put("match_id", lng(hit.get("id")));
            r.put("match_no", String.valueOf(hit.getOrDefault("match_no", "")));
            r.put("msg", "已带入赛程表中该场次的开赛时间");
            return r;
        }

        LocalDateTime base;
        try { base = LocalDate.parse(startDate).atTime(14, 0); }
        catch (Exception e) { throw new BizException("起始日期格式应为 yyyy-MM-dd"); }
        LocalDateTime mt = base;
        for (int i = 0; i < 21; i++) {
            if (validate(venueId, homeId, awayId, 0, mt.format(F), 90, 0).isEmpty()) {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("match_time", mt.format(F));
                r.put("match_id", 0L);
                r.put("match_no", "");
                r.put("msg", "已填入最早可用开赛时间");
                return r;
            }
            mt = mt.plusDays(3);
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("match_time", "");
        r.put("match_id", 0L);
        r.put("match_no", "");
        r.put("msg", "未来 60 天内未找到可用时段，请调整场地/队伍或起始日期");
        return r;
    }

    /** 一键抽签编排：增量补排新队伍，单循环，自动错开 48 小时、同场地时段不重叠、裁判不连执 */
    @Transactional
    public Map<String, Object> draw(long eventId, long seasonId, String startDate) {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("event_id", eventId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> teams = (List<Map<String, Object>>)
                crud.list("d14_group", cond, null, Collections.emptyList(), "id asc", 100, 0)
                        .stream().map(m -> m).toList();
        if (teams.size() < 2)
            throw new BizException("抽签失败：该赛事目前只有 " + teams.size() + " 支队伍，至少需要 2 支才能编排。"
                    + "请先完成报名审核、名单报送，并把队伍加入该赛事分组后再抽签");
        List<Long> ids = new ArrayList<>();
        for (Map<String, Object> t : teams) ids.add(((Number) t.get("team_id")).longValue());

        // 已排过的对阵不再重复生成；场次编号接本赛事最大号，避免与已发布赛程撞唯一键。
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> existing = (List<Map<String, Object>>)
                crud.list("d15_schedule", cond, null, Collections.emptyList(), "id asc", 500, 0);
        Set<String> scheduledPairs = new HashSet<>();
        int nextSeq = 0, maxRound = 0;
        for (Map<String, Object> s : existing) {
            long h = lng(s.get("home_team_id")), a = lng(s.get("away_team_id"));
            if (h > 0 && a > 0) scheduledPairs.add(pairKey(h, a));
            String no = String.valueOf(s.getOrDefault("match_no", ""));
            int dash = no.lastIndexOf('-');
            if (dash >= 0 && dash < no.length() - 1) {
                try { nextSeq = Math.max(nextSeq, Integer.parseInt(no.substring(dash + 1))); }
                catch (NumberFormatException ignored) { }
            }
            maxRound = Math.max(maxRound, ((Number) s.getOrDefault("round_no", 0)).intValue());
        }
        int newRound = maxRound + 1;

        LocalDateTime base;
        try { base = LocalDate.parse(startDate).atTime(14, 0); }
        catch (Exception e) { throw new BizException("起始日期格式应为 yyyy-MM-dd"); }
        int created = 0;
        Map<String, Object> venueCond = new LinkedHashMap<>(); venueCond.put("status", 1);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> venues = crud.list("d06_venue", venueCond, null, Collections.emptyList(), "id asc", 50, 0);
        long venueId = venues.isEmpty() ? 1 : ((Number) venues.get(0).get("id")).longValue();

        outer:
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                if (scheduledPairs.contains(pairKey(ids.get(i), ids.get(j)))) continue;
                LocalDateTime mt = base.plusHours(((long) (created % 2)) * 3L);
                String ts = mt.format(F);
                // 若三约束不满足，顺延到下一个可用日期
                for (int retry = 0; retry < 20; retry++) {
                    List<String> errs = validate(venueId, ids.get(i), ids.get(j), 0, ts, 90, 0);
                    if (errs.isEmpty()) break;
                    mt = mt.plusDays(3);
                    ts = mt.format(F);
                }
                List<String> errs = validate(venueId, ids.get(i), ids.get(j), 0, ts, 90, 0);
                if (!errs.isEmpty()) continue;

                Map<String, Object> d = new LinkedHashMap<>();
                d.put("match_no", "M-" + eventId + "-" + (++nextSeq));
                d.put("season_id", seasonId);
                d.put("event_id", eventId);
                d.put("home_team_id", ids.get(i));
                d.put("away_team_id", ids.get(j));
                d.put("venue_id", venueId);
                d.put("match_time", ts);
                d.put("slot_start", ts);
                d.put("slot_end", mt.plusMinutes(90).format(F));
                d.put("round_no", newRound);
                d.put("match_status", 1);
                d.put("publish_status", 0);
                crud.create("d15_schedule", d);
                created++;
                scheduledPairs.add(pairKey(ids.get(i), ids.get(j)));
                if (created >= 40) break outer;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("created", created);
        res.put("msg", created == 0
                ? "没有需要补排的新对阵，赛程未改动"
                : "已补排 " + created + " 场新对阵，三条编排约束全部校验通过；已排过的对阵不再重复生成，新场次为草稿，确认后再发布");
        return res;
    }

    /** 对阵去重键：同一对队伍不分主客视为同一场 */
    private static String pairKey(long a, long b) {
        return Math.min(a, b) + "_" + Math.max(a, b);
    }

    /** 赛程发布：冲突清零才能发布 */
    @Transactional
    public Map<String, Object> publish(long eventId) {
        List<Map<String, Object>> drafts = flow.draftSchedules(eventId);
        if (drafts.isEmpty()) throw new BizException("没有待发布的赛程");
        List<String> problems = new ArrayList<>();
        if (biz.sameTeamConflict(eventId) > 0) problems.add("存在主客队相同的比赛");
        if (biz.venueOverlapCountByEvent(eventId) > 0) problems.add("存在同场地时段重叠");
        // 对每场草稿逐条跑三约束，冲突清零才能发布。
        // 场地/同队约束与裁判无关，传 refereeId=0 只跑一次；裁判连执改为本场全部裁判逐个校验，
        // 不再只校验主裁——助理裁判在库存/手工数据里可能绕过一键指派时的连执检查。
        for (Map<String, Object> d : drafts) {
            long matchId = ((Number) d.get("id")).longValue();
            long venueId = ((Number) d.getOrDefault("venue_id", 0)).longValue();
            long homeId = ((Number) d.getOrDefault("home_team_id", 0)).longValue();
            long awayId = ((Number) d.getOrDefault("away_team_id", 0)).longValue();
            String mt = String.valueOf(d.get("match_time"));
            List<String> errs = validate(venueId, homeId, awayId, 0, mt, 90, matchId);
            for (Map<String, Object> ra : flow.assignRolesOf(matchId)) {
                long rid = lng(ra.get("referee_id"));
                if (rid > 0 && biz.refereeContinuous(rid, normalize(mt), matchId) > 0)
                    errs.add("约束2冲突：" + roleText(((Number) ra.getOrDefault("role_type", 0)).intValue())
                            + "（裁判 #" + rid + "）同日不连续执裁两场（间隔需 ≥90 分钟）");
            }
            if (!errs.isEmpty()) problems.add("比赛#" + matchId + "：" + String.join("；", errs));
        }
        if (!problems.isEmpty()) throw new BizException("发布被拦下：冲突未清零\n· " + String.join("\n· ", problems));
        int n = flow.publishSchedules(eventId);
        return Map.of("published", n, "msg", "冲突已清零，" + n + " 场赛程发布成功");
    }

    /** 手动补派：按赛制人数上限 + 同场不重复 + 同日不连执校验 */
    @Transactional
    public Map<String, Object> assign(long matchId, long refereeId, int roleType) {
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        Map<String, Object> ev = crud.get("d10_event", lng(m.get("event_id")));
        int eventType = ((Number) ev.getOrDefault("event_type", 0)).intValue();
        int required = rule.refereesRequired(lng(ev.get("season_id")), eventType);
        List<Integer> rolePlan = rule.refereeRoles(eventType);
        List<Map<String, Object>> existing = flow.assignRolesOf(matchId);
        if (existing.size() >= required)
            throw new BizException("指派被拦下：该场次已按赛制配足 " + required + " 名裁判，不能再增加");
        if (!rolePlan.contains(roleType))
            throw new BizException("指派被拦下：该赛制只指派" + (eventType == 2 ? "1 名主裁" : "主裁与助理裁判"));
        // 角色配额：十一人制主裁仅 1 名、助理最多 2 名；只数总人数会放进「3 助理 0 主裁」
        int quota = 0, haveOfRole = 0;
        for (Integer r : rolePlan) if (r == roleType) quota++;
        for (Map<String, Object> x : existing) if (((Number) x.getOrDefault("role_type", 0)).intValue() == roleType) haveOfRole++;
        if (haveOfRole >= quota)
            throw new BizException("指派被拦下：" + roleText(roleType) + "名额已满（本赛制最多 "
                    + quota + " 名），请改派其他角色或先撤销原指派");
        for (Map<String, Object> x : existing) {
            if (lng(x.get("referee_id")) == refereeId)
                throw new BizException("指派被拦下：该裁判已在本场执裁名单中");
        }
        String ts = String.valueOf(m.get("match_time"));
        if (biz.refereeContinuous(refereeId, ts, matchId) > 0)
            throw new BizException("指派被拦下：该裁判同日不连续执裁两场（间隔需 ≥90 分钟）");
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("match_id", matchId);
        d.put("referee_id", refereeId);
        d.put("role_type", roleType);
        d.put("assign_status", 0);
        d.put("change_reason", "手动补派｜按赛制应派 " + required + " 人");
        return crud.create("d16_referee_assign", d);
    }

    /** 指派成功后给裁判账号生成一条「确认执裁任务」待办；失败只降级为提示，不影响指派本身 */
    private boolean createAssignTodo(Map<String, Object> referee, long assignId, String batch, String deadline) {
        long userId = lng(referee.get("user_id"));
        if (userId <= 0) return false;
        try {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("todo_no", "T" + batch + "-" + assignId);
            d.put("receiver_id", userId);
            d.put("biz_type", 1);
            d.put("biz_id", assignId);
            d.put("todo_status", 0);
            d.put("due_time", deadline);
            crud.create("d38_todo", d);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String newBatch() {
        return "A" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMddHHmmss"))
                + UUID.randomUUID().toString().replace("-", "").substring(0, 4);
    }

    private static String parseBatch(Object reason) {
        if (reason == null) return "";
        String s = String.valueOf(reason);
        int i = s.indexOf("批次 ");
        if (i < 0) return "";
        String rest = s.substring(i + 3);
        int end = rest.indexOf("｜");
        return (end < 0 ? rest : rest.substring(0, end)).trim();
    }

    private static String statusText(int s) {
        return s == 1 ? "已确认" : s == 2 ? "申请变更" : "待确认";
    }

    private static String roleText(int r) {
        return r == 1 ? "主裁" : r == 2 ? "助理裁判" : r == 3 ? "第四官员" : ("角色" + r);
    }

    private static String brief(String s) {
        if (s == null || s.isBlank()) return "请检查数据";
        String v = s.replaceAll("\\s+", " ").trim();
        return v.length() > 80 ? v.substring(0, 80) + "…" : v;
    }

    private static long lng(Object o) {
        if (o == null) return 0;
        if (o instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0; }
    }

    private static String normalize(String s) {
        if (s == null) return "";
        String v = s.trim().replace("T", " ");
        if (v.length() == 16) return v + ":00";
        if (v.length() == 10) return v + " 00:00:00";
        return v;
    }
}

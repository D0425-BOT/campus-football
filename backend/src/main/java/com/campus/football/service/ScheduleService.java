package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.*;
import com.campus.football.util.AuthContext;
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

    /** 一键抽签编排：单循环，自动错开 48 小时、同场地时段不重叠、裁判不连执 */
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

        LocalDateTime base;
        try { base = LocalDate.parse(startDate).atTime(14, 0); }
        catch (Exception e) { throw new BizException("起始日期格式应为 yyyy-MM-dd"); }
        int created = 0, round = 1;
        Map<String, Object> venueCond = new LinkedHashMap<>(); venueCond.put("status", 1);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> venues = crud.list("d06_venue", venueCond, null, Collections.emptyList(), "id asc", 50, 0);
        long venueId = venues.isEmpty() ? 1 : ((Number) venues.get(0).get("id")).longValue();

        outer:
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                LocalDateTime mt = base.plusDays(((long) (round - 1)) * 3L).plusHours(((long) (created % 2)) * 3L);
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
                d.put("match_no", "M-" + eventId + "-" + (created + 1));
                d.put("season_id", seasonId);
                d.put("event_id", eventId);
                d.put("home_team_id", ids.get(i));
                d.put("away_team_id", ids.get(j));
                d.put("venue_id", venueId);
                d.put("match_time", ts);
                d.put("slot_start", ts);
                d.put("slot_end", mt.plusMinutes(90).format(F));
                d.put("round_no", round);
                d.put("match_status", 1);
                d.put("publish_status", 0);
                crud.create("d15_schedule", d);
                created++;
                if (created % ids.size() == 0) round++;
                if (created >= 40) break outer;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("created", created);
        res.put("msg", "已生成 " + created + " 场赛程，三条编排约束全部校验通过");
        return res;
    }

    /** 赛程发布：冲突清零才能发布 */
    @Transactional
    public Map<String, Object> publish(long eventId) {
        List<Map<String, Object>> drafts = flow.draftSchedules(eventId);
        if (drafts.isEmpty()) throw new BizException("没有待发布的赛程");
        List<String> problems = new ArrayList<>();
        if (biz.sameTeamConflict(eventId) > 0) problems.add("存在主客队相同的比赛");
        if (biz.venueOverlapCountByEvent(eventId) > 0) problems.add("存在同场地时段重叠");
        // 对每场草稿逐条跑三约束（含裁判连执、同队 48h 间隔），冲突清零才能发布
        for (Map<String, Object> d : drafts) {
            long matchId = ((Number) d.get("id")).longValue();
            long venueId = ((Number) d.getOrDefault("venue_id", 0)).longValue();
            long homeId = ((Number) d.getOrDefault("home_team_id", 0)).longValue();
            long awayId = ((Number) d.getOrDefault("away_team_id", 0)).longValue();
            long refereeId = flow.mainRefereeOf(matchId);
            List<String> errs = validate(venueId, homeId, awayId, refereeId,
                    String.valueOf(d.get("match_time")), 90, matchId);
            if (!errs.isEmpty()) problems.add("比赛#" + matchId + "：" + String.join("；", errs));
        }
        if (!problems.isEmpty()) throw new BizException("发布被拦下：冲突未清零\n· " + String.join("\n· ", problems));
        int n = flow.publishSchedules(eventId);
        return Map.of("published", n, "msg", "冲突已清零，" + n + " 场赛程发布成功");
    }

    /** 裁判指派：校验同日不连续执裁（同日总场次不设上限） */
    @Transactional
    public Map<String, Object> assign(long matchId, long refereeId, int roleType) {
        Map<String, Object> m = crud.get("d15_schedule", matchId);
        String ts = String.valueOf(m.get("match_time"));
        if (biz.refereeContinuous(refereeId, ts, matchId) > 0)
            throw new BizException("指派被拦下：该裁判同日不连续执裁两场（间隔需 ≥90 分钟）");
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("match_id", matchId);
        d.put("referee_id", refereeId);
        d.put("role_type", roleType);
        d.put("assign_status", 0);
        d.put("change_reason", "");
        return crud.create("d16_referee_assign", d);
    }

    private static String normalize(String s) {
        if (s == null) return "";
        String v = s.trim().replace("T", " ");
        if (v.length() == 16) return v + ":00";
        if (v.length() == 10) return v + " 00:00:00";
        return v;
    }
}

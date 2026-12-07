package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.BizMapper;
import com.campus.football.mapper.CrudMapper;
import com.campus.football.mapper.FlowMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.NoGen;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 报名 → 学院资格初审 → 学校复核 → 名单报送（11–20 人硬校验）→ 名单锁定 */
@Service
public class RegistrationService {
    private final CrudService crud;
    private final FlowMapper flow;
    private final BizMapper biz;
    private final RuleService rule;
    public RegistrationService(CrudService crud, FlowMapper flow, BizMapper biz, RuleService rule) {
        this.crud = crud; this.flow = flow; this.biz = biz; this.rule = rule;
    }

    public List<Map<String, Object>> qualifications() {
        // 学院端只看本院、学生端只看本人，学校端看全部（需求 1-3 数据范围）
        return flow.qualificationDetail(com.campus.football.util.AuthContext.collegeScope(),
                                        com.campus.football.util.AuthContext.userScope());
    }
    public List<Map<String, Object>> registrations() {
        return flow.registrationDetail(com.campus.football.util.AuthContext.collegeScope());
    }
    public List<Map<String, Object>> roster(long teamId, long eventId) { return biz.rosterDetail(teamId, eventId); }

    /** 学院端只能操作本院队伍（collegeScope=0 表示学校端，跳过） */
    private void assertMyTeam(long teamId) {
        long scope = AuthContext.collegeScope();
        if (scope == 0) return;
        Long owner = biz.collegeIdOfTeam(teamId);
        if (owner == null) throw new BizException("操作被拦下：队伍 #" + teamId + " 不存在");
        if (owner.longValue() != scope)
            throw new BizException("操作被拦下：队伍 #" + teamId + " 属于其他学院，学院端只能办理本院队伍");
    }

    /** 学生提交参赛资格申请 */
    @Transactional
    public Map<String, Object> apply(Map<String, Object> body) {
        long seasonId = lng(body.get("season_id"), 0);
        if (seasonId <= 0) throw new BizException("资格申请被拦下：请选择赛季后再提交");
        long userId = AuthContext.userId() == null ? lng(body.get("user_id"), 5) : AuthContext.userId();
        long collegeId = AuthContext.orgId() == null ? lng(body.get("college_id"), 1) : AuthContext.orgId();
        // 学院编号必须由服务端归属决定，且必须在学院表中存在（防止前端伪造不存在的 college_id）
        if (biz.collegeExists(collegeId) == 0)
            throw new BizException("资格申请被拦下：所属学院无效，请重新选择");
        int physicalOk = intOf(body.get("physical_ok"), 1);
        int insuranceOk = intOf(body.get("insurance_ok"), 1);
        if (physicalOk != 1 || insuranceOk != 1)
            throw new BizException("资格申请被拦下：体检结论或保险有效期未通过，请补传 6 个月内材料");

        // 四端改进第 15 条：同一赛季同一学生只有一条申请；初审 / 复核退回后允许补材料重新提交
        Map<String, Object> old = biz.findQualification(seasonId, userId);
        if (old != null) {
            int first = ((Number) old.getOrDefault("review_status", 0)).intValue();
            int school = ((Number) old.getOrDefault("school_review_status", 0)).intValue();
            if (first != 2 && school != 2)
                throw new BizException("资格申请被拦下：本赛季申请已提交（学院初审或学校复核退回后才可重新提交）");
            Map<String, Object> patch = new LinkedHashMap<>();
            patch.put("college_id", collegeId);
            patch.put("physical_ok", physicalOk);
            patch.put("insurance_ok", insuranceOk);
            patch.put("review_status", 0);
            patch.put("school_review_status", 0);
            crud.update("d11_qualification", ((Number) old.get("id")).longValue(), patch);
            Map<String, Object> res = crud.get("d11_qualification", ((Number) old.get("id")).longValue());
            res.put("tip", "已重新提交，审核状态回到待初审；原申请编号保持不变");
            return res;
        }

        Map<String, Object> d = new LinkedHashMap<>();
        d.put("apply_no", NoGen.of("Q"));
        d.put("season_id", seasonId);
        d.put("user_id", userId);
        d.put("college_id", collegeId);
        d.put("physical_ok", physicalOk);
        d.put("insurance_ok", insuranceOk);
        d.put("review_status", 0);
        d.put("school_review_status", 0);
        return crud.create("d11_qualification", d);
    }

    /** 学院初审：只能审本院、未审过的，且不能越级 */
    @Transactional
    public void collegeReview(long id, int status) {
        if (status != 1 && status != 2) throw new BizException("审核结果只能是通过(1)或退回(2)");
        long collegeScope = AuthContext.collegeScope();
        int n = flow.collegeReview(id, status, collegeScope);
        if (n == 0) throw new BizException("初审失败：该申请已审核过，或不属于本学院，不能审核");
        if (status == 1) flow.finishTodo(1, id);
    }

    /** 学校复核：必须先在学院初审通过，体现两级审核 */
    @Transactional
    public void schoolReview(long id, int status) {
        Map<String, Object> q = crud.get("d11_qualification", id);
        int first = ((Number) q.getOrDefault("review_status", 0)).intValue();
        if (first != 1)
            throw new BizException("复核被拦下：学院初审尚未通过，不能越级复核（两级审核：学院初审 → 学校复核）");
        int n = flow.schoolReview(id, status, AuthContext.userId() == null ? 1L : AuthContext.userId());
        if (n == 0) throw new BizException("复核失败：该申请已复核过或状态不允许");
        flow.finishTodo(2, id);
    }

    /** 学院报送名单：人数必须 11–20，且两级资格已过 */
    @Transactional
    public Map<String, Object> submitRegistration(Map<String, Object> body) {
        long teamId = lng(body.get("team_id"), 0);
        long eventId = lng(body.get("event_id"), 0);
        long seasonId = lng(body.get("season_id"), 0);
        if (teamId <= 0 || eventId <= 0) throw new BizException("队伍与赛事不能为空");
        if (seasonId <= 0) throw new BizException("报送被拦下：请确认赛事所属赛季");
        assertMyTeam(teamId);
        crud.assertEventOpen(eventId);

        int count = biz.rosterCount(teamId, eventId);
        int min = rule.rosterMin(), max = rule.rosterMax();
        if (count < min || count > max)
            throw new BizException("名单报送被拦下：当前 " + count + " 人，规则要求 " + min + "–" + max
                    + " 人（基线 v2）。请先调整名单人数再报送");

        Map<String, Object> dup = new LinkedHashMap<>();
        dup.put("team_id", teamId); dup.put("event_id", eventId);
        long exists = crud.count("d12_registration", dup, null, Collections.emptyList());
        if (exists > 0) throw new BizException("该队伍在本赛事已报送过名单，不可重复报送");

        // 资格校验：名单里每个人都 must 通过本赛季两级资格审核（赛季通用口径）
        List<String> unqualified = biz.unqualifiedNamesOfRoster(teamId, eventId, seasonId);
        if (!unqualified.isEmpty())
            throw new BizException("名单报送被拦下：以下球员未通过本赛季资格审核，请先完成审核："
                    + String.join("、", unqualified));
        // 四端改进第 14 条兜底：报送时再查一次跨院球员，防止名单被其他途径改动后漏网
        Long teamCollege = biz.collegeIdOfTeam(teamId);
        if (teamCollege != null) {
            List<String> foreign = biz.foreignCollegeNamesOfRoster(teamId, eventId, teamCollege);
            if (!foreign.isEmpty())
                throw new BizException("名单报送被拦下：以下球员不属于本院，不能进入本院名单："
                        + String.join("、", foreign));
        }

        Map<String, Object> d = new LinkedHashMap<>();
        d.put("reg_no", NoGen.of("R"));
        d.put("season_id", seasonId);
        d.put("event_id", eventId);
        d.put("team_id", teamId);
        d.put("roster_count", count);
        d.put("approve_status", 0);
        d.put("college_review_status", 1);
        d.put("school_review_status", 0);
        d.put("locked", 0);
        return crud.create("d12_registration", d);
    }

    /** 学校审批名单：通过后锁定，人数再次校验（防名单被改动后绕过） */
    @Transactional
    public void approveRegistration(long id, int status) {
        Map<String, Object> r = crud.get("d12_registration", id);
        if (((Number) r.getOrDefault("locked", 0)).intValue() == 1)
            throw new BizException("名单已锁定，不能再修改审批结果");
        if (status == 1) {
            long teamId = ((Number) r.get("team_id")).longValue();
            long eventId = ((Number) r.get("event_id")).longValue();
            int count = biz.rosterCount(teamId, eventId);
            if (count < rule.rosterMin() || count > rule.rosterMax())
                throw new BizException("审批被拦下：名单人数 " + count + " 人，不满足 "
                        + rule.rosterMin() + "–" + rule.rosterMax() + " 人");
            flow.lockRoster(teamId, eventId);
            flow.registrationDecision(id, 1, 1);
        } else {
            flow.registrationDecision(id, 2, 0);
        }
        flow.finishTodo(3, id);
    }

    /** 往名单加人（超过 20 直接拦下） */
    @Transactional
    public Map<String, Object> addRosterPlayer(Map<String, Object> body) {
        long teamId = lng(body.get("team_id"), 0), eventId = lng(body.get("event_id"), 0);
        long userId = lng(body.get("user_id"), 0);
        long seasonId = lng(body.get("season_id"), 0);
        if (teamId <= 0 || eventId <= 0 || userId <= 0) throw new BizException("队伍、赛事、球员不能为空");
        if (seasonId <= 0) throw new BizException("添加被拦下：请确认赛事所属赛季");
        assertMyTeam(teamId);
        crud.assertEventOpen(eventId);
        int count = biz.rosterCount(teamId, eventId);
        if (count >= rule.rosterMax())
            throw new BizException("添加被拦下：名单已达上限 " + rule.rosterMax() + " 人（基线 v2）");
        Map<String, Object> dup = new LinkedHashMap<>();
        dup.put("team_id", teamId); dup.put("event_id", eventId); dup.put("user_id", userId);
        if (crud.count("d13_roster", dup, null, Collections.emptyList()) > 0)
            throw new BizException("该球员已在名单中，不能重复添加");
        if (biz.qualifiedOfSeason(seasonId, userId) == 0)
            throw new BizException("添加被拦下：该球员未通过本赛季资格审核（学院初审 + 学校复核），请先完成审核");
        // 四端改进第 14 条：学院只能把本院学生加入本院队伍名单
        Long teamCollege = biz.collegeIdOfTeam(teamId);
        Long userCollege = biz.collegeIdOfUser(userId);
        if (teamCollege != null && (userCollege == null || userCollege.longValue() != teamCollege.longValue()))
            throw new BizException("添加被拦下：只能添加本院学生，该球员不属于队伍 #" + teamId + " 所属学院");
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("team_id", teamId); d.put("event_id", eventId); d.put("user_id", userId);
        d.put("season_id", seasonId);
        d.put("jersey_no", String.valueOf(body.getOrDefault("jersey_no", count + 1)));
        d.put("position", String.valueOf(body.getOrDefault("position", "中场")));
        d.put("list_status", 1);
        d.put("college_review_status", 1);
        d.put("school_review_status", 0);
        d.put("locked", 0);
        return crud.create("d13_roster", d);
    }

    static long lng(Object o, long def) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return def; } }
    static int intOf(Object o, int def) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }
}

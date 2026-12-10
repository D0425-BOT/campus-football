package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.BizMapper;
import com.campus.football.mapper.CrudMapper;
import com.campus.football.mapper.FlowMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.NoGen;
import com.campus.football.util.Perm;
import com.campus.football.util.TimeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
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

    public List<Map<String, Object>> qualifications() { return qualifications(0, 0); }

    /**
     * 资格审核列表：赛季 + 学院是页面主动选择的过滤条件（0=全部），与数据范围是两回事。
     * 过滤条件只能让列表变少，绝不能因为传了别的学院而越过 collegeScope/teamScope。
     */
    public List<Map<String, Object>> qualifications(long filterSeasonId, long filterCollegeId) {
        // 学校端看全部；学院端看本院；学生端看本人；教练端只看本人执教队伍的申报球员。
        // 关键：collegeScope()/userScope() 对 COACH 都返回 0 哨兵，不能据此放行全量。
        // 更关键：教练若未绑定执教队伍，teamScope() 也是 0，SQL 里的「#{teamId}=0 OR ...」
        // 会放行全量（实测返回全部 37 条）。这里必须在进入 SQL 前拦下，直接返回空列表，
        // 绝不能把 0 哨兵透传下去——与 eligiblePlayers/myCoachTeam 的拒绝口径保持一致。
        if (AuthContext.is("COACH") && AuthContext.teamScope() <= 0)
            return Collections.emptyList();
        return flow.qualificationDetail(AuthContext.collegeScope(),
                                        AuthContext.userScope(),
                                        AuthContext.teamScope(),
                                        filterSeasonId, filterCollegeId);
    }
    /**
     * 报名页「我的参赛资格」状态汇总。
     *
     * 异常背景：资格审核列表按「本人 / 本院」范围返回全部历史申请（含上赛季两级通过的），
     * 而可选球员列表原来只按「当前赛事所属赛季」查 d11_qualification，查不到就一律标
     * 「未提交资格申请」——于是出现「审核状态已通过、报名界面却说未提交」的自相矛盾。
     * 这里统一口径：以当前赛事赛季为准，同时把历史赛季结果带出来，让前端准确提示
     * 「上赛季已通过 / 本赛季需重新申请」，而不是笼统误报未提交。
     */
    public Map<String, Object> qualificationStatus(long eventId) {
        long seasonId = seasonOfEvent(eventId, currentSeasonId());
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("season_id", seasonId);
        try {
            Map<String, Object> season = crud.get("d08_season", seasonId);
            res.put("season_name", season == null ? "" : String.valueOf(season.getOrDefault("season_name", "")));
        } catch (Exception ignored) { res.put("season_name", ""); }
        Long org = AuthContext.orgId();
        res.put("account_org_id", org);
        String collegeName = "";
        if (org != null) {
            try {
                Map<String, Object> college = crud.get("d04_college", org);
                if (college != null) collegeName = String.valueOf(college.getOrDefault("college_name", ""));
            } catch (Exception ignored) { /* 学院名称只用于展示，取不到不影响状态判定 */ }
        }
        res.put("college_name", collegeName);
        res.put("applicable", AuthContext.is("STUDENT"));
        if (!AuthContext.is("STUDENT")) return res;

        long uid = AuthContext.userId() == null ? 0 : AuthContext.userId();
        List<Map<String, Object>> all = uid > 0 ? qualificationRowsOf(uid) : Collections.emptyList();
        Map<String, Object> current = null, latest = null;
        for (Map<String, Object> q : all) {
            if (latest == null) latest = q;
            if (lng(q.get("season_id"), 0) == seasonId) { current = q; break; }
        }
        String status, statusText, hint;
        boolean canApply;
        if (current != null) {
            int first = intOf(current.get("review_status"), 0);
            int school = intOf(current.get("school_review_status"), 0);
            if (first == 1 && school == 1) {
                status = "passed"; statusText = "资格已通过";
                hint = "本赛季资格审核两级已通过，无需重复提交"; canApply = false;
            } else if (first == 2 || school == 2) {
                status = "returned"; statusText = "资格被退回";
                hint = "本赛季申请被退回，可修正后重新提交"; canApply = true;
            } else {
                status = "pending"; statusText = "资格审核中";
                hint = "本赛季申请已提交，等待学院初审 / 学校复核"; canApply = false;
            }
        } else if (latest != null) {
            int first = intOf(latest.get("review_status"), 0);
            int school = intOf(latest.get("school_review_status"), 0);
            long oldSeason = lng(latest.get("season_id"), 0);
            if (first == 1 && school == 1) {
                status = "history_passed"; statusText = "上赛季资格已通过";
                hint = "你此前赛季的资格审核已通过；资格按赛季重新计算，"
                        + "当前赛事属于新赛季，需重新提交本赛季申请";
            } else {
                status = "history_other"; statusText = "本赛季尚未提交";
                hint = "当前赛季还没有申请记录，请提交参赛资格申请";
            }
            canApply = true;
        } else {
            status = "none"; statusText = "未提交资格申请";
            hint = "当前赛季还没有提交过资格申请"; canApply = true;
        }
        res.put("status", status);
        res.put("status_text", statusText);
        res.put("hint", hint);
        res.put("can_apply", canApply);
        res.put("current", briefQual(current));
        res.put("latest", briefQual(latest));
        return res;
    }

    private List<Map<String, Object>> qualificationRowsOf(long userId) {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("user_id", userId);
        return crud.list("d11_qualification", cond, null, Collections.emptyList(), "id desc", 200, 0);
    }

    private static Map<String, Object> briefQual(Map<String, Object> q) {
        if (q == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("apply_no", q.get("apply_no"));
        m.put("season_id", q.get("season_id"));
        m.put("college_id", q.get("college_id"));
        m.put("review_status", q.get("review_status"));
        m.put("school_review_status", q.get("school_review_status"));
        return m;
    }

    public List<Map<String, Object>> registrations() {
        // 教练端按 teamScope() 只看本队；学院端按本院；学校端全量。
        // 同 qualifications()：教练未绑队伍时 teamScope()=0 会被 SQL 当成「不过滤」，
        // 导致报送记录全量泄露，必须在进入 SQL 前拦下。
        if (AuthContext.is("COACH") && AuthContext.teamScope() <= 0)
            return Collections.emptyList();
        return flow.registrationDetail(AuthContext.collegeScope(), AuthContext.teamScope());
    }
    public List<Map<String, Object>> roster(long teamId, long eventId) { return biz.rosterDetail(teamId, eventId); }

    /**
     * 报名页「添加球员」下拉的数据源。
     * 账号表按权限矩阵只有学校端可读（Perm.SCHOOL_ONLY_READ），不能让前端直接拉 /data/d01_account；
     * 这里在业务层按 AuthContext 的数据范围过滤：学院端只返回本院学生球员，学校端返回全部。
     * 只回传报名所需的最小字段（绝不回传 password_hash），并标注资格审核状态、标出本赛事已占用的球员，
     * 避免用户选到无效账号或撞「同一赛季只能代表一支队伍」的校验。
     */
    public List<Map<String, Object>> eligiblePlayers(long eventId) {
        if (!AuthContext.is("SCHOOL", "COLLEGE", "COACH"))
            throw new BizException(403, "无权查看可选球员列表");
        // 教练代报名：按本人执教队伍的所属学院取学生（不是教练自己的 org_id 口径，二者通常一致）
        long scope = AuthContext.collegeScope();
        if (AuthContext.is("COACH")) {
            long team = myCoachTeam();
            Long tc = team > 0 ? biz.collegeIdOfTeam(team) : null;
            if (tc == null) throw new BizException("当前教练账号没有绑定有效执教队伍，无法查看可选球员");
            scope = tc.longValue();
        }
        long seasonId = seasonOfEvent(eventId, 1);

        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("default_role", 5);                  // 5 = 学生球员
        if (scope > 0) cond.put("org_id", scope);     // 学院/教练只看本学院学生
        List<Map<String, Object>> accounts = crud.list("d01_account", cond, null,
                Collections.emptyList(), "id", 500, 0);

        // 资格状态按「当前赛事赛季优先、历史赛季回退」判定。
        // 教练端是重灾区：过去这里把全部资格记录读进内存，再按学院学生出下拉，
        // 于是同院别的队伍、甚至别的学院的审核状态都会出现在下拉文案里。
        // 现在教练端只读本队申报资格；被别的队申报过的学生只回一个通用提示，不回传审核细节。
        long coachTeam = AuthContext.is("COACH") ? myCoachTeam() : 0L;
        List<Map<String, Object>> allQuals = crud.list("d11_qualification", new LinkedHashMap<>(), null,
                Collections.emptyList(), "id desc", 2000, 0);
        Map<Long, Map<String, Object>> currentByUser = new HashMap<>(), latestByUser = new HashMap<>();
        Set<Long> otherTeamUsers = new HashSet<>();
        for (Map<String, Object> q : allQuals) {
            long uid = lng(q.get("user_id"), 0);
            if (uid <= 0) continue;
            long qTeam = lng(q.get("team_id"), 0);
            if (coachTeam > 0) {
                if (qTeam > 0 && qTeam != coachTeam) { otherTeamUsers.add(uid); continue; }
                if (qTeam == 0) continue; // 历史回填不到队伍的，教练端不展示其审核状态
            }
            latestByUser.putIfAbsent(uid, q);
            if (lng(q.get("season_id"), 0) == seasonId) currentByUser.putIfAbsent(uid, q);
        }

        // 本赛事已被任何队伍占用的球员：提前禁用，避免用户选完才被跨队/重复校验拦下
        Map<String, Object> rCond = new LinkedHashMap<>();
        rCond.put("event_id", eventId);
        List<Map<String, Object>> usedRows = crud.list("d13_roster", rCond, null,
                Collections.emptyList(), "id", 500, 0);
        Set<Long> used = new HashSet<>();
        for (Map<String, Object> r : usedRows)
            used.add(((Number) r.getOrDefault("user_id", 0)).longValue());

        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> a : accounts) {
            long uid = ((Number) a.getOrDefault("id", 0)).longValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", uid);
            row.put("account_no", a.get("account_no"));
            row.put("user_name", a.get("user_name"));
            row.put("org_id", a.get("org_id"));
            String qualStatus;
            if (coachTeam > 0 && otherTeamUsers.contains(uid)) {
                qualStatus = "已被其他队伍申报";
            } else {
                Map<String, Object> q = currentByUser.get(uid);
                if (q != null) {
                    qualStatus = qualText(q) + "（本赛季）";
                } else {
                    Map<String, Object> old = latestByUser.get(uid);
                    if (old == null) qualStatus = "未提交资格申请";
                    else qualStatus = qualText(old) + "（此前赛季，本赛季需重新申请）";
                }
            }
            row.put("qual_status", qualStatus);
            row.put("used", used.contains(uid));
            row.put("other_team", coachTeam > 0 && otherTeamUsers.contains(uid) ? 1 : 0);
            res.add(row);
        }
        return res;
    }

    /**
     * 数据范围校验：学校端全量；教练端只能操作本人执教队伍；学院端只能操作本院队伍。
     * 教练代报名后，team_id 一律以登录教练绑定的队伍为准（teamScope），不信任前端传值。
     */
    private void assertMyTeam(long teamId) {
        if (AuthContext.is("SCHOOL")) return;
        if (AuthContext.is("COACH")) {
            long mine = AuthContext.teamScope();
            if (mine <= 0) throw new BizException("操作被拦下：当前教练账号没有绑定执教队伍");
            if (mine != teamId)
                throw new BizException("操作被拦下：只能办理本人执教的队伍（#" + mine + "），不能代其他队伍报名");
            return;
        }
        long scope = AuthContext.collegeScope();
        if (scope == 0) return;
        Long owner = biz.collegeIdOfTeam(teamId);
        if (owner == null) throw new BizException("操作被拦下：队伍 #" + teamId + " 不存在");
        if (owner.longValue() != scope)
            throw new BizException("操作被拦下：队伍 #" + teamId + " 属于其他学院，学院端只能办理本院队伍");
    }

    /** 当前教练绑定的队伍；非教练返回 0 */
    private long myCoachTeam() {
        return AuthContext.is("COACH") ? AuthContext.teamScope() : 0L;
    }

    /** 学生提交参赛资格申请 */
    @Transactional
    public Map<String, Object> apply(Map<String, Object> body) {
        // 赛季口径与报名页一致：优先由当前赛事推导，其次沿用显式 season_id（兼容官方验证脚本），
        // 最后取当前启用赛季。原来写死 1，新赛季赛事下提交的申请永远挂在旧赛季，
        // 导致「审核已通过」与「未提交资格申请」两套状态永远对不上。
        long eventId = lng(body.get("event_id"), 0);
        long seasonId;
        if (eventId > 0) {
            seasonId = seasonOfEvent(eventId, lng(body.get("season_id"), currentSeasonId()));
        } else {
            long s = lng(body.get("season_id"), 0);
            seasonId = s > 0 ? s : currentSeasonId();
        }
        long userId;
        long qualTeamId = 0;   // 教练代报名时写入申报队伍，供教练端按本队隔离
        if (AuthContext.is("COACH")) {
            // 教练代报名：必须明确指定要代办的学生，且该学生属于本人执教队伍所属学院。
            // 教练本人账号不作为申请人——避免把自己（教练角色）写成参赛球员。
            qualTeamId = myCoachTeam();
            if (qualTeamId <= 0) throw new BizException("代报名被拦下：当前教练账号没有绑定执教队伍");
            userId = lng(body.get("user_id"), 0);
            if (userId <= 0) throw new BizException("代报名被拦下：请选择要代办资格申请的学生");
            long teamId = lng(body.get("team_id"), myCoachTeam());
            assertMyTeam(teamId > 0 ? teamId : myCoachTeam());
            Long teamCollege = biz.collegeIdOfTeam(teamId > 0 ? teamId : myCoachTeam());
            Long userCollege = biz.collegeIdOfUser(userId);
            if (teamCollege == null || userCollege == null || teamCollege.longValue() != userCollege.longValue())
                throw new BizException("代报名被拦下：该学生不属于你执教队伍所在学院，不能代办资格申请");
        } else {
            userId = AuthContext.userId() == null ? lng(body.get("user_id"), 5) : AuthContext.userId();
        }
        // 所属学院一律以「账号表真实归属」为准，绝不接受前端传入的 college_id。
        // 早期演示数据把 college_id 按 1..8 顺序写，学生账号却全部属于信息学院，
        // 于是「信息队球员02」的申请被显示成「经济管理学院」；退回后重新提交时
        // 旧实现复用原记录又不改 college_id，错误学院被永久固化。
        // 教练代报名时 org 必须取被代办学生账号的真实归属，不能用教练本人的 org_id
        Long org = AuthContext.is("COACH") ? null : AuthContext.orgId();
        if (org == null) {
            try {
                Map<String, Object> acct = crud.get("d01_account", userId);
                Object o = acct == null ? null : acct.get("org_id");
                if (o != null) org = ((Number) o).longValue();
            } catch (Exception ignored) { /* 下面统一给出明确提示 */ }
        }
        if (org == null || biz.collegeExists(org) == 0)
            throw new BizException("资格申请被拦下：当前账号未绑定有效所属学院，请联系学校端在「账号与身份」中维护");
        long collegeId = org;
        int physicalOk = intOf(body.get("physical_ok"), 1);
        int insuranceOk = intOf(body.get("insurance_ok"), 1);
        if (physicalOk != 1 || insuranceOk != 1)
            throw new BizException("资格申请被拦下：体检结论或保险有效期未通过，请补传 6 个月内材料");
        // d11_qualification 上有 (season_id, user_id) 唯一键：同一学生同一赛季只能有一条申请。
        // 先查重再落库，避免撞库后被笼统报成「编号重复，请换一个编号」（apply_no 由服务端生成，用户换不了）。
        Map<String, Object> dup = new LinkedHashMap<>();
        dup.put("season_id", seasonId);
        dup.put("user_id", userId);
        List<Map<String, Object>> existing = crud.list("d11_qualification", dup, null,
                Collections.emptyList(), "id desc", 1, 0);
        if (!existing.isEmpty()) {
            Map<String, Object> old = existing.get(0);
            int first = ((Number) old.getOrDefault("review_status", 0)).intValue();
            int school = ((Number) old.getOrDefault("school_review_status", 0)).intValue();
            String oldNo = String.valueOf(old.get("apply_no"));
            if (first != 2 && school != 2) {
                throw new BizException("资格申请被拦下：本赛季已提交过申请（编号 " + oldNo
                        + "，" + reviewStatusText(first, school)
                        + "），不可重复提交；若申请被退回，可在此重新提交");
            }
            // 初审或学校复核被退回：复用原记录重新提交（换发新编号、重置审核状态），
            // 不新增行，既不撞唯一键，也保留「被退回后重新申请」的业务闭环。
            Map<String, Object> patch = new LinkedHashMap<>();
            patch.put("apply_no", NoGen.of("Q"));
            patch.put("season_id", seasonId);      // 归一到当前赛事赛季
            if (qualTeamId > 0) patch.put("team_id", qualTeamId); // 教练退回重报时纠正为本队
            patch.put("college_id", collegeId);     // 顺带纠正历史申请里写错 / 串院的学院归属
            patch.put("physical_ok", physicalOk);
            patch.put("insurance_ok", insuranceOk);
            patch.put("review_status", 0);
            patch.put("school_review_status", 0);
            Map<String, Object> res = crud.update("d11_qualification",
                    ((Number) old.get("id")).longValue(), patch);
            res.put("tip", "原申请（编号 " + oldNo + "）已被退回，已重新提交，等待学院初审");
            return res;
        }

        Map<String, Object> d = new LinkedHashMap<>();
        d.put("apply_no", NoGen.of("Q"));
        d.put("season_id", seasonId);
        if (qualTeamId > 0) d.put("team_id", qualTeamId);
        d.put("user_id", userId);
        d.put("college_id", collegeId);
        d.put("physical_ok", physicalOk);
        d.put("insurance_ok", insuranceOk);
        d.put("review_status", 0);
        d.put("school_review_status", 0);
        return crud.create("d11_qualification", d);
    }

    /** 资格申请状态文案：重复提交时给出准确、可操作的提示 */
    private static String reviewStatusText(int first, int school) {
        if (first == 0) return "等待学院初审";
        if (first == 2) return "学院初审退回";
        if (school == 2) return "学校复核退回";
        if (school == 0) return "学院初审通过，等待学校复核";
        return "两级审核已通过";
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

    /**
     * 学校批量复核：逐条套用与单条复核相同的门槛（学院初审通过、尚未复核），
     * 跳过条不影响其它条；每条成功都办结对应的学校复核待办。
     */
    @Transactional
    public Map<String, Object> schoolReviewBatch(Collection<?> ids, int status) {
        if (status != 1 && status != 2) throw new BizException("复核结果只能是通过(1)或退回(2)");
        Set<Long> unique = new LinkedHashSet<>();
        for (Object o : ids == null ? Collections.emptyList() : ids) {
            long id;
            try { id = Long.parseLong(String.valueOf(o)); } catch (Exception e) { continue; }
            if (id > 0) unique.add(id);
        }
        if (unique.isEmpty()) throw new BizException("请先勾选要复核的资格申请");
        long by = AuthContext.userId() == null ? 1L : AuthContext.userId();
        List<Map<String, Object>> items = new ArrayList<>();
        int success = 0, skipped = 0, failed = 0;
        for (long id : unique) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", id);
            try {
                Map<String, Object> q = crud.get("d11_qualification", id);
                item.put("apply_no", q.get("apply_no"));
                int first = ((Number) q.getOrDefault("review_status", 0)).intValue();
                int school = ((Number) q.getOrDefault("school_review_status", 0)).intValue();
                if (first != 1) {
                    skipped++;
                    item.put("status", "skipped");
                    item.put("reason", "学院初审未通过，跳过");
                } else if (school != 0) {
                    skipped++;
                    item.put("status", "skipped");
                    item.put("reason", "已经复核过，跳过");
                } else {
                    int n = flow.schoolReview(id, status, by);
                    if (n == 0) {
                        skipped++;
                        item.put("status", "skipped");
                        item.put("reason", "状态已变化，跳过");
                    } else {
                        flow.finishTodo(2, id);
                        success++;
                        item.put("status", "success");
                        item.put("reason", "");
                    }
                }
            } catch (BizException e) {
                failed++;
                item.put("status", "failed");
                item.put("reason", e.getMessage());
            } catch (Exception e) {
                failed++;
                item.put("status", "failed");
                item.put("reason", "复核失败：" + String.valueOf(e.getMessage()).substring(0,
                        Math.min(80, String.valueOf(e.getMessage()).length())));
            }
            items.add(item);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("total", unique.size());
        res.put("success", success);
        res.put("skipped", skipped);
        res.put("failed", failed);
        res.put("items", items);
        res.put("msg", "批量复核完成：成功 " + success + " 条，跳过 " + skipped
                + " 条，失败 " + failed + " 条");
        return res;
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
        assertRegistrationOpen(eventId);

        int count = biz.rosterCount(teamId, eventId);
        int min = rule.rosterMin(), max = rule.rosterMax();
        if (count < min || count > max)
            throw new BizException("名单报送被拦下：当前 " + count + " 人，规则要求 " + min + "–" + max
                    + " 人（基线 v2）。请先调整名单人数再报送");

        // 已报送过：仅学校退回（approve_status=2）允许原地重报；审批通过/待审/已锁定一律拦下。
        // 这里先锁行做状态判定，具体重报送资格校验之后再执行，避免绕过两级资格/跨院校验。
        Map<String, Object> old = biz.registrationLockForUpdate(teamId, eventId);
        if (old != null) {
            int approve = intOf(old.get("approve_status"), 0);
            int locked = intOf(old.get("locked"), 0);
            if (locked == 1 || approve == 1)
                throw new BizException("名单已通过学校审批并锁定，不能再报送；如需调整请联系学校退回名单");
            if (approve != 2)
                throw new BizException("该队伍在本赛事已报送过名单，正在等待审批，不可重复报送");
        }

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

        // 学校退回后的重报：原地更新原报送记录，重新走学校审批，并恢复审批待办。
        if (old != null) {
            long oldId = lng(old.get("id"), 0);
            flow.resubmitRegistration(oldId, count);
            flow.unlockRoster(teamId, eventId);
            flow.reopenRegistrationTodo(oldId);
            Map<String, Object> res = new LinkedHashMap<>(old);
            res.put("id", oldId);
            res.put("roster_count", count);
            res.put("approve_status", 0);
            res.put("school_review_status", 0);
            res.put("locked", 0);
            res.put("tip", "名单已重新报送，等待学校审批");
            return res;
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

    /**
     * 学校审批名单。现实口径：报名截止才是硬闸，审批通过只是流程节点。
     * 截止前学校可随时撤回审批（即使已锁定）退回学院改名单；截止后名单冻结，通过/退回都不许再动。
     */
    @Transactional
    public void approveRegistration(long id, int status) {
        Map<String, Object> r = crud.get("d12_registration", id);
        if (r == null) throw new BizException("审批失败：报送记录不存在");
        long teamId = lng(r.get("team_id"), 0);
        long eventId = lng(r.get("event_id"), 0);
        int curApprove = intOf(r.get("approve_status"), 0);
        // 报名截止后名单冻结：既不新通过，也不撤回退回
        LocalDateTime deadline = TimeUtil.toLocalDateTime(biz.eventRegDeadline(eventId));
        if (deadline != null && LocalDateTime.now().isAfter(deadline))
            throw new BizException("审批被拦下：该赛事报名已于 "
                    + TimeUtil.toDbString(deadline)
                    + " 截止，名单已冻结；确需调整请联系学校特殊处理");

        if (status == 1) {
            if (curApprove == 1)
                throw new BizException("名单已审批通过，无需重复通过");
            int count = biz.rosterCount(teamId, eventId);
            if (count < rule.rosterMin() || count > rule.rosterMax())
                throw new BizException("审批被拦下：名单人数 " + count + " 人，不满足 "
                        + rule.rosterMin() + "–" + rule.rosterMax() + " 人");
            flow.lockRoster(teamId, eventId);
            flow.registrationDecision(id, 1, 1);
        } else {
            if (curApprove == 2)
                throw new BizException("名单已是退回状态，无需重复退回");
            // 撤回审批即解锁明细，学院可加人 / 改名单 / 重新报送
            flow.unlockRoster(teamId, eventId);
            flow.registrationDecision(id, 2, 0);
        }
        flow.finishTodo(3, id);
    }

    /** 往名单加人（超过 20 直接拦下） */
    @Transactional
    public Map<String, Object> addRosterPlayer(Map<String, Object> body) {
        long teamId = lng(body.get("team_id"), 0), eventId = lng(body.get("event_id"), 0);
        long userId = lng(body.get("user_id"), 0);
        long seasonId = seasonOfEvent(eventId, lng(body.get("season_id"), 0));
        if (teamId <= 0 || eventId <= 0 || userId <= 0) throw new BizException("队伍、赛事、球员不能为空");
        assertMyTeam(teamId);
        crud.assertEventOpen(eventId);
        assertRegistrationOpen(eventId);
        // 学校审批通过/待审的名单不可再加人；只有学校退回（approve_status=2）或未报送时才允许调整。
        Map<String, Object> reg = biz.registrationLockForUpdate(teamId, eventId);
        if (reg != null) {
            int approve = intOf(reg.get("approve_status"), 0);
            int school = intOf(reg.get("school_review_status"), 0);
            int locked = intOf(reg.get("locked"), 0);
            if (locked == 1 || approve == 1 || school == 1)
                throw new BizException("名单已通过学校审批并锁定，不能再添加球员；如需调整请联系学校退回名单");
        }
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

    /** 当前启用赛季：取 status=1 中 id 最大的一条（新建赛季即最新），无则兜底赛季 1 */
    private long currentSeasonId() {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("status", 1);
        List<Map<String, Object>> list = crud.list("d08_season", cond, null,
                Collections.emptyList(), "id desc", 1, 0);
        return list.isEmpty() ? 1 : lng(list.get(0).get("id"), 1);
    }

    /** 资格状态文案：两级通过 / 退回 / 待审，与报名页标签保持同一套语义 */
    private static String qualText(Map<String, Object> q) {
        int first = intOf(q.get("review_status"), 0);
        int school = intOf(q.get("school_review_status"), 0);
        if (first == 1 && school == 1) return "资格已通过";
        if (first == 2 || school == 2) return "资格被退回";
        return "资格待审";
    }

    /**
     * 赛季以赛事表 d10_event.season_id 为准：新建赛季/赛事后，名单报送与添加球员
     * 不能因为前端漏传或写死 season_id=1 而把数据挂到旧赛季（赛季—赛事关联断链）。
     */
    private long seasonOfEvent(long eventId, long fallback) {
        if (eventId > 0) {
            try {
                Map<String, Object> e = crud.get("d10_event", eventId);
                long s = lng(e.get("season_id"), 0);
                if (s > 0) return s;
            } catch (Exception ignored) { /* 赛事不存在时沿用兜底值 */ }
        }
        return fallback > 0 ? fallback : 1;
    }

    /** 报名截止：名单加人 / 首次报送 / 退回后重报统一校验；截止时刻含在内，过了即拦下。 */
    private void assertRegistrationOpen(long eventId) {
        LocalDateTime deadline = TimeUtil.toLocalDateTime(biz.eventRegDeadline(eventId));
        if (deadline != null && LocalDateTime.now().isAfter(deadline))
            throw new BizException("报名已被拦下：该赛事报名已于 "
                    + TimeUtil.toDbString(deadline) + " 截止，不能再调整名单或报送");
    }

    /* ==================== 赛事发布（学校端开放报名） ==================== */

    /** 找某学院的教练账号：优先名字含「主教练」，退化到该学院第一个启用的教练 */
    private long findCollegeCoach(long collegeId) {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("default_role", 4);
        cond.put("org_id", collegeId);
        cond.put("account_status", 1);
        List<Map<String, Object>> coaches = crud.list("d01_account", cond, null,
                Collections.emptyList(), "id", 100, 0);
        for (Map<String, Object> c : coaches) {
            String name = String.valueOf(c.getOrDefault("user_name", ""));
            if (name.contains("主教练")) return lng(c.get("id"), 0);
        }
        return coaches.isEmpty() ? 0 : lng(coaches.get(0).get("id"), 0);
    }

    /**
     * 发布赛事（两级下发第一级）：把 draft 改成已发布，并给「各学院管理员」发待转发待办 + 站内消息。
     *
     * 口径（用户拍板）：学校点发布 → 先发给各学院管理员（biz_type=7 待转发）→ 学院管理员再手动
     * 转发给本院主教练（biz_type=8 待报名）→ 教练才开始报名。学校不直接通知教练。
     *
     * 通知对象按「全体学院管理员」（default_role=2、org_id>0、启用）而非「赛季参赛队伍所属学院」，
     * 因此赛事 8/9 挂着无队伍的赛季 10 也能补发到位；避免重蹈旧逻辑按队伍找学院却无人可发的覆辙。
     * 幂等：以 biz_type=7、biz_id=eventId、receiver_id=学院管理员 去重，重复发布不重复发送。
     */
    @Transactional
    public Map<String, Object> publishEvent(long eventId) {
        Perm.require("event.publish");
        Map<String, Object> ev = crud.get("d10_event", eventId);
        if (ev == null) throw new BizException("发布被拦下：赛事 #" + eventId + " 不存在");
        long seasonId = lng(ev.get("season_id"), 0);
        if (seasonId <= 0) throw new BizException("发布被拦下：该赛事没有绑定赛季");
        if (intOf(ev.get("status"), 0) != 1)
            throw new BizException("发布被拦下：赛事不是正常状态（赛季可能已结束），不能开放报名");

        int published = intOf(ev.get("publish_status"), 0);
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("publish_status", 1);
        Map<String, Object> res = crud.update("d10_event", eventId, patch);

        // 幂等去重：已发过待转发待办的学院管理员不再重复发送
        Set<Long> notified = new HashSet<>();
        Map<String, Object> todoCond = new LinkedHashMap<>();
        todoCond.put("biz_type", 7);
        todoCond.put("biz_id", eventId);
        for (Map<String, Object> t : crud.list("d38_todo", todoCond, null,
                Collections.emptyList(), "id", 500, 0))
            notified.add(lng(t.get("receiver_id"), 0));

        // 学院管理员：按学院去重（一个学院只通知一次，COL000 总管理员 org_id=0 跳过）
        Map<String, Object> adminCond = new LinkedHashMap<>();
        adminCond.put("default_role", 2);
        adminCond.put("account_status", 1);
        List<Map<String, Object>> admins = crud.list("d01_account", adminCond, null,
                Collections.emptyList(), "id", 500, 0);
        Map<Long, String> collegeName = new LinkedHashMap<>();
        for (Map<String, Object> a : admins) {
            long collegeId = lng(a.get("org_id"), 0);
            if (collegeId <= 0) continue;
            collegeName.putIfAbsent(collegeId, collegeNameOf(collegeId));
        }

        int sent = 0;
        String eventName = String.valueOf(ev.getOrDefault("event_name", "赛事"));
        String deadline = TimeUtil.toDbString(TimeUtil.toLocalDateTime(ev.get("reg_deadline")));
        for (Map.Entry<Long, String> e : collegeName.entrySet()) {
            long adminId = findCollegeAdmin(e.getKey());
            if (adminId <= 0 || notified.contains(adminId)) continue;
            try {
                Map<String, Object> todo = new LinkedHashMap<>();
                todo.put("todo_no", NoGen.of("T"));
                todo.put("receiver_id", adminId);
                todo.put("biz_type", 7);
                todo.put("biz_id", eventId);
                todo.put("todo_status", 0);
                todo.put("due_time", ev.get("reg_deadline"));
                crud.create("d38_todo", todo);

                Map<String, Object> msg = new LinkedHashMap<>();
                msg.put("msg_no", NoGen.of("M"));
                msg.put("sender_id", AuthContext.userId());
                msg.put("receiver_id", adminId);
                msg.put("msg_type", 1);
                msg.put("biz_type", 7);
                msg.put("biz_id", eventId);
                msg.put("title", "赛事待转发：" + eventName);
                msg.put("content", "「" + eventName + "」已由学校发布，请转发给本院主教练（"
                        + e.getValue() + "）组织报名。报名截止：" + deadline);
                msg.put("read_status", 0);
                msg.put("send_time", LocalDateTime.now());
                crud.create("d37_message", msg);
                sent++;
            } catch (Exception ignored) { /* 单条通知失败不影响发布本身 */ }
        }
        res.put("tip", published == 1
                ? "赛事已是发布状态，本次向学院补发 " + sent + " 条待转发通知"
                : "赛事已发布，已通知 " + sent + " 个学院，请各学院转发给本院主教练");
        res.put("notified", sent);
        return res;
    }

    /**
     * 撤销赛事发布：把赛事打回草稿，并清掉该赛事的两级待办与关联消息。
     * 与「删除某个赛事」共用同一套清理口径，但撤销发布保留赛事及历史业务数据，适合已经开赛/归档的情况。
     */
    @Transactional
    public Map<String, Object> cancelPublish(long eventId) {
        Perm.require("event.publish");
        Map<String, Object> ev = crud.get("d10_event", eventId);
        if (ev == null) throw new BizException("撤销发布被拦下：赛事 #" + eventId + " 不存在");
        if (intOf(ev.get("publish_status"), 0) != 1)
            throw new BizException("撤销发布被拦下：该赛事尚未发布，无需撤销");
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("publish_status", 0);
        Map<String, Object> res = crud.update("d10_event", eventId, patch);
        int todos = flow.deleteEventFlowTodos(eventId);
        int msgs = flow.deleteEventFlowMessages(eventId);
        res.put("cleared_todos", todos);
        res.put("cleared_messages", msgs);
        res.put("tip", "赛事已撤销发布，学院端转发和教练端报名待办已清除（" + todos + " 条）");
        return res;
    }

    /** 学院端「赛事报名转发」列表：已发布赛事 + 本院是否已转发标记 */
    public List<Map<String, Object>> forwardableEvents() {
        Perm.require("event.forward");
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("publish_status", 1);
        cond.put("status", 1);
        List<Map<String, Object>> all = crud.list("d10_event", cond, null,
                Collections.emptyList(), "id", 500, 0);
        // 已转发：本院主教练收到过 biz_type=8 待办的赛事
        long coachId = findCollegeCoach(AuthContext.collegeScope());
        Set<Long> done = new HashSet<>();
        if (coachId > 0) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("biz_type", 8);
            c.put("receiver_id", coachId);
            for (Map<String, Object> t : crud.list("d38_todo", c, null,
                    Collections.emptyList(), "id", 500, 0))
                done.add(lng(t.get("biz_id"), 0));
        }
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> e : all) {
            long eventId = lng(e.get("id"), 0);
            Map<String, Object> row = new LinkedHashMap<>(e);
            row.put("forwarded", done.contains(eventId) ? 1 : 0);
            try {
                Map<String, Object> s = crud.get("d08_season", lng(e.get("season_id"), 0));
                row.put("season_name", s == null ? "" : s.getOrDefault("season_name", ""));
            } catch (Exception ignored) { row.put("season_name", ""); }
            res.add(row);
        }
        return res;
    }

    /**
     * 发布赛事（两级下发第二级）：学院管理员把赛事转发给本院主教练。
     *
     * 拍板口径：手动转发（学院有把关权）、只发主教练、严格两级（学院不转发教练就收不到）、
     * 无超时自动转发兜底。幂等：同一赛事同一主教练只转发一次。
     */
    @Transactional
    public Map<String, Object> forwardEvent(long eventId) {
        Perm.require("event.forward");
        if (!AuthContext.is("COLLEGE"))
            throw new BizException("转发被拦下：只有学院管理员可以转发赛事报名通知");
        long collegeId = AuthContext.collegeScope();
        if (collegeId <= 0)
            throw new BizException("转发被拦下：当前学院账号未绑定学院，无法确定转发对象");
        Map<String, Object> ev = crud.get("d10_event", eventId);
        if (ev == null) throw new BizException("转发被拦下：赛事 #" + eventId + " 不存在");
        if (intOf(ev.get("publish_status"), 0) != 1)
            throw new BizException("转发被拦下：赛事尚未发布，不能转发报名通知");

        long coachId = findCollegeCoach(collegeId);
        if (coachId <= 0)
            throw new BizException("转发被拦下：本院没有主教练账号，请联系学校在「账号与身份」中维护");

        // 幂等：查该主教练是否已收到本赛事的报名待办（biz_type=8）
        Map<String, Object> sentCond = new LinkedHashMap<>();
        sentCond.put("biz_type", 8);
        sentCond.put("biz_id", eventId);
        sentCond.put("receiver_id", coachId);
        boolean already = !crud.list("d38_todo", sentCond, null,
                Collections.emptyList(), "id", 1, 0).isEmpty();
        if (already) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("forwarded", 0);
            r.put("tip", "本院已转发过该赛事，无需重复转发");
            return r;
        }

        String eventName = String.valueOf(ev.getOrDefault("event_name", "赛事"));
        String college = collegeNameOf(collegeId);
        String deadline = TimeUtil.toDbString(TimeUtil.toLocalDateTime(ev.get("reg_deadline")));
        Map<String, Object> todo = new LinkedHashMap<>();
        todo.put("todo_no", NoGen.of("T"));
        todo.put("receiver_id", coachId);
        todo.put("biz_type", 8);
        todo.put("biz_id", eventId);
        todo.put("todo_status", 0);
        todo.put("due_time", ev.get("reg_deadline"));
        crud.create("d38_todo", todo);

        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("msg_no", NoGen.of("M"));
        msg.put("sender_id", AuthContext.userId());
        msg.put("receiver_id", coachId);
        msg.put("msg_type", 1);
        msg.put("biz_type", 8);
        msg.put("biz_id", eventId);
        msg.put("title", "赛事报名：" + eventName);
        msg.put("content", "学院已向你转发「" + eventName + "」，请为本院队伍办理球员资格申请与名单报送。"
                + "报名截止：" + deadline);
        msg.put("read_status", 0);
        msg.put("send_time", LocalDateTime.now());
        crud.create("d37_message", msg);

        // 办结本院管理员收到的「待转发」待办（biz_type=7），避免待办首页一直挂着
        Map<String, Object> pending = new LinkedHashMap<>();
        pending.put("biz_type", 7);
        pending.put("biz_id", eventId);
        pending.put("receiver_id", AuthContext.userId() == null ? -1 : AuthContext.userId());
        for (Map<String, Object> t : crud.list("d38_todo", pending, null,
                Collections.emptyList(), "id", 100, 0)) {
            Map<String, Object> done = new LinkedHashMap<>();
            done.put("todo_status", 1);
            done.put("finish_time", LocalDateTime.now());
            crud.update("d38_todo", lng(t.get("id"), 0), done);
        }

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("forwarded", 1);
        r.put("coach_id", coachId);
        r.put("tip", "已转发给" + college + "主教练，教练现在可以开始报名");
        return r;
    }

    /**
     * 找某学院的管理员账号作为「待转发」待办接收人。
     * 选人优先级：① 本院名字含「负责人 / 管理员」的 → ② 本院第一个启用的 → ③ 全局名字含「负责人」的。
     * 旧实现先按 org_id 取第一个就直接 return，后面的「负责人优先」循环永远走不到（死代码），
     * 多管理员学院会随机发给第一个，这里理顺为明确优先级，保证发给真正的学院负责人。
     */
    private long findCollegeAdmin(long collegeId) {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("default_role", 2);
        cond.put("account_status", 1);
        List<Map<String, Object>> admins = crud.list("d01_account", cond, null,
                Collections.emptyList(), "id", 200, 0);
        long firstOfCollege = 0, anyLeader = 0;
        for (Map<String, Object> a : admins) {
            long id = lng(a.get("id"), 0);
            long org = lng(a.get("org_id"), 0);
            String name = String.valueOf(a.getOrDefault("user_name", ""));
            boolean leader = name.contains("负责人") || name.contains("管理员");
            if (org == collegeId) {
                if (leader) return id;              // ① 本院负责人/管理员
                if (firstOfCollege == 0) firstOfCollege = id;  // ② 本院第一个
            }
            if (anyLeader == 0 && leader) anyLeader = id;      // ③ 全局负责人兜底
        }
        return firstOfCollege > 0 ? firstOfCollege : anyLeader;
    }

    /** 学院名称，仅供提示文案使用 */
    private String collegeNameOf(long collegeId) {
        try {
            Map<String, Object> c = crud.get("d04_college", collegeId);
            if (c != null) return String.valueOf(c.getOrDefault("college_name", "本院"));
        } catch (Exception ignored) { /* 展示用，取不到不影响主流程 */ }
        return "本院";
    }

    /** 已发布赛事列表：教练端只显示本院主教练已收到转发的赛事（严格两级，学院不转发就看不到） */
    public List<Map<String, Object>> publishedEvents() {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("publish_status", 1);
        cond.put("status", 1);
        List<Map<String, Object>> all = crud.list("d10_event", cond, null,
                Collections.emptyList(), "id", 500, 0);
        if (!AuthContext.is("COACH")) return all;
        long me = AuthContext.userId() == null ? -1 : AuthContext.userId();
        Map<String, Object> fCond = new LinkedHashMap<>();
        fCond.put("biz_type", 8);
        fCond.put("receiver_id", me);
        Set<Long> forwarded = new HashSet<>();
        for (Map<String, Object> t : crud.list("d38_todo", fCond, null,
                Collections.emptyList(), "id", 500, 0))
            forwarded.add(lng(t.get("biz_id"), 0));
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> e : all)
            if (forwarded.contains(lng(e.get("id"), 0))) res.add(e);
        return res;
    }

    static long lng(Object o, long def) { try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return def; } }
    static int intOf(Object o, int def) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }
}

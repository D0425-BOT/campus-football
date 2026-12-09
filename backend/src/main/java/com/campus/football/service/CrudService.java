package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.CrudMapper;
import com.campus.football.mapper.FlowMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.Dict;
import com.campus.football.util.ScopeGuard;
import com.campus.football.util.TableMeta;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 通用 CRUD：40 张表统一入口，带角色数据范围过滤与字段白名单。 */
@Service
public class CrudService {
    private final CrudMapper mapper;
    private final SeasonLifecycleService seasonLifecycle;
    private final FlowMapper flow;
    public CrudService(CrudMapper mapper, SeasonLifecycleService seasonLifecycle, FlowMapper flow) {
        this.mapper = mapper; this.seasonLifecycle = seasonLifecycle; this.flow = flow;
    }

    /** 每张表允许按关键字模糊搜索的列（白名单） */
    private static final Map<String, List<String>> KEYWORD_COLS = new HashMap<>();
    static {
        KEYWORD_COLS.put("d01_account", Arrays.asList("account_no", "user_name", "phone"));
        KEYWORD_COLS.put("d04_college", Arrays.asList("college_no", "college_name", "contact_name"));
        KEYWORD_COLS.put("d05_team", Arrays.asList("team_no", "team_name"));
        KEYWORD_COLS.put("d06_venue", Arrays.asList("venue_no", "venue_name"));
        KEYWORD_COLS.put("d07_referee", Arrays.asList("referee_no", "cert_no", "referee_level"));
        KEYWORD_COLS.put("d08_season", Arrays.asList("season_no", "season_name", "phase"));
        KEYWORD_COLS.put("d09_rule", Arrays.asList("rule_no", "rule_text", "rule_version"));
        KEYWORD_COLS.put("d10_event", Arrays.asList("event_no", "event_name"));
        KEYWORD_COLS.put("d11_qualification", Arrays.asList("apply_no"));
        KEYWORD_COLS.put("d12_registration", Arrays.asList("reg_no"));
        KEYWORD_COLS.put("d15_schedule", Arrays.asList("match_no", "change_reason"));
        KEYWORD_COLS.put("d21_score", Arrays.asList("score_status"));
        KEYWORD_COLS.put("d24_appeal", Arrays.asList("appeal_no", "reason"));
        KEYWORD_COLS.put("d26_discipline_report", Arrays.asList("report_no", "incident_desc"));
        KEYWORD_COLS.put("d28_training_plan", Arrays.asList("plan_week", "plan_content"));
        KEYWORD_COLS.put("d37_message", Arrays.asList("msg_no", "title", "content"));
        KEYWORD_COLS.put("d38_todo", Arrays.asList("todo_no"));
        KEYWORD_COLS.put("d39_notice", Arrays.asList("notice_no", "title", "content"));
    }

    /** 非学校端只读这些表；其余表可读（业务数据按角色在专用 Service 里过滤） */
    private static final Set<String> SCHOOL_ONLY = new HashSet<>(Arrays.asList(
            "d01_account", "d02_user_role", "d03_permission", "d09_rule", "d40_statistics"));

    /**
     * 级联删除的保护线：账号 / 学院 / 队伍 / 场地 / 裁判 / 附件属于「基础档案」，
     * 删除一条主记录时绝不允许顺着外键把整个档案库和全库业务数据一起清空。
     */
    private static final Set<String> MASTER_TABLES = new HashSet<>(Arrays.asList(
            "d01_account", "d02_user_role", "d03_permission", "d04_college", "d05_team",
            "d06_venue", "d07_referee", "d27_attachment"));

    /** 归档凭证：成绩、公示、资格审核、统计、记录单、裁定结果不允许被级联删除连带清掉 */
    private static final Set<String> ARCHIVE_TABLES = new HashSet<>(Arrays.asList(
            "d11_qualification", "d21_score", "d22_publicity", "d40_statistics",
            "d23_record_sheet", "d25_verdict"));

    /** 引用体检弹窗里展示的中文表名 / 主记录名称列 */
    private static final Map<String, String> TABLE_LABEL = new LinkedHashMap<>();
    private static final Map<String, String> RECORD_NAME_COL = new LinkedHashMap<>();
    static {
        TABLE_LABEL.put("d04_college", "学院"); TABLE_LABEL.put("d05_team", "队伍");
        TABLE_LABEL.put("d06_venue", "场地"); TABLE_LABEL.put("d07_referee", "裁判档案");
        TABLE_LABEL.put("d08_season", "赛季"); TABLE_LABEL.put("d09_rule", "竞赛规则");
        TABLE_LABEL.put("d10_event", "赛事"); TABLE_LABEL.put("d11_qualification", "资格审核");
        TABLE_LABEL.put("d12_registration", "名单报送"); TABLE_LABEL.put("d13_roster", "报名名单");
        TABLE_LABEL.put("d14_group", "赛事分组"); TABLE_LABEL.put("d15_schedule", "赛程");
        TABLE_LABEL.put("d16_referee_assign", "裁判指派"); TABLE_LABEL.put("d17_match_record", "赛况记录");
        TABLE_LABEL.put("d18_match_event", "比赛事件"); TABLE_LABEL.put("d19_foul_record", "判罚记录");
        TABLE_LABEL.put("d20_suspension", "停赛记录"); TABLE_LABEL.put("d21_score", "成绩");
        TABLE_LABEL.put("d22_publicity", "公示"); TABLE_LABEL.put("d23_record_sheet", "记录单");
        TABLE_LABEL.put("d24_appeal", "申诉"); TABLE_LABEL.put("d25_verdict", "裁定");
        TABLE_LABEL.put("d26_discipline_report", "违纪报告"); TABLE_LABEL.put("d27_attachment", "附件");
        TABLE_LABEL.put("d28_training_plan", "训练计划"); TABLE_LABEL.put("d29_checkin", "训练打卡");
        TABLE_LABEL.put("d30_leave", "请假"); TABLE_LABEL.put("d31_attendance", "考勤");
        TABLE_LABEL.put("d32_lineup", "阵容"); TABLE_LABEL.put("d33_injury", "伤病");
        TABLE_LABEL.put("d34_training_eval", "训练评价"); TABLE_LABEL.put("d35_review", "比赛复盘");
        TABLE_LABEL.put("d36_venue_apply", "场地申请"); TABLE_LABEL.put("d37_message", "消息");
        TABLE_LABEL.put("d38_todo", "待办"); TABLE_LABEL.put("d39_notice", "公告");
        TABLE_LABEL.put("d40_statistics", "统计"); TABLE_LABEL.put("d01_account", "账号");
        TABLE_LABEL.put("d02_user_role", "用户角色"); TABLE_LABEL.put("d03_permission", "角色权限");

        RECORD_NAME_COL.put("d08_season", "season_name"); RECORD_NAME_COL.put("d10_event", "event_name");
        RECORD_NAME_COL.put("d05_team", "team_name"); RECORD_NAME_COL.put("d04_college", "college_name");
        RECORD_NAME_COL.put("d06_venue", "venue_name"); RECORD_NAME_COL.put("d07_referee", "referee_no");
        RECORD_NAME_COL.put("d09_rule", "rule_no"); RECORD_NAME_COL.put("d39_notice", "title");
        RECORD_NAME_COL.put("d01_account", "user_name"); RECORD_NAME_COL.put("d15_schedule", "match_no");
        RECORD_NAME_COL.put("d21_score", "match_id"); RECORD_NAME_COL.put("d28_training_plan", "plan_week");
    }

    /**
     * 业务组合唯一键 → 中文说明。
     * 撞库时不能再一律报「编号重复，请换一个编号」：很多表的冲突来自服务端生成的编号或
     * 「同一学生/队伍/场地」这类组合键，用户在表单里根本没有可改的编号。
     */
    private static final Map<String, String> UNIQUE_HINT = new LinkedHashMap<>();
    static {
        UNIQUE_HINT.put("uk_d02_user_role", "该用户已拥有此角色");
        UNIQUE_HINT.put("uk_d03_permission", "该角色已拥有此权限");
        UNIQUE_HINT.put("uk_d07_referee_user", "该账号已登记为裁判");
        UNIQUE_HINT.put("uk_d09_rule_no", "该赛季同版本规则编号已存在");
        UNIQUE_HINT.put("uk_d11_season_user", "同一学生在同一赛季只能提交一次资格申请");
        UNIQUE_HINT.put("uk_d12_event_team", "同一队伍在同一赛事只能报送一次名单");
        UNIQUE_HINT.put("uk_d13_roster_player", "该球员已在本赛事名单中");
        UNIQUE_HINT.put("uk_d13_roster_jersey", "该球衣号已被本队其他球员占用");
        UNIQUE_HINT.put("uk_d14_event_team", "该队伍已在本赛事分组中");
        UNIQUE_HINT.put("uk_d15_venue_slot", "同一场地同一开赛时段已有一场比赛");
        UNIQUE_HINT.put("uk_d16_assign", "该裁判已被指派到本场比赛的同一角色");
        UNIQUE_HINT.put("uk_d17_match", "该比赛已有赛况记录");
        UNIQUE_HINT.put("uk_d20_suspend", "该停赛记录已存在");
        UNIQUE_HINT.put("uk_d21_match", "该比赛已有成绩记录");
        UNIQUE_HINT.put("uk_d23_match", "该比赛已有记录单");
        UNIQUE_HINT.put("uk_d24_once", "同一事项只允许申诉一次");
        UNIQUE_HINT.put("uk_d25_appeal", "该申诉已裁定");
        UNIQUE_HINT.put("uk_d29_checkin_once", "本次训练已打卡，不能重复打卡");
        UNIQUE_HINT.put("uk_d30_leave_once", "同一训练的同类型请假已提交");
        UNIQUE_HINT.put("uk_d31_attendance", "该球员本月考勤已存在");
        UNIQUE_HINT.put("uk_d32_lineup", "该球员已在本场阵容中");
        UNIQUE_HINT.put("uk_d34_eval", "该教练对本球员的本期评价已存在");
        UNIQUE_HINT.put("uk_d35_review", "该队伍对本场比赛的复盘已存在");
        UNIQUE_HINT.put("uk_d36_apply", "同一场地同一时段已被申请");
    }

    public Map<String, Object> page(String table, Map<String, Object> query) {
        TableMeta.get(table);
        Map<String, Object> cond = new LinkedHashMap<>();
        if (query != null) {
            for (Map.Entry<String, Object> e : query.entrySet()) {
                String k = e.getKey();
                if (k.equals("page") || k.equals("size") || k.equals("keyword") || k.equals("order")) continue;
                Object v = e.getValue();
                if (v == null || String.valueOf(v).isBlank()) continue;
                TableMeta.assertColumn(table, k);
                cond.put(k, v);
            }
        }
        // 教练端训练类 6 张表强制按本人队伍隔离（四端改进第 1 条）
        cond = ScopeGuard.filterQuery(table, cond);
        // 赛事发布：非学校端通用查询只能看到已发布赛事，草稿不对外暴露（学校端配置页看全部）
        if ("d10_event".equals(table) && !AuthContext.is("SCHOOL")) cond.put("publish_status", 1);
        int page = intOf(query == null ? null : query.get("page"), 1);
        int size = Math.min(intOf(query == null ? null : query.get("size"), 20), 200);
        String keyword = query == null ? null : str(query.get("keyword"));
        String order = query == null ? null : str(query.get("order"));
        List<String> kwCols = keyword == null ? Collections.emptyList()
                : KEYWORD_COLS.getOrDefault(table, Collections.emptyList());
        long total = mapper.count(table, cond, keyword, kwCols);
        List<Map<String, Object>> rows = mapper.list(table, cond, keyword, kwCols, order,
                size, Math.max(0, (page - 1) * size));
        rows.forEach(row -> sanitize(table, row));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("total", total);
        res.put("rows", rows);
        res.put("page", page);
        res.put("size", size);
        return res;
    }

    public Map<String, Object> get(String table, long id) {
        TableMeta.get(table);
        Map<String, Object> row = mapper.get(table, id);
        if (row == null) throw new BizException("记录不存在");
        ScopeGuard.assertOwned(table, row);
        sanitize(table, row);
        return row;
    }

    /** 对外返回前脱敏：账号表绝不回传 BCrypt 哈希，避免任意读接口泄露密码哈希 */
    private void sanitize(String table, Map<String, Object> row) {
        if (row == null) return;
        if ("d01_account".equals(table)) row.remove("password_hash");
    }

    /**
     * 表单空值规范化：数值/日期列留空时「不提交该列」，交由 MySQL 使用默认值或 NULL。
     * 这样既避开严格模式的 Incorrect integer value: ''，也不会违反 NOT NULL 约束。
     * 字符串列保留空串，业务上允许清空。
     */
    /** 各表的业务必填字段（新增时校验，避免出现空壳记录） */
    private static final Map<String, List<String>> REQUIRED = new HashMap<>();
    static {
        REQUIRED.put("d01_account", Arrays.asList("account_no", "user_name"));
        REQUIRED.put("d02_user_role", Arrays.asList("user_id", "role_id"));
        REQUIRED.put("d03_permission", Arrays.asList("role_id", "menu_code"));
        REQUIRED.put("d04_college", Arrays.asList("college_no", "college_name"));
        REQUIRED.put("d05_team", Arrays.asList("team_no", "team_name"));
        REQUIRED.put("d06_venue", Arrays.asList("venue_no", "venue_name"));
        REQUIRED.put("d07_referee", Arrays.asList("referee_no", "user_id"));
        REQUIRED.put("d08_season", Arrays.asList("season_no", "season_name"));
        REQUIRED.put("d09_rule", Arrays.asList("rule_no"));
        REQUIRED.put("d10_event", Arrays.asList("event_no", "event_name"));
        REQUIRED.put("d28_training_plan", Arrays.asList("team_id", "plan_week"));
        REQUIRED.put("d39_notice", Arrays.asList("notice_no", "title"));
        REQUIRED.put("d38_todo", Arrays.asList("todo_no", "receiver_id"));
    }

    private Map<String, Object> cleanData(String table, Map<String, Object> data, boolean creating) {
        TableMeta.Def d = TableMeta.get(table);
        Map<String, Object> clean = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : data.entrySet()) {
            String k = e.getKey();
            if (k.equals(d.pk) || k.equals("create_time") || k.equals("update_time")) continue;
            if (!d.writable.contains(k)) throw new BizException("字段不可写：" + k);
            Object v = e.getValue();
            if (v instanceof String s && s.trim().isEmpty() && d.isTyped(k)) continue;
            if (v == null && d.isTyped(k)) continue;
            // 码值字段归一化：中文（如「十一人制」）→ 数字码，避免 TINYINT 列收到中文报 500
            v = Dict.normalizeCrud(table, k, v);
            clean.put(k, v);
        }
        if (creating) {
            for (String req : REQUIRED.getOrDefault(table, Collections.emptyList())) {
                Object v = clean.get(req);
                if (v == null || (v instanceof String s && s.trim().isEmpty()))
                    throw new BizException("新增失败：「" + req + "」为必填项，请填写后再保存");
            }
        }
        return clean;
    }

    /**
     * 教练用通用表格录阵容草稿时，场次必须属于本队参赛的比赛。
     * team_id 已由 ScopeGuard.forceCreate 强制为本队，这里补上 match_id 的归属校验，
     * 防止把本队球员挂到别的队的比赛上（前端下拉只能选本队比赛，后端同样要拦）。
     */
    private void assertLineupMatchScope(Map<String, Object> row) {
        if (!AuthContext.is("COACH")) return;
        Long team = AuthContext.teamScope();
        if (team == null || team <= 0)
            throw new BizException("当前账号没有绑定教练队伍，无法维护出场阵容");
        Object mv = row.get("match_id");
        if (mv == null) throw new BizException("请选择本队的比赛场次");
        long matchId = (mv instanceof Number) ? ((Number) mv).longValue()
                : Long.parseLong(String.valueOf(mv).trim());
        Map<String, Object> match = mapper.get("d15_schedule", matchId);
        if (match == null) throw new BizException("所选比赛场次不存在，请重新选择");
        Object h = match.get("home_team_id"), a = match.get("away_team_id");
        long home = (h instanceof Number) ? ((Number) h).longValue() : 0;
        long away = (a instanceof Number) ? ((Number) a).longValue() : 0;
        if (home != team && away != team)
            throw new BizException("越权操作被拦下：这场比赛没有你的队伍参加，只能给本队比赛录阵容");
    }

    @Transactional
    public Map<String, Object> create(String table, Map<String, Object> data) {
        // 教练端强制本队；学院端建队强制本院（四端改进第 1 / 13 条）
        ScopeGuard.forceCreate(table, data);
        Map<String, Object> clean = cleanData(table, data, true);
        if (clean.isEmpty()) throw new BizException("请至少填写一项内容再保存");
        // 阵容走通用表格只能存草稿；正式提交必须走 /api/m08/lineup/submit 做名单与停赛校验
        if ("d32_lineup".equals(table)) {
            clean.put("lineup_status", 0);
            assertLineupMatchScope(clean);
        }
        // 新建赛事一律从草稿开始，必须走学校端「发布」才对学院开放报名
        if ("d10_event".equals(table)) clean.put("publish_status", 0);
        // 请假提交走业务接口，审批人不能由前端指定
        if ("d30_leave".equals(table)) {
            clean.put("approve_status", 0);
            clean.remove("approver_id");
        }
        try {
            mapper.insert(table, clean);
        } catch (DuplicateKeyException e) {
            throw new BizException(duplicateMessage(table, "新增", e));
        } catch (DataIntegrityViolationException e) {
            String reason = shortReason(e);
            if (isForeignKeyFailure(reason))
                throw new BizException("新增失败：所选关联记录（账号/队伍/赛事/赛季等）不存在，请重新选择有效数据");
            throw new BizException("新增失败：必填项未填或数据格式不正确（" + reason + "）");
        }
        long id = mapper.lastInsertId();
        return mapper.get(table, id);
    }

    @Transactional
    public Map<String, Object> update(String table, long id, Map<String, Object> data) {
        Map<String, Object> oldRow = mapper.get(table, id);
        if (oldRow == null) throw new BizException("记录不存在或已被删除");
        ScopeGuard.assertOwned(table, oldRow);
        ScopeGuard.assertNotSubmitted(table, oldRow);
        if ("d32_lineup".equals(table) && ((Number) oldRow.getOrDefault("lineup_status", 0)).intValue() == 1)
            throw new BizException("出场阵容已提交并锁定，请先撤回后再修改");
        Map<String, Object> clean = cleanData(table, data, false);
        if (clean.isEmpty()) throw new BizException("没有可更新的字段");
        // 赛事发布只能走学校端的发布接口，通用修改不得改发布状态
        if ("d10_event".equals(table) && clean.containsKey("publish_status") && !AuthContext.is("SCHOOL"))
            throw new BizException("越权操作被拦下：赛事发布只能由学校端办理");
        if ("d32_lineup".equals(table) && clean.containsKey("lineup_status"))
            throw new BizException("阵容提交被拦下：请先保存草稿，再到「出场阵容」页点提交并等待校验");
        // 改阵容草稿时同样不能把本队球员改挂到别的队比赛上
        if ("d32_lineup".equals(table) && clean.containsKey("match_id")) {
            Map<String, Object> probe = new LinkedHashMap<>(clean);
            assertLineupMatchScope(probe);
        }
        if ("d30_leave".equals(table) && AuthContext.is("STUDENT")) {
            clean.remove("approver_id");
            clean.remove("approve_status");
        }
        // 赛季状态流转：单向、录分前置、结束自动停用赛事
        if ("d08_season".equals(table)) seasonLifecycle.onUpdate(id, clean);
        // 赛事状态回填校验：赛季已结束时不能把赛事改回正常
        if ("d10_event".equals(table)) seasonLifecycle.onEventUpdate(id, clean);
        try {
            mapper.update(table, id, clean);
        } catch (DuplicateKeyException e) {
            throw new BizException(duplicateMessage(table, "修改", e));
        } catch (DataIntegrityViolationException e) {
            String reason = shortReason(e);
            if (isForeignKeyFailure(reason))
                throw new BizException("修改失败：所选关联记录不存在，请重新选择有效数据");
            throw new BizException("修改失败：数据格式不正确（" + reason + "）");
        }
        return mapper.get(table, id);
    }

    /**
     * 业务流程专用更新（跨院转交等）：保留字段白名单与归属校验，但跳过「已提交锁定」。
     * 转交/核查本身就是审批流程的推进动作，不能把自己锁在外面；普通编辑仍走 update()。
     * 仅允许业务流程代码显式调用，不开放给通用 CRUD 接口。
     */
    public Map<String, Object> updateBusiness(String table, long id, Map<String, Object> data) {
        Map<String, Object> oldRow = mapper.get(table, id);
        if (oldRow == null) throw new BizException("记录不存在或已被删除");
        ScopeGuard.assertOwned(table, oldRow);
        Map<String, Object> clean = cleanData(table, data, false);
        if (clean.isEmpty()) throw new BizException("没有可更新的字段");
        mapper.update(table, id, clean);
        return mapper.get(table, id);
    }

    /**
     * 公共校验：赛事必须存在且处于「正常」状态（status=1）。
     * 赛季结束后赛事自动停用，报名/加人/录分/判罚等写操作统一走这里拦截。
     */
    public void assertEventOpen(long eventId) {
        Map<String, Object> ev = mapper.get("d10_event", eventId);
        if (ev == null) throw new BizException("赛事不存在，请重新选择");
        Object st = ev.get("status");
        int status = (st instanceof Number) ? ((Number) st).intValue() : 0;
        if (status != 1) throw new BizException("该赛事已停用，不能再办理报名、录分等业务");
    }

    /** 外键约束失败（1452）与字段格式错误要分开提示，否则用户只会看到看不懂的「数据格式不正确」 */
    private static boolean isForeignKeyFailure(String reason) {
        if (reason == null) return false;
        String low = reason.toLowerCase(Locale.ROOT);
        return low.contains("foreign key") || low.contains("cannot add or update a child row");
    }

    /** 保留原有两参签名，供业务 Service（如抽签清理草稿）直接调用：默认「不解除、不级联」。 */
    @Transactional
    public void delete(String table, long id) { delete(table, id, null); }

    /**
     * 受控删除。mode：
     * - null / none：默认。有引用直接拦下，但给出具体引用明细，且不会静默改动任何数据；
     * - unlink    ：把所有引用该记录的可空外键列置 NULL，业务数据一条不删，再删主记录；
     * - cascade   ：按「叶子→根」顺序删除由该记录衍生的过程数据，再删主记录（基础档案/归档凭证除外）。
     * 全过程在事务内，任一步失败整体回滚；数据库外键仍保持 ON DELETE RESTRICT 作为最后一道防线。
     */
    @Transactional
    public void delete(String table, long id, String mode) {
        TableMeta.get(table);
        Map<String, Object> oldRow = mapper.get(table, id);
        ScopeGuard.assertOwned(table, oldRow);
        ScopeGuard.assertNotSubmitted(table, oldRow);
        // 删除「某个赛事」必须同时撤掉两级发布通知，否则学院端/教练端还挂着已删赛事的转发待办。
        if ("d10_event".equals(table)) {
            assertEventDeletable(id);
            cleanupEventFlow(id);
        }
        // 文档 3.4.1.2(10)：公告发布后不可删除，只能撤回并注明原因。
        if ("d39_notice".equals(table)) {
            Map<String, Object> notice = mapper.get(table, id);
            if (notice != null && notice.get("publish_time") != null
                    && ((Number) notice.getOrDefault("recall_flag", 0)).intValue() == 0)
                throw new BizException("删除被拦下：公告已发布，按规程不可删除；如需下线请在公告中「撤回」并填写撤回原因");
        }
        if (mode == null || mode.isBlank() || "none".equalsIgnoreCase(mode)) {
            try {
                int n = mapper.delete(table, id);
                if (n == 0) throw new BizException("记录不存在或已被删除");
            } catch (DataIntegrityViolationException e) {
                Map<String, Object> info = inspect(table, id);
                throw new BizException("删除失败：该记录已被 " + refBrief(info) + "（共 "
                        + info.get("totalRows") + " 条）引用。请在删除确认框中选择"
                        + "「解除关联后删除」（保留业务数据）或「连同关联数据一起删除」（清理衍生数据）");
            }
            return;
        }
        Map<String, Object> info = inspect(table, id);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) info.get("refs");
        if ("unlink".equalsIgnoreCase(mode)) {
            if (!Boolean.TRUE.equals(info.get("canUnlink")))
                throw new BizException("解除关联失败：部分引用列不允许为空（NOT NULL），无法安全解除引用；"
                        + "请改用「连同关联数据一起删除」或先单独处理这些表");
            for (Map<String, Object> r : refs)
                mapper.unlinkFk(str(r.get("table")), str(r.get("column")), id);
            if (mapper.delete(table, id) == 0) throw new BizException("记录不存在或已被删除");
            return;
        }
        if ("cascade".equalsIgnoreCase(mode)) {
            if (!Boolean.TRUE.equals(info.get("canCascade")))
                throw new BizException("级联删除被拦下：" + blockedText(info)
                        + "。基础档案 / 归档凭证需先单独迁移或删除，请改用「解除关联后删除」");
            cascadeDelete(table, id);
            return;
        }
        throw new BizException("不支持的删除方式：" + mode);
    }

    /** 赛事已有归档凭证时不能物理删除；学校端应到编排页「撤销发布」 */
    private void assertEventDeletable(long eventId) {
        if (flow.countEventScores(eventId) > 0)
            throw new BizException("删除被拦下：该赛事已有成绩归档，不能物理删除；请到「编排与赛程发布」撤销发布");
        if (flow.countEventRecordSheets(eventId) > 0)
            throw new BizException("删除被拦下：该赛事已有记录单归档，不能物理删除；请到「编排与赛程发布」撤销发布");
        if (flow.countEventVerdicts(eventId) > 0)
            throw new BizException("删除被拦下：该赛事已有裁定归档，不能物理删除；请到「编排与赛程发布」撤销发布");
        if (flow.countEventPublicity(eventId) > 0)
            throw new BizException("删除被拦下：该赛事已有公示归档，不能物理删除；请到「编排与赛程发布」撤销发布");
    }

    /** 删除赛事时同步清掉两级待办与系统消息；事务回滚保证删除失败时通知不会被误清。 */
    private void cleanupEventFlow(long eventId) {
        flow.deleteEventFlowTodos(eventId);
        flow.deleteEventFlowMessages(eventId);
    }

    /** 删除前引用体检：列出每一张引用表、外键列、行数，并判断两种安全删除方式是否可用。 */
    public Map<String, Object> inspect(String table, long id) {
        TableMeta.get(table);
        Map<String, Object> row = mapper.get(table, id);
        if (row == null) throw new BizException("记录不存在");
        ScopeGuard.assertOwned(table, row);
        Map<String, Object> res = new LinkedHashMap<>();
        String nameCol = RECORD_NAME_COL.get(table);
        res.put("table", table);
        res.put("id", id);
        res.put("name", nameCol != null && row.get(nameCol) != null
                ? String.valueOf(row.get(nameCol)) : ("#" + id));
        List<Map<String, Object>> refs = new ArrayList<>();
        long total = 0;
        boolean canUnlink = true;
        List<String> blocked = new ArrayList<>();
        for (Map<String, Object> fk : mapper.childRefs(table)) {
            String child = str(fk.get("child_table")), col = str(fk.get("child_col"));
            if (child == null || !TableMeta.TABLES.containsKey(child)) continue;
            TableMeta.assertColumn(child, col);
            long n = mapper.countByFk(child, col, id);
            if (n == 0) continue;
            boolean nullable = "YES".equalsIgnoreCase(str(fk.get("is_nullable")));
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("table", child);
            r.put("label", TABLE_LABEL.getOrDefault(child, child));
            r.put("column", col);
            r.put("rows", n);
            r.put("nullable", nullable);
            refs.add(r);
            total += n;
            if (!nullable) canUnlink = false;
            if (MASTER_TABLES.contains(child) || ARCHIVE_TABLES.contains(child))
                blocked.add(TABLE_LABEL.getOrDefault(child, child));
        }
        res.put("refs", refs);
        res.put("totalRows", total);
        res.put("canUnlink", canUnlink);
        res.put("blocked", blocked);
        res.put("canCascade", total > 0 && blocked.isEmpty());
        return res;
    }

    /**
     * 级联删除：从目标记录出发，沿「谁引用了我」逐层收集待删主键，再按依赖深度倒序删除。
     * 只用主键 id 列表，不再回头查父表，因此不会出现删到一半父表已不存在的问题。
     */
    private void cascadeDelete(String rootTable, long rootId) {
        Map<String, List<String[]>> edges = new LinkedHashMap<>();
        for (Map<String, Object> fk : mapper.allForeignKeys()) {
            String parent = str(fk.get("parent_table")), child = str(fk.get("child_table"));
            String col = str(fk.get("child_col"));
            if (parent == null || child == null || !TableMeta.TABLES.containsKey(parent)
                    || !TableMeta.TABLES.containsKey(child)) continue;
            TableMeta.assertColumn(child, col);
            edges.computeIfAbsent(parent, k -> new ArrayList<>()).add(new String[]{child, col});
        }
        Map<String, LinkedHashSet<Long>> ids = new LinkedHashMap<>();
        Map<String, Integer> depth = new HashMap<>();
        ids.computeIfAbsent(rootTable, k -> new LinkedHashSet<>()).add(rootId);
        depth.put(rootTable, 0);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(rootTable);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 500) {   // guard + 深度上限：防止自引用/环导致死循环
            String parent = queue.poll();
            int d = depth.getOrDefault(parent, 0);
            if (d >= 8) continue;
            List<Long> parentIds = new ArrayList<>(ids.getOrDefault(parent, new LinkedHashSet<>()));
            if (parentIds.isEmpty()) continue;
            for (String[] e : edges.getOrDefault(parent, Collections.emptyList())) {
                String child = e[0], col = e[1];
                List<Long> found = mapper.selectIdsByFk(child, col, parentIds);
                if (found.isEmpty()) continue;
                LinkedHashSet<Long> set = ids.computeIfAbsent(child, k -> new LinkedHashSet<>());
                boolean grew = set.addAll(found);
                int nd = d + 1;
                if (nd > depth.getOrDefault(child, -1)) {
                    depth.put(child, nd);
                    if (grew) queue.add(child);
                }
            }
        }
        // 双保险：即使依赖图里绕进了基础档案，也立刻回滚，绝不连锁清空全库
        for (Map.Entry<String, LinkedHashSet<Long>> e : ids.entrySet()) {
            if (!e.getKey().equals(rootTable) && MASTER_TABLES.contains(e.getKey()) && !e.getValue().isEmpty())
                throw new BizException("级联删除被拦下：依赖链包含基础档案表 "
                        + TABLE_LABEL.getOrDefault(e.getKey(), e.getKey()) + "，请先单独迁移或删除这些档案");
        }
        List<String> order = new ArrayList<>(ids.keySet());
        order.sort((a, b) -> Integer.compare(depth.getOrDefault(b, 0), depth.getOrDefault(a, 0)));
        for (String t : order) {
            if (t.equals(rootTable)) continue;
            List<Long> all = new ArrayList<>(ids.get(t));
            for (int i = 0; i < all.size(); i += 400) {
                mapper.deleteIn(t, all.subList(i, Math.min(i + 400, all.size())));
            }
        }
        if (mapper.delete(rootTable, rootId) == 0) throw new BizException("记录不存在或已被删除");
    }

    private static String refBrief(Map<String, Object> info) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) info.get("refs");
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map<String, Object> r : refs) {
            if (i++ >= 3) { sb.append(" 等"); break; }
            if (i > 1) sb.append("、");
            sb.append(r.get("label")).append(" ").append(r.get("rows")).append(" 条");
        }
        return sb.length() == 0 ? "其它业务数据" : sb.toString();
    }

    private static String blockedText(Map<String, Object> info) {
        Object b = info.get("blocked");
        if (!(b instanceof List) || ((List<?>) b).isEmpty()) return "引用中含不可删除的档案数据";
        List<String> parts = new ArrayList<>();
        for (Object o : (List<?>) b) parts.add(String.valueOf(o));
        return "引用中包含 " + String.join("、", parts);
    }

    /**
     * 解析 MySQL 的 Duplicate entry 报错：
     * - 编号类唯一键（xxx_no / match_no / apply_no …）→ 提示换编号，用户可自行修改；
     * - 业务组合唯一键（赛季+学生、赛事+队伍、场地+时段 …）→ 给出业务说明，
     *   不再误导用户「换一个编号」（这些编号由服务端生成，表单里根本没有）。
     */
    private static String duplicateMessage(String table, String action, Exception e) {
        String raw = String.valueOf(e.getMessage());
        Matcher m = Pattern.compile("for key '([^']+)'").matcher(raw);
        String key = m.find() ? m.group(1) : "";
        if (key.contains(".")) key = key.substring(key.lastIndexOf('.') + 1);
        Matcher v = Pattern.compile("Duplicate entry '([^']*)'").matcher(raw);
        String value = v.find() ? v.group(1) : "";
        boolean noColumn = key.contains("_no") || key.contains("match_no")
                || key.contains("apply_no") || key.contains("reg_no") || key.contains("cert_no");
        if (noColumn)
            return action + "失败：编号「" + value + "」已存在，请换一个编号";
        String hint = UNIQUE_HINT.get(key);
        if (hint == null) hint = key.isEmpty() ? "唯一字段冲突（表 " + table + "）" : "唯一键 " + key + " 冲突";
        return action + "失败：" + hint + "，请检查是否已提交过相同记录，不要重复提交";
    }


    private static String shortReason(Exception e) {
        String m = e.getMessage();
        if (m == null) return "请检查输入";
        int i = m.indexOf("Cause:");
        if (i >= 0) m = m.substring(i + 6);
        m = m.replaceAll("\\s+", " ").trim();
        return m.length() > 90 ? m.substring(0, 90) : m;
    }


    /** 供业务 Service 复用的计数 / 列表查询（同样走白名单） */
    public long count(String table, Map<String, Object> cond, String keyword, List<String> keywordCols) {
        TableMeta.get(table);
        return mapper.count(table, cond, keyword, keywordCols);
    }

    public List<Map<String, Object>> list(String table, Map<String, Object> cond, String keyword,
                                         List<String> keywordCols, String order, int limit, int offset) {
        TableMeta.get(table);
        return mapper.list(table, cond, keyword, keywordCols, order, limit, offset);
    }

    public static int intOf(Object o, int def) {
        if (o == null) return def;
        try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; }
    }
    public static String str(Object o) { return o == null ? null : String.valueOf(o); }
}

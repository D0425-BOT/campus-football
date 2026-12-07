package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.CrudMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.ScopeGuard;
import com.campus.football.util.TableMeta;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 通用 CRUD：40 张表统一入口，带角色数据范围过滤与字段白名单。 */
@Service
public class CrudService {
    private final CrudMapper mapper;
    private final SeasonLifecycleService seasonLifecycle;
    public CrudService(CrudMapper mapper, SeasonLifecycleService seasonLifecycle) {
        this.mapper = mapper; this.seasonLifecycle = seasonLifecycle;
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

    @Transactional
    public Map<String, Object> create(String table, Map<String, Object> data) {
        // 教练端强制本队；学院端建队强制本院（四端改进第 1 / 13 条）
        ScopeGuard.forceCreate(table, data);
        Map<String, Object> clean = cleanData(table, data, true);
        if (clean.isEmpty()) throw new BizException("请至少填写一项内容再保存");
        // 阵容走通用表格只能存草稿；正式提交必须走 /api/m08/lineup/submit 做名单与停赛校验
        if ("d32_lineup".equals(table)) clean.put("lineup_status", 0);
        // 请假提交走业务接口，审批人不能由前端指定
        if ("d30_leave".equals(table)) {
            clean.put("approve_status", 0);
            clean.remove("approver_id");
        }
        try {
            mapper.insert(table, clean);
        } catch (DuplicateKeyException e) {
            throw new BizException("新增失败：编号或唯一字段已存在，请换一个编号");
        } catch (DataIntegrityViolationException e) {
            throw new BizException("新增失败：必填项未填或数据格式不正确（" + shortReason(e) + "）");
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
        if ("d32_lineup".equals(table) && clean.containsKey("lineup_status"))
            throw new BizException("阵容提交被拦下：请先保存草稿，再到「出场阵容」页点提交并等待校验");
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
            throw new BizException("修改失败：编号或唯一字段已存在");
        } catch (DataIntegrityViolationException e) {
            throw new BizException("修改失败：数据格式不正确（" + shortReason(e) + "）");
        }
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

    @Transactional
    public void delete(String table, long id) {
        TableMeta.get(table);
        Map<String, Object> oldRow = mapper.get(table, id);
        ScopeGuard.assertOwned(table, oldRow);
        ScopeGuard.assertNotSubmitted(table, oldRow);
        try {
            int n = mapper.delete(table, id);
            if (n == 0) throw new BizException("记录不存在或已被删除");
        } catch (DataIntegrityViolationException e) {
            throw new BizException("删除失败：该记录已被其它业务数据引用（如队伍、赛程、成绩），请先删除关联数据");
        }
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

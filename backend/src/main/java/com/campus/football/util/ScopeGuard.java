package com.campus.football.util;

import com.campus.football.common.BizException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 通用增删改查的行级守卫（四端改进第 1 / 12 / 13 条 + 行级隔离加固）。
 *
 * 1) 教练端访问训练类 6 张表时，强制按登录态绑定的队伍隔离：
 *    读只返回本队，写强制写成本队，改删先校验归属；队伍号取不到时一律拒绝。
 * 2) 已提交 / 已处理的审批单（场地申请、违纪上报）提交方不得再改删，学校端退回不受限。
 * 3) 学院端建队时忽略前端传来的 college_id，强制写成登录者所属学院。
 * 4) 学生端训练打卡 / 请假按本人隔离：读只返回本人，写强制写成本人，改删先校验归属。
 * 5) 学院端通用读写队伍按本院隔离：读只返回本院，写强制本院，改删先校验归属。
 *
 * 注意：守卫只针对指定角色，学校端始终拥有全量数据权限，不受隔离影响。
 */
public final class ScopeGuard {
    private ScopeGuard() {}

    /** 教练端按队伍隔离的 5 张表（都有 team_id 列） */
    public static final Set<String> COACH_TEAM_TABLES = Set.of(
            "d28_training_plan", "d31_attendance", "d32_lineup",
            "d33_injury", "d35_review");

    /** d34_training_eval 没有 team_id，只能按 coach_id 隔离到创建它的教练本人 */
    public static final Set<String> COACH_OWN_TABLES = Set.of("d34_training_eval");

    /** 学生端按本人隔离的表（都有 user_id 列）：训练打卡、请假 */
    public static final Set<String> STUDENT_OWN_TABLES = Set.of("d29_checkin", "d30_leave");

    /** 学院端按本院隔离的表（有 college_id 列）：队伍建档 */
    public static final Set<String> COLLEGE_TABLES = Set.of("d05_team");

    /** 提交方锁定：表 -> 状态列（非 0 表示已进入审批流程） */
    private static final Map<String, String> LOCK_COLUMNS = Map.of(
            "d36_venue_apply", "approve_status",
            "d26_discipline_report", "handle_status");

    public static boolean coachGuarded(String table) {
        return AuthContext.is("COACH")
                && (COACH_TEAM_TABLES.contains(table) || COACH_OWN_TABLES.contains(table));
    }

    public static boolean studentGuarded(String table) {
        return AuthContext.is("STUDENT") && STUDENT_OWN_TABLES.contains(table);
    }

    public static boolean collegeGuarded(String table) {
        return AuthContext.is("COLLEGE") && COLLEGE_TABLES.contains(table);
    }

    /** 教练读队伍档案时只允许本队；d05_team 主键就是队伍编号，没有 team_id 列，需单独处理 */
    private static boolean coachTeamRecordGuarded(String table) {
        return AuthContext.is("COACH") && "d05_team".equals(table);
    }

    private static long myCoach() {
        Long id = AuthContext.userId();
        if (id == null || id <= 0)
            throw new BizException("当前账号没有绑定教练身份，无法维护训练数据");
        return id;
    }

    private static long myUser() {
        Long id = AuthContext.userId();
        if (id == null || id <= 0)
            throw new BizException("当前账号没有绑定学生身份，无法维护本人训练数据");
        return id;
    }

    private static long myCollege() {
        Long college = AuthContext.orgId();
        if (college == null || college <= 0)
            throw new BizException("建档被拦下：当前学院账号没有绑定学院，请联系学校端开通");
        return college;
    }

    /** 当前教练绑定的队伍编号；没有绑定直接拒绝，绝不返回 0 当作全量 */
    public static long coachTeam() {
        Long team = AuthContext.teamScope();
        if (team == null || team <= 0)
            throw new BizException("当前账号没有绑定教练队伍，无法维护训练数据，请联系学校端开通");
        return team;
    }

    /**
     * 查询条件：按登录端强制行级过滤。
     * 教练按队伍、学生按本人、学院按本院；前端偷偷传了别队/别人/别院编号时，
     * 返回不可能命中的条件（空列表），绝不把条件悄悄放宽。
     */
    public static Map<String, Object> filterQuery(String table, Map<String, Object> cond) {
        boolean coach = coachGuarded(table);
        boolean student = studentGuarded(table);
        boolean college = collegeGuarded(table);
        boolean coachTeamRecord = coachTeamRecordGuarded(table);
        if (!coach && !student && !college && !coachTeamRecord) return cond;
        Map<String, Object> out = cond == null ? new LinkedHashMap<>() : new LinkedHashMap<>(cond);
        if (coachTeamRecord) {
            long mine = coachTeam();
            Object given = out.get("id");
            boolean other = given != null && !String.valueOf(given).isBlank()
                    && !String.valueOf(mine).equals(String.valueOf(given).trim());
            out.put("id", other ? -1L : mine);
            return out;
        }
        if (coach && COACH_OWN_TABLES.contains(table)) {
            out.put("coach_id", myCoach());
            return out;
        }
        String col;
        long mine;
        if (coach) { col = "team_id"; mine = coachTeam(); }
        else if (student) { col = "user_id"; mine = myUser(); }
        else { col = "college_id"; mine = myCollege(); }
        Object given = out.get(col);
        boolean other = given != null && !String.valueOf(given).isBlank()
                && !String.valueOf(mine).equals(String.valueOf(given).trim());
        out.put(col, other ? -1L : mine);
        return out;
    }

    /** 新增：忽略前端传来的归属列，强制写成登录端本人 / 本队 / 本院 */
    public static Map<String, Object> forceCreate(String table, Map<String, Object> data) {
        if (coachTeamRecordGuarded(table))
            throw new BizException("越权操作被拦截：教练端不能新建队伍档案，请联系学院管理员建档");
        if (COACH_OWN_TABLES.contains(table) && AuthContext.is("COACH")) data.put("coach_id", myCoach());
        else if (COACH_TEAM_TABLES.contains(table) && AuthContext.is("COACH")) data.put("team_id", coachTeam());
        if (studentGuarded(table)) data.put("user_id", myUser());
        if (collegeGuarded(table)) data.put("college_id", myCollege());
        return data;
    }

    /** 修改 / 删除 / 引用体检前校验行归属 */
    public static void assertOwned(String table, Map<String, Object> row) {
        boolean coach = coachGuarded(table);
        boolean student = studentGuarded(table);
        boolean college = collegeGuarded(table);
        boolean coachTeamRecord = coachTeamRecordGuarded(table);
        if (!coach && !student && !college && !coachTeamRecord) return;
        if (row == null) throw new BizException("记录不存在或已被删除");
        if (coachTeamRecord) {
            Object owner = row.get("id");
            long mine = coachTeam();
            if (!(owner instanceof Number) || ((Number) owner).longValue() != mine)
                throw new BizException("越权操作被拦截：教练只能查看 / 维护本人执教队伍的档案");
            return;
        }
        if (coach) {
            if (COACH_OWN_TABLES.contains(table)) {
                Object owner = row.get("coach_id");
                if (!(owner instanceof Number) || ((Number) owner).longValue() != myCoach())
                    throw new BizException("越权操作被拦截：这条训练评价由其他教练维护，你只能修改本人的记录");
                return;
            }
            Object owner = row.get("team_id");
            long mine = coachTeam();
            if (!(owner instanceof Number) || ((Number) owner).longValue() != mine)
                throw new BizException("越权操作被拦截：这条记录属于其他队伍，教练只能维护本人执教的队伍");
            return;
        }
        if (student) {
            Object owner = row.get("user_id");
            long me = myUser();
            if (!(owner instanceof Number) || ((Number) owner).longValue() != me)
                throw new BizException("越权操作被拦截：这条记录属于其他学生，你只能维护本人的打卡 / 请假记录");
            return;
        }
        Object owner = row.get("college_id");
        long mine = myCollege();
        if (!(owner instanceof Number) || ((Number) owner).longValue() != mine)
            throw new BizException("越权操作被拦截：这支队伍属于其他学院，学院端只能维护本院队伍");
    }

    /** 已提交 / 已处理的单据禁止提交方改删；学校端可以退回，不受此限 */
    public static void assertNotSubmitted(String table, Map<String, Object> oldRow) {
        String col = LOCK_COLUMNS.get(table);
        if (col == null || AuthContext.is("SCHOOL")) return;
        Object v = oldRow == null ? null : oldRow.get(col);
        int status = (v instanceof Number) ? ((Number) v).intValue() : 0;
        if (status != 0)
            throw new BizException("该单据已提交 / 已处理，不能修改或删除；如需更正请联系学校端退回");
    }
}

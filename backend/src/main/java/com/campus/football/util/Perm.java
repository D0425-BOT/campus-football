package com.campus.football.util;

import com.campus.football.common.BizException;

import java.util.*;

/**
 * 五端职责权限矩阵（基线 v2）。
 *
 * 设计原则：一个业务操作只归一个端，其它端一律拒绝，学校端也不例外
 * —— 学校端是「复核 / 审批 / 裁定」方，不能代替学院端做初审。
 * 前端按同一份矩阵隐藏按钮，后端在这里做最终兜底，藏按钮不等于有权限。
 */
public final class Perm {
    private Perm() {}

    private static final Map<String, String> ROLE_NAMES = Map.of(
            "SCHOOL", "学校端", "COLLEGE", "学院端", "REFEREE", "裁判端",
            "COACH", "教练端", "STUDENT", "学生端");

    /** action -> [操作名称, 允许角色...] */
    private static final Map<String, Rule> RULES = new LinkedHashMap<>();

    private static class Rule {
        final String name;
        final List<String> roles;
        Rule(String name, String... roles) {
            this.name = name;
            this.roles = Arrays.asList(roles);
        }
    }

    private static void put(String action, String name, String... roles) {
        RULES.put(action, new Rule(name, roles));
    }

    static {
        // 报名与资格审核：主教练代本队球员报名申请 → 学院初审 → 学校复核 → 主教练报送名单 → 学校审批
        put("qual.apply",          "主教练代球员提交资格申请", "COACH");
        put("qual.collegeReview",  "学院资格初审",     "COLLEGE");
        put("qual.schoolReview",   "学校资格复核",     "SCHOOL");
        put("roster.add",          "主教练添加名单球员", "COACH");
        put("reg.submit",          "主教练报送参赛名单", "COACH");
        put("reg.approve",         "参赛名单审批",     "SCHOOL");

        // 赛事发布与报名：两级下发（学校发布 → 学院管理员转发 → 主教练报名）
        put("event.publish",       "发布赛事开放报名", "SCHOOL");
        put("event.forward",       "学院转发赛事报名给本院主教练", "COLLEGE");

        // 编排与赛程发布
        put("sch.validate",        "编排三约束校验",   "SCHOOL");
        put("sch.draw",            "抽签编排",         "SCHOOL");
        put("sch.publish",         "发布赛程",         "SCHOOL");
        put("sch.assign",          "裁判指派",         "SCHOOL");

        // 赛况与成绩：裁判录赛况 → 学院核对确认 → 学校审核公示归档
        // 需求（图1-15/1-26/CJ-006）：学院端核对比分与判罚后确认，学校端再做公示与归档
        put("score.record",        "赛况比分录入",     "REFEREE");
        put("score.confirm",       "学院成绩核对确认", "COLLEGE");
        put("score.transition",    "成绩审核流转",     "SCHOOL");
        put("score.publicity",     "成绩公示发布",     "SCHOOL");
        put("score.rollback",      "成绩回退撤销公示", "SCHOOL");

        // 纪律与申诉：裁判录判罚，学生提申诉，学校作裁定
        put("disc.card",           "红黄牌判罚录入",   "REFEREE");
        put("disc.appeal",         "提交申诉",         "STUDENT");
        put("disc.verdict",        "申诉受理裁定",     "SCHOOL");

        // 裁判端执裁管理（二层 DFD P16—P18）
        put("ref.task",            "执裁任务确认与变更", "REFEREE");
        put("ref.precheck",        "赛前名单与停赛核对", "REFEREE");
        put("ref.event",           "比赛事件录入",       "REFEREE");
        put("ref.abnormal",        "异常事件上报",       "REFEREE");
        put("ref.recordsheet",     "记录单生成签报送",   "REFEREE");

        // 四端改进新增操作（仍在现有五端职责内，不引入新角色）
        put("leave.approve",       "学生请假审批",       "COACH");
        put("att.recalc",          "训练出勤汇总",       "COACH");
        put("lineup.submit",       "出场阵容提交与撤回", "COACH");
        put("abnormal.verdict",    "异常中止比赛裁定",   "SCHOOL");
        put("score.modify",        "比分修改",           "REFEREE");
        // 账号注销留存（图 1-7）：只置状态不删数据，学校端专用
        put("account.logout",      "账号注销（保留历史数据）", "SCHOOL");
        // 违纪跨院转交（图 1-28）：学校发起转交、接收学院核查
        put("disc.transfer",       "违纪案件跨院转交",   "SCHOOL");
        put("disc.check",          "违纪案件跨院核查",   "COLLEGE");
    }

    /**
     * 仅学校端可读的敏感表：
     * - 账号哈希、角色授权、规则阈值、全局统计、申诉裁定：防止拖库拿到密码哈希与手机号；
     * - 消息 / 待办（d37_message、d38_todo）：带 receiver_id，属于个人数据。各端通过专用接口
     *   /api/messages 与 /api/query/todos 按接收人隔离查看，通用表格不得开放全表，否则学生
     *   可读到发给所有人的待办与消息（实测可越过消息中心的本人隔离）。
     */
    private static final Set<String> SCHOOL_ONLY_READ = Set.of(
            "d01_account", "d02_user_role", "d03_permission", "d09_rule", "d40_statistics",
            "d24_appeal", "d25_verdict", "d37_message", "d38_todo");

    /**
     * 通用读接口鉴权：敏感表只允许学校端读取。
     * 学生/学院/裁判/教练读这些表一律拦截，避免拖库拿到密码哈希与手机号，
     * 或越过消息中心 / 待办首页的按接收人隔离。
     */
    public static void requireRead(String table) {
        if (SCHOOL_ONLY_READ.contains(table) && !"SCHOOL".equals(AuthContext.roleCode()))
            throw new BizException("越权读取被拦截：「" + table + "」仅学校端可查看");
    }

    /** 校验当前登录端是否有权执行该操作，越权直接抛业务异常（返回 400 中文提示）。 */
    public static void require(String action) {
        Rule r = RULES.get(action);
        if (r == null) throw new BizException("未登记的操作：" + action);
        String mine = AuthContext.roleCode();
        if (r.roles.contains(mine)) return;
        String allowed = String.join(" / ", r.roles.stream().map(x -> ROLE_NAMES.getOrDefault(x, x)).toList());
        String current = ROLE_NAMES.getOrDefault(mine, "未知角色");
        throw new BizException("越权操作被拦截：「" + r.name + "」只能由 " + allowed
                + " 执行，当前登录的是 " + current + "。");
    }

    /** 表 -> 允许写的端（依据二层 DFD 的五端父处理与业务流程图的泳道） */
    private static final Map<String, List<String>> TABLE_ROLES = new LinkedHashMap<>();
    private static void allow(String table, String... roles) {
        TABLE_ROLES.put(table, Arrays.asList(roles));
    }
    static {
        // 学校端 P2 赛季规程与基础数据维护、P8 公告发布
        for (String t : new String[]{
                "d01_account", "d02_user_role", "d03_permission", "d04_college", "d06_venue",
                "d07_referee", "d08_season", "d09_rule", "d10_event", "d27_attachment",
                "d37_message", "d38_todo", "d39_notice", "d40_statistics"}) allow(t, "SCHOOL");

        // 学院端 P9 本院队伍建档与备案 / 学校端 P2 基础数据维护
        allow("d05_team", "SCHOOL", "COLLEGE");
        // 学院端 P14 违纪上报（图 1-27） / 学校端 P7 受理他院事件与案件复核
        allow("d26_discipline_report", "COLLEGE", "SCHOOL");
        // 学院端 P13 训练场地申请（图 1-24） / 学校端 P6 训练场地审批
        allow("d36_venue_apply", "COLLEGE", "SCHOOL");
        // 学生端 P26 训练打卡（图 1-43）：打卡必须本人完成，教练只能看汇总，不能代打卡 / 改时间
        allow("d29_checkin", "STUDENT");
        // 请假提交走学生业务接口、审批走教练业务接口，两端都不开放通用改写
        // （防止学生自己把 approve_status 改成通过，或教练改字段却不写 approver_id）
        // 出勤汇总由教练点「从打卡重新汇总」生成，不再手填；学院端 P13 仍可维护本院汇总
        allow("d31_attendance", "COLLEGE");

        // 教练端 P19 出场阵容提交、P21 训练计划与队员状态管理
        for (String t : new String[]{
                "d28_training_plan", "d32_lineup", "d33_injury",
                "d34_training_eval", "d35_review"}) allow(t, "COACH");
    }

    private static String roleText(List<String> roles) {
        return String.join(" / ", roles.stream().map(x -> ROLE_NAMES.getOrDefault(x, x)).toList());
    }

    /**
     * 通用增删改查的写权限。
     * 业务核心表（报名 / 赛程 / 成绩 / 判罚 / 停赛 / 申诉等，d11—d25）不在此表中，
     * 一律禁止通用写，必须走对应的业务流程接口，避免绕过基线 v2 的规则校验。
     */
    public static void requireWrite(String table) {
        List<String> roles = TABLE_ROLES.get(table);
        if (roles == null || roles.isEmpty())
            throw new BizException("该表不允许用通用增删改查直接改写：业务数据必须走对应的业务流程接口，"
                    + "否则会绕过名单人数、编排约束、成绩六态等规则校验。");
        String mine = AuthContext.roleCode();
        if (!roles.contains(mine))
            throw new BizException("越权操作被拦截：「" + table + "」只能由 " + roleText(roles)
                    + " 维护，当前登录的是 " + ROLE_NAMES.getOrDefault(mine, "未知角色") + "。");
    }

    /** 供前端展示当前端可否写某张表（语义与 requireWrite 一致） */
    public static boolean canWrite(String table) {
        List<String> roles = TABLE_ROLES.get(table);
        return roles != null && roles.contains(AuthContext.roleCode());
    }
}

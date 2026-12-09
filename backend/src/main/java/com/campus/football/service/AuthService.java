package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.AuthMapper;
import com.campus.football.util.AuthContext;
import com.campus.football.util.Perm;
import com.campus.football.util.PasswordUtil;
import com.campus.football.util.TokenManager;
import org.springframework.stereotype.Service;

import java.util.*;

/** 登录鉴权 + 按角色生成菜单（菜单码来自 d03_permission） */
@Service
public class AuthService {
    private final AuthMapper authMapper;
    private final TokenManager tokenManager;
    public AuthService(AuthMapper authMapper, TokenManager tokenManager) {
        this.authMapper = authMapper; this.tokenManager = tokenManager;
    }

    /** 菜单注册表：code -> [名称, 前端路由, 图标, 排序] */
    private static final Map<String, String[]> MENUS = new LinkedHashMap<>();
    static {
        MENUS.put("M00_HOME",       new String[]{"待办首页", "/home", "HomeFilled", "0"});
        MENUS.put("M01_AUTH",       new String[]{"账号与权限", "/base/account", "User", "1"});
        MENUS.put("M02_BASE",       new String[]{"赛季与基础数据", "/base/season", "Calendar", "2"});
        MENUS.put("M03_REGISTER",   new String[]{"报名与资格审核", "/reg/apply", "EditPen", "3"});
        MENUS.put("M04_SCHEDULE",   new String[]{"编排与赛程发布", "/schedule/arrange", "Grid", "4"});
        MENUS.put("M05_REFEREE",    new String[]{"执裁与赛况录入", "/ref/task", "Stamp", "5"});
        MENUS.put("M06_SCORE",      new String[]{"成绩审核与公示", "/score/flow", "Trophy", "6"});
        MENUS.put("M07_DISCIPLINE", new String[]{"纪律停赛与申诉", "/disc/card", "WarnTriangleFilled", "7"});
        MENUS.put("M08_TRAINING",   new String[]{"训练与阵容", "/train/plan", "Basketball", "8"});
        MENUS.put("M09_MY",         new String[]{"我的信息", "/my/profile", "UserFilled", "9"});
        MENUS.put("M10_QUERY",      new String[]{"赛事查询与榜单", "/query/schedule", "Search", "10"});
        MENUS.put("M11_DASHBOARD",  new String[]{"数据看板", "/dashboard", "DataLine", "11"});
        MENUS.put("M12_NOTICE",     new String[]{"通知公告", "/notice/list", "Bell", "12"});
        MENUS.put("M13_VENUE_APPROVE", new String[]{"训练场地审批", "/venue/approve", "Document", "13"});
        MENUS.put("M14_COLLEGE_COORD", new String[]{"学院业务总览", "/college/coord", "Tickets", "14"});
        MENUS.put("M15_STU_ATTEND",   new String[]{"训练出勤总览", "/stu/attend", "Calendar", "15"});
        MENUS.put("M16_SYS_SUPPORT",  new String[]{"系统支撑与闭环", "/sys/support", "Tools", "16"});
        MENUS.put("M17_MESSAGE",      new String[]{"消息中心", "/message/list", "ChatDotRound", "17"});
        MENUS.put("M18_REPORT",       new String[]{"报表中心", "/report", "Files", "18"});
    }

    /** 每个角色额外可见的公共菜单（除 d03_permission 里配的） */
    private static final List<String> PUBLIC_MENUS = Arrays.asList(
            "M00_HOME", "M10_QUERY", "M11_DASHBOARD", "M12_NOTICE", "M09_MY", "M17_MESSAGE");

    /**
     * 各端侧边栏顺序：工作台 → 本端核心业务（按办理先后）→ 查询统计 → 个人 / 消息。
     * 不再用全局 sort 一把排，否则核心业务会被公共菜单挤到后面。
     */
    private static final Map<String, List<String>> ROLE_MENU_ORDER = new LinkedHashMap<>();
    static {
        ROLE_MENU_ORDER.put("SCHOOL", Arrays.asList(
                "M00_HOME", "M02_BASE", "M03_REGISTER", "M04_SCHEDULE", "M06_SCORE",
                "M07_DISCIPLINE", "M13_VENUE_APPROVE", "M10_QUERY", "M11_DASHBOARD", "M18_REPORT",
                "M01_AUTH", "M16_SYS_SUPPORT", "M12_NOTICE", "M17_MESSAGE", "M09_MY"));
        ROLE_MENU_ORDER.put("COLLEGE", Arrays.asList(
                "M00_HOME", "M03_REGISTER", "M14_COLLEGE_COORD", "M06_SCORE",
                "M10_QUERY", "M11_DASHBOARD", "M12_NOTICE", "M17_MESSAGE", "M09_MY"));
        ROLE_MENU_ORDER.put("REFEREE", Arrays.asList(
                "M00_HOME", "M05_REFEREE", "M10_QUERY", "M11_DASHBOARD",
                "M12_NOTICE", "M17_MESSAGE", "M09_MY"));
        ROLE_MENU_ORDER.put("COACH", Arrays.asList(
                "M00_HOME", "M03_REGISTER", "M08_TRAINING", "M10_QUERY", "M11_DASHBOARD",
                "M12_NOTICE", "M17_MESSAGE", "M09_MY"));
        ROLE_MENU_ORDER.put("STUDENT", Arrays.asList(
                "M00_HOME", "M15_STU_ATTEND", "M07_DISCIPLINE",
                "M10_QUERY", "M11_DASHBOARD", "M12_NOTICE", "M17_MESSAGE", "M09_MY"));
    }

    /* ===== 登录失败锁定（需求分析 P1 业务规则：连续失败 5 次锁定 30 分钟） =====
       轻量实现：状态只放内存，不落库、不改表结构；后端重启即解除，避免演示账号被永久锁死。 */
    private static final int  MAX_FAIL   = 5;
    private static final long LOCK_MILLS = 30 * 60 * 1000L;
    private static final Map<String, Integer> FAIL_COUNT = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, Long>    LOCK_UNTIL = new java.util.concurrent.ConcurrentHashMap<>();

    /* ===== 注册（图 1-1 用户注册与登录流程） ===== */

    /** 注册只授予「学生球员」角色；教练、裁判、学院管理员须由学校端开通（需求分析 P1 业务规则） */
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> register(String accountNo, String userName, String phone, String password) {
        accountNo = accountNo == null ? "" : accountNo.trim();
        userName  = userName  == null ? "" : userName.trim();
        phone     = phone     == null ? "" : phone.trim();

        if (!accountNo.matches("^[A-Za-z0-9]{6,20}$"))
            throw new BizException("注册被拦下：学号/工号须为 6–20 位字母或数字");
        if (userName.length() < 2 || userName.length() > 20)
            throw new BizException("注册被拦下：姓名须为 2–20 个字符");
        if (!phone.matches("^1[3-9]\\d{9}$"))
            throw new BizException("注册被拦下：手机号格式不正确（须为 11 位有效手机号）");
        checkPassword(password);
        if (authMapper.countByAccountNo(accountNo) > 0)
            throw new BizException("注册被拦下：该学号/工号已注册，请直接登录或找回密码");
        if (authMapper.countByPhone(phone) > 0)
            throw new BizException("注册被拦下：该手机号已被其他账号绑定");

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("accountNo", accountNo);
        row.put("userName", userName);
        row.put("phone", phone);
        row.put("passwordHash", PasswordUtil.encode(password));
        row.put("orgId", null);
        authMapper.insertAccount(row);
        long newId = ((Number) row.get("id")).longValue();
        authMapper.insertStudentRole(newId);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", newId);
        res.put("account_no", accountNo);
        res.put("user_name", userName);
        res.put("role_code", "STUDENT");
        res.put("role_name", "学生球员");
        res.put("tip", "注册成功，已授予「学生球员」角色；教练、裁判、管理员角色需由学校端开通");
        return res;
    }

    /** 找回密码：演示环境不接短信网关，改为校验「学号/工号 + 绑定手机号」是否一致 */
    public void resetPassword(String accountNo, String phone, String newPassword) {
        accountNo = accountNo == null ? "" : accountNo.trim();
        phone     = phone     == null ? "" : phone.trim();
        if (accountNo.isEmpty() || phone.isEmpty())
            throw new BizException("请填写学号/工号与注册时绑定的手机号");
        checkPassword(newPassword);
        Map<String, Object> u = authMapper.findByAccountAndPhone(accountNo, phone);
        if (u == null)
            throw new BizException("重置被拦下：学号/工号与手机号不匹配，无法验证身份");
        long uid = ((Number) u.get("id")).longValue();
        authMapper.updatePassword(uid, PasswordUtil.encode(newPassword));
        tokenManager.revokeUser(uid);   // 改密码后旧令牌全部失效，防止改密后他人继续用旧会话
        FAIL_COUNT.remove(accountNo);
        LOCK_UNTIL.remove(accountNo);
    }

    /** 密码规则：8–32 位且同时包含字母与数字 */
    private void checkPassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 32)
            throw new BizException("密码须为 8–32 位");
        boolean hasLetter = password.matches(".*[A-Za-z].*");
        boolean hasDigit  = password.matches(".*\\d.*");
        if (!hasLetter || !hasDigit)
            throw new BizException("密码须同时包含字母与数字");
    }

    /* ===== 学校端开通角色（M01 账号与身份：注册只给学生，教练/裁判/管理员由学校端开通） ===== */

    private static final Map<String, String> ROLE_NAMES = Map.of(
            "SCHOOL", "学校管理员", "COLLEGE", "学院负责人",
            "REFEREE", "裁判员", "COACH", "教练员", "STUDENT", "学生球员");

    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> grantRole(String accountNo, String roleCode, Long scopeId) {
        String current = AuthContext.roleCode();
        if (!"SCHOOL".equals(current))
            throw new BizException("越权操作被拦截：「角色开通」只能由 学校端 执行，当前登录的是 "
                    + ROLE_NAMES.getOrDefault(current, current) + "。");
        accountNo = accountNo == null ? "" : accountNo.trim();
        roleCode  = roleCode  == null ? "" : roleCode.trim().toUpperCase();

        int roleId, scopeType;
        long finalScope;
        switch (roleCode) {
            case "SCHOOL":   roleId = 1; scopeType = 1; finalScope = 0; break;
            case "COLLEGE":  roleId = 2; scopeType = 2;
                if (scopeId == null || scopeId <= 0) throw new BizException("开通学院负责人须指定所属学院（scopeId 为学院 ID）");
                finalScope = scopeId; break;
            case "COACH":    roleId = 4; scopeType = 3;
                if (scopeId == null || scopeId <= 0) throw new BizException("开通教练员须指定所属队伍（scopeId 为队伍 ID）");
                finalScope = scopeId; break;
            case "REFEREE":  roleId = 3; scopeType = 4; finalScope = -1; break;
            case "STUDENT":  roleId = 5; scopeType = 4; finalScope = -1; break;
            default:
                throw new BizException("角色码不合法，只能是 SCHOOL / COLLEGE / REFEREE / COACH / STUDENT");
        }

        Map<String, Object> acc = authMapper.findIdByAccountNo(accountNo);
        if (acc == null) throw new BizException("账号不存在：" + accountNo);
        long userId = ((Number) acc.get("id")).longValue();
        if (finalScope == -1) finalScope = userId;   // 裁判/学生按个人维度授权

        // 防止把最后一个学校管理员降级，导致系统无人可管
        Object dr = acc.get("default_role");
        boolean isSchoolNow = dr != null && ((Number) dr).intValue() == 1;
        if (!"SCHOOL".equals(roleCode) && isSchoolNow && authMapper.countOtherSchoolAdmins(userId) == 0)
            throw new BizException("开通被拦下：该账号是系统中唯一的学校管理员，不能改为其他角色");

        authMapper.deleteUserRoles(userId);
        authMapper.insertRole(userId, roleId, roleCode, scopeType, finalScope);
        authMapper.updateDefaultRole(userId, roleId);
        tokenManager.revokeUser(userId);   // 角色/归属变更后旧令牌立即失效，须重新登录拿新权限
        // 学院负责人的数据范围取自账号表 org_id（collegeScope() 读的是它），必须同步写入，
        // 否则该账号登录后 collegeScope() 返回 0 → 看到全部学院的数据（水平越权）。
        if ("COLLEGE".equals(roleCode)) authMapper.updateOrgId(userId, finalScope);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user_id", userId);
        res.put("account_no", accountNo);
        res.put("role_code", roleCode);
        res.put("role_name", ROLE_NAMES.get(roleCode));
        res.put("scope_type", scopeType);
        res.put("scope_id", finalScope);
        return res;
    }

    public Map<String, Object> login(String accountNo, String password) {
        if (accountNo == null || accountNo.trim().isEmpty())
            throw new BizException("请输入学号 / 工号");
        if (password == null || password.isEmpty())
            throw new BizException("请输入密码");
        // 先查是否处于锁定期
        Long until = LOCK_UNTIL.get(accountNo);
        if (until != null) {
            long left = until - System.currentTimeMillis();
            if (left > 0) {
                long mins = Math.max(1, left / 60000);
                throw new BizException("账号因连续登录失败已被锁定，请 " + mins + " 分钟后再试");
            }
            LOCK_UNTIL.remove(accountNo);
            FAIL_COUNT.remove(accountNo);
        }

        Map<String, Object> u = authMapper.findByAccountNo(accountNo);
        if (u == null) throw new BizException("账号不存在");
        if (u.get("account_status") != null && ((Number) u.get("account_status")).intValue() != 1) {
            int st = ((Number) u.get("account_status")).intValue();
            throw new BizException(st == 2 ? "账号已注销，不能登录；历史数据仍完整保留"
                    : "账号已被冻结，请联系学校管理员");
        }
        if (!PasswordUtil.matches(password, (String) u.get("password_hash"))) {
            int n = FAIL_COUNT.merge(accountNo, 1, Integer::sum);
            if (n >= MAX_FAIL) {
                FAIL_COUNT.remove(accountNo);
                LOCK_UNTIL.put(accountNo, System.currentTimeMillis() + LOCK_MILLS);
                throw new BizException("账号或密码错误，已连续失败 " + n + " 次，账号锁定 30 分钟");
            }
            throw new BizException("账号或密码错误，还可尝试 " + (MAX_FAIL - n) + " 次");
        }
        FAIL_COUNT.remove(accountNo);
        LOCK_UNTIL.remove(accountNo);
        u.remove("password_hash");
        long id = ((Number) u.get("id")).longValue();
        authMapper.touchLogin(id);
        String token = tokenManager.issue(u);

        String roleCode = (String) u.get("role_code");
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("token", token);
        res.put("user", u);
        res.put("menus", menusOf(roleCode));
        return res;
    }

    public List<Map<String, Object>> menusOf(String roleCode) {
        Set<String> codes = new LinkedHashSet<>(PUBLIC_MENUS);
        if (roleCode != null) {
            try { codes.addAll(authMapper.menuCodes(roleCode)); } catch (Exception ignored) {}
        }
        // 菜单完全由 d03_permission 驱动（按二层 DFD 的 P1—P28 五端分组分配），
        // 学校端也不再全量下发：P16—P18 属裁判端、P19—P22 属教练端，不应出现在学校端菜单里。
        List<Map<String, Object>> list = new ArrayList<>();
        for (String code : codes) {
            String[] m = MENUS.get(code);
            if (m == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("menu_code", code);
            item.put("menu_name", m[0]);
            item.put("path", m[1]);
            item.put("icon", m[2]);
            item.put("sort", Integer.parseInt(m[3]));
            list.add(item);
        }
        List<String> order = roleCode == null ? null : ROLE_MENU_ORDER.get(roleCode);
        if (order == null || order.isEmpty()) {
            list.sort(Comparator.comparingInt(o -> ((Number) o.get("sort")).intValue()));
            return list;
        }
        // 按角色指定的业务顺序输出；未在顺序表里的菜单（后续新增）追加在末尾，不至于丢失
        Map<String, Map<String, Object>> byCode = new LinkedHashMap<>();
        for (Map<String, Object> item : list) byCode.put(String.valueOf(item.get("menu_code")), item);
        List<Map<String, Object>> ordered = new ArrayList<>();
        for (String code : order) {
            Map<String, Object> item = byCode.remove(code);
            if (item != null) ordered.add(item);
        }
        for (Map<String, Object> rest : byCode.values()) ordered.add(rest);
        return ordered;
    }

    public Map<String, Object> profile() {
        Long id = AuthContext.userId();
        if (id == null) throw new BizException(401, "未登录");
        return authMapper.profile(id);
    }

    /**
     * 账号注销（图 1-7）：只把状态置为「已注销」并记时间原因，不删除账号行。
     * 历史成绩、判罚、名单、申诉等数据都外键引用该账号，删行会断链；注销后账号不能登录，
     * 但历史数据完整留存，正是「注销与数据留存」的口径。
     */
    public Map<String, Object> logoutAccount(String accountNo, String reason) {
        Perm.require("account.logout");
        if (accountNo == null || accountNo.isBlank()) throw new BizException("请填写要注销的账号");
        Map<String, Object> acc = authMapper.findByAccountNo(accountNo.trim());
        if (acc == null) throw new BizException("找不到账号「" + accountNo + "」，请核对账号后重试");
        long id = ((Number) acc.get("id")).longValue();
        int status = acc.get("account_status") == null ? 1 : ((Number) acc.get("account_status")).intValue();
        if (status == 2) throw new BizException("该账号已注销，无需重复操作");
        String why = (reason == null || reason.isBlank()) ? "管理员注销" : reason.trim();
        if (why.length() < 2) throw new BizException("注销原因请写得具体些（至少 2 个字）");
        authMapper.logoutAccount(id, why);
        tokenManager.revokeUser(id);   // 注销后该账号的所有令牌立即失效
        return Map.of("account_no", accountNo.trim(), "user_name",
                String.valueOf(acc.getOrDefault("user_name", "")), "logout_reason", why);
    }
}

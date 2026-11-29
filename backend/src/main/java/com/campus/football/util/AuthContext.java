package com.campus.football.util;

import java.util.Map;

public final class AuthContext {
    private static final ThreadLocal<Map<String, Object>> HOLDER = new ThreadLocal<>();
    private AuthContext() {}
    public static void set(Map<String, Object> u) { HOLDER.set(u); }
    public static Map<String, Object> get() { return HOLDER.get(); }
    public static void clear() { HOLDER.remove(); }
    public static Long userId() {
        Map<String, Object> u = get();
        if (u == null || u.get("id") == null) return null;
        return ((Number) u.get("id")).longValue();
    }
    public static Long roleId() {
        Map<String, Object> u = get();
        if (u == null || u.get("role_id") == null) return null;
        return ((Number) u.get("role_id")).longValue();
    }
    public static String roleCode() {
        Map<String, Object> u = get();
        return u == null ? null : (String) u.get("role_code");
    }
    public static Long orgId() {
        Map<String, Object> u = get();
        if (u == null || u.get("org_id") == null) return null;
        return ((Number) u.get("org_id")).longValue();
    }
    /** 数据范围编号：教练端 scope_type=3 时为队伍编号，裁判/学生 scope_type=4 时为本人编号 */
    public static Long scopeId() {
        Map<String, Object> u = get();
        if (u == null || u.get("scope_id") == null) return null;
        return ((Number) u.get("scope_id")).longValue();
    }
    /** 当前端的学院过滤值：学院端返回本院编号，其余返回 0（不过滤） */
    public static long collegeScope() {
        return is("COLLEGE") && orgId() != null ? orgId() : 0L;
    }
    /** 当前端的本人过滤值：学生端返回本人编号，其余返回 0（不过滤） */
    public static long userScope() {
        return is("STUDENT") && userId() != null ? userId() : 0L;
    }
    /** 当前端的队伍过滤值：教练端返回本队编号，其余返回 0（不过滤） */
    public static long teamScope() {
        return is("COACH") && scopeId() != null ? scopeId() : 0L;
    }
    public static boolean is(String... codes) {
        String mine = roleCode();
        if (mine == null) return false;
        for (String c : codes) if (mine.equals(c)) return true;
        return false;
    }
    /** 学校端拥有全部数据权限；其它端按学院/本人范围过滤 */
    public static boolean allScope() { return is("SCHOOL"); }
}

package com.campus.football.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

public interface AuthMapper {

    @Select("SELECT a.id, a.account_no, a.user_name, a.phone, a.password_hash, a.default_role, a.org_id, "
            + "a.account_status, r.role_code, r.role_id, r.scope_type, r.scope_id "
            + "FROM d01_account a LEFT JOIN d02_user_role r ON r.user_id = a.id "
            + "WHERE a.account_no = #{accountNo} LIMIT 1")
    Map<String, Object> findByAccountNo(@Param("accountNo") String accountNo);

    @Select("SELECT DISTINCT menu_code FROM d03_permission WHERE role_code = #{roleCode} ORDER BY menu_code")
    List<String> menuCodes(@Param("roleCode") String roleCode);

    @Select("SELECT id, account_no, user_name, phone, default_role, org_id, account_status, last_login_time "
            + "FROM d01_account WHERE id = #{id}")
    Map<String, Object> profile(@Param("id") long id);

    /**
     * 会话身份核对（图 1-1 / 1-7）：每条请求拿它校验令牌快照是否已过期。
     * 账号被注销 / 冻结，或角色被改派后，即使业务接口没主动撤销令牌，这里也会立即拦下。
     */
    @Select("SELECT a.id, a.account_status, r.role_code, r.scope_id, r.scope_type, a.org_id "
            + "FROM d01_account a LEFT JOIN d02_user_role r ON r.user_id = a.id "
            + "WHERE a.id = #{id} LIMIT 1")
    Map<String, Object> sessionOf(@Param("id") long id);

    @Update("UPDATE d01_account SET last_login_time = NOW() WHERE id = #{id}")
    int touchLogin(@Param("id") long id);

    /* ===== 注册与找回密码（P1 账号登录与身份权限校验） ===== */

    @Select("SELECT COUNT(*) FROM d01_account WHERE account_no = #{accountNo}")
    int countByAccountNo(@Param("accountNo") String accountNo);

    @Select("SELECT COUNT(*) FROM d01_account WHERE phone = #{phone}")
    int countByPhone(@Param("phone") String phone);

    /** 注册：只写入基础账号字段，角色一律由服务端固定为学生球员，不接受客户端指定 */
    @Insert("INSERT INTO d01_account (account_no, user_name, phone, password_hash, default_role, org_id, account_status) "
            + "VALUES (#{accountNo}, #{userName}, #{phone}, #{passwordHash}, 5, #{orgId}, 1)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAccount(Map<String, Object> row);

    @Insert("INSERT INTO d02_user_role (user_id, role_id, role_code, scope_type, scope_id) "
            + "VALUES (#{userId}, 5, 'STUDENT', 4, #{userId})")
    int insertStudentRole(@Param("userId") long userId);

    @Select("SELECT id, account_no, user_name, phone FROM d01_account "
            + "WHERE account_no = #{accountNo} AND phone = #{phone} LIMIT 1")
    Map<String, Object> findByAccountAndPhone(@Param("accountNo") String accountNo, @Param("phone") String phone);

    @Update("UPDATE d01_account SET password_hash = #{hash}, update_time = NOW() WHERE id = #{id}")
    int updatePassword(@Param("id") long id, @Param("hash") String hash);

    /* ===== 学校端开通角色（M01 账号与身份：教练/裁判/管理员须由学校端开通） ===== */

    @Select("SELECT id, account_no, user_name, default_role FROM d01_account WHERE account_no = #{accountNo} LIMIT 1")
    Map<String, Object> findIdByAccountNo(@Param("accountNo") String accountNo);

    @Update("UPDATE d01_account SET default_role = #{roleId}, update_time = NOW() WHERE id = #{userId}")
    int updateDefaultRole(@Param("userId") long userId, @Param("roleId") int roleId);

    /** 学院负责人的归属学院写入账号表，供 collegeScope() 数据范围过滤使用 */
    @Update("UPDATE d01_account SET org_id = #{orgId}, update_time = NOW() WHERE id = #{userId}")
    int updateOrgId(@Param("userId") long userId, @Param("orgId") Long orgId);

    @Delete("DELETE FROM d02_user_role WHERE user_id = #{userId}")
    int deleteUserRoles(@Param("userId") long userId);

    @Insert("INSERT INTO d02_user_role (user_id, role_id, role_code, scope_type, scope_id) "
            + "VALUES (#{userId}, #{roleId}, #{roleCode}, #{scopeType}, #{scopeId})")
    int insertRole(@Param("userId") long userId, @Param("roleId") int roleId,
                   @Param("roleCode") String roleCode, @Param("scopeType") int scopeType,
                   @Param("scopeId") long scopeId);

    @Select("SELECT COUNT(*) FROM d02_user_role WHERE role_code = 'SCHOOL' AND user_id <> #{userId}")
    int countOtherSchoolAdmins(@Param("userId") long userId);

    /** 账号注销：只改状态与时间，不删除账号行，历史成绩/判罚/名单数据全部保留 */
    @Update("UPDATE d01_account SET account_status = 2, logout_time = NOW(), logout_reason = #{reason}, "
            + "update_time = NOW() WHERE id = #{userId} AND account_status <> 2")
    int logoutAccount(@Param("userId") long userId, @Param("reason") String reason);

    /**
     * 外键翻译专用的账号名称字典：只取 id / 姓名 / 角色三列，
     * 不含 password_hash、phone、org_id 等敏感字段，且限定启用账号与 500 条上限。
     * 供 /api/ref/accounts 使用；通用读接口 /api/data/d01_account 仍由 Perm.requireRead 保护。
     */
    @Select("SELECT id, user_name, default_role FROM d01_account "
            + "WHERE account_status = 1 ORDER BY id LIMIT 500")
    List<Map<String, Object>> accountNames();
}

package com.campus.football.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

/** 40 张表的通用 CRUD（Dynamic SQL Provider），业务规则由各模块 Service 负责。 */
public interface CrudMapper {

    @SelectProvider(type = CrudSqlProvider.class, method = "count")
    long count(@Param("table") String table, @Param("cond") Map<String, Object> cond,
               @Param("keyword") String keyword, @Param("keywordCols") List<String> keywordCols);

    @SelectProvider(type = CrudSqlProvider.class, method = "list")
    List<Map<String, Object>> list(@Param("table") String table, @Param("cond") Map<String, Object> cond,
                                   @Param("keyword") String keyword, @Param("keywordCols") List<String> keywordCols,
                                   @Param("order") String order, @Param("limit") int limit, @Param("offset") int offset);

    @SelectProvider(type = CrudSqlProvider.class, method = "get")
    Map<String, Object> get(@Param("table") String table, @Param("id") long id);

    @InsertProvider(type = CrudSqlProvider.class, method = "insert")
    int insert(@Param("table") String table, @Param("data") Map<String, Object> data);

    @UpdateProvider(type = CrudSqlProvider.class, method = "update")
    int update(@Param("table") String table, @Param("id") long id, @Param("data") Map<String, Object> data);

    @DeleteProvider(type = CrudSqlProvider.class, method = "delete")
    int delete(@Param("table") String table, @Param("id") long id);

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();


    /* ===== 删除前引用体检 / 受控删除专用（表名、列名由 TableMeta 白名单二次校验） ===== */

    /** 查出所有引用目标表的外键：子表、外键列、该列是否允许 NULL */
    @Select("SELECT k.TABLE_NAME AS child_table, k.COLUMN_NAME AS child_col, c.IS_NULLABLE AS is_nullable "
            + "FROM information_schema.KEY_COLUMN_USAGE k "
            + "JOIN information_schema.COLUMNS c ON c.TABLE_SCHEMA = k.TABLE_SCHEMA "
            + "  AND c.TABLE_NAME = k.TABLE_NAME AND c.COLUMN_NAME = k.COLUMN_NAME "
            + "WHERE k.TABLE_SCHEMA = DATABASE() AND k.REFERENCED_TABLE_NAME = #{table} "
            + "ORDER BY k.TABLE_NAME, k.COLUMN_NAME")
    List<Map<String, Object>> childRefs(@Param("table") String table);

    /** 全库外键清单，用于在 Java 侧构建「谁引用了我」的依赖图（级联删除按叶子→根执行） */
    @Select("SELECT k.TABLE_NAME AS child_table, k.COLUMN_NAME AS child_col, "
            + "k.REFERENCED_TABLE_NAME AS parent_table, k.REFERENCED_COLUMN_NAME AS parent_col "
            + "FROM information_schema.KEY_COLUMN_USAGE k "
            + "WHERE k.TABLE_SCHEMA = DATABASE() AND k.REFERENCED_TABLE_NAME IS NOT NULL")
    List<Map<String, Object>> allForeignKeys();

    @SelectProvider(type = CrudSqlProvider.class, method = "countByFk")
    long countByFk(@Param("table") String table, @Param("col") String col, @Param("id") long id);

    @SelectProvider(type = CrudSqlProvider.class, method = "selectIdsByFk")
    List<Long> selectIdsByFk(@Param("table") String table, @Param("col") String col,
                             @Param("ids") List<Long> ids);

    @UpdateProvider(type = CrudSqlProvider.class, method = "unlinkFk")
    int unlinkFk(@Param("table") String table, @Param("col") String col, @Param("id") long id);

    @DeleteProvider(type = CrudSqlProvider.class, method = "deleteIn")
    int deleteIn(@Param("table") String table, @Param("ids") List<Long> ids);
}

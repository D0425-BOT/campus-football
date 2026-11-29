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
}

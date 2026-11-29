package com.campus.football.mapper;

import com.campus.football.util.TableMeta;

import java.util.Map;

/** 动态 SQL 构造器：表名、列名、排序列全部来自 TableMeta 白名单，外部无法注入。 */
public class CrudSqlProvider {

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cond(Map<String, Object> p) {
        Object c = p.get("cond");
        return c instanceof Map ? (Map<String, Object>) c : java.util.Collections.emptyMap();
    }

    private static String safeOrder(String table, String order, String fallback) {
        if (order == null || order.isBlank()) return "`" + fallback + "` DESC";
        StringBuilder sb = new StringBuilder();
        for (String part : order.split(",")) {
            String[] kv = part.trim().split("\\s+");
            String col = kv[0];
            TableMeta.assertColumn(table, col);
            String dir = (kv.length > 1 && "asc".equalsIgnoreCase(kv[1])) ? "ASC" : "DESC";
            if (sb.length() > 0) sb.append(", ");
            sb.append("`").append(col).append("` ").append(dir);
        }
        return sb.toString();
    }

    public String count(Map<String, Object> p) {
        String table = (String) p.get("table");
        TableMeta.Def d = TableMeta.get(table);
        StringBuilder sb = new StringBuilder("SELECT COUNT(*) FROM `").append(table).append("` WHERE 1=1 ");
        for (String k : cond(p).keySet()) {
            TableMeta.assertColumn(table, k);
            sb.append(" AND `").append(k).append("` = #{cond.").append(k).append("}");
        }
        appendKeyword(sb, table, p);
        return sb.toString();
    }

    public String list(Map<String, Object> p) {
        String table = (String) p.get("table");
        TableMeta.Def d = TableMeta.get(table);
        StringBuilder sb = new StringBuilder("SELECT * FROM `").append(table).append("` WHERE 1=1 ");
        for (String k : cond(p).keySet()) {
            TableMeta.assertColumn(table, k);
            sb.append(" AND `").append(k).append("` = #{cond.").append(k).append("}");
        }
        appendKeyword(sb, table, p);
        sb.append(" ORDER BY ").append(safeOrder(table, (String) p.get("order"), d.pk));
        sb.append(" LIMIT #{limit} OFFSET #{offset}");
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void appendKeyword(StringBuilder sb, String table, Map<String, Object> p) {
        String kw = (String) p.get("keyword");
        Object colsObj = p.get("keywordCols");
        if (kw == null || kw.isBlank() || !(colsObj instanceof java.util.List) || ((java.util.List<?>) colsObj).isEmpty()) return;
        sb.append(" AND (");
        int i = 0;
        for (Object o : (java.util.List<Object>) colsObj) {
            String col = String.valueOf(o);
            TableMeta.assertColumn(table, col);
            if (i++ > 0) sb.append(" OR ");
            sb.append("`").append(col).append("` LIKE CONCAT('%', #{keyword}, '%')");
        }
        sb.append(")");
    }

    public String get(Map<String, Object> p) {
        String table = (String) p.get("table");
        TableMeta.Def d = TableMeta.get(table);
        return "SELECT * FROM `" + table + "` WHERE `" + d.pk + "` = #{id}";
    }

    @SuppressWarnings("unchecked")
    public String insert(Map<String, Object> p) {
        String table = (String) p.get("table");
        TableMeta.Def d = TableMeta.get(table);
        Map<String, Object> data = (Map<String, Object>) p.get("data");
        StringBuilder cols = new StringBuilder(), vals = new StringBuilder();
        for (String k : data.keySet()) {
            if (!d.writable.contains(k)) throw new IllegalArgumentException("字段不可写: " + k);
            if (cols.length() > 0) { cols.append(", "); vals.append(", "); }
            cols.append("`").append(k).append("`");
            vals.append("#{data.").append(k).append("}");
        }
        if (cols.length() == 0) throw new IllegalArgumentException("没有可插入的字段");
        return "INSERT INTO `" + table + "` (" + cols + ") VALUES (" + vals + ")";
    }

    @SuppressWarnings("unchecked")
    public String update(Map<String, Object> p) {
        String table = (String) p.get("table");
        TableMeta.Def d = TableMeta.get(table);
        Map<String, Object> data = (Map<String, Object>) p.get("data");
        StringBuilder sets = new StringBuilder();
        for (String k : data.keySet()) {
            if (k.equals(d.pk)) continue;
            if (!d.writable.contains(k)) throw new IllegalArgumentException("字段不可写: " + k);
            if (sets.length() > 0) sets.append(", ");
            sets.append("`").append(k).append("` = #{data.").append(k).append("}");
        }
        if (sets.length() == 0) throw new IllegalArgumentException("没有可更新的字段");
        return "UPDATE `" + table + "` SET " + sets + " WHERE `" + d.pk + "` = #{id}";
    }

    public String delete(Map<String, Object> p) {
        String table = (String) p.get("table");
        TableMeta.Def d = TableMeta.get(table);
        return "DELETE FROM `" + table + "` WHERE `" + d.pk + "` = #{id}";
    }
}

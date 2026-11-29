package com.campus.football.util;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** MySQL Connector/J 8 会把 DATETIME 映射为 LocalDateTime，而某些场景是 Timestamp/String，统一兼容。 */
public final class TimeUtil {
    private static final DateTimeFormatter[] FORMATS = {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ISO_LOCAL_DATE_TIME,
        DateTimeFormatter.ofPattern("yyyy-MM-dd")
    };
    private TimeUtil() {}

    public static LocalDateTime toLocalDateTime(Object v) {
        if (v == null) return null;
        if (v instanceof LocalDateTime t) return t;
        if (v instanceof java.sql.Timestamp t) return t.toLocalDateTime();
        if (v instanceof java.util.Date d) return LocalDateTime.ofInstant(d.toInstant(), ZoneId.systemDefault());
        if (v instanceof java.time.LocalDate d) return d.atStartOfDay();
        String s = String.valueOf(v).trim().replace('T', ' ');
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        if (s.length() == 10) s += " 00:00:00";
        if (s.length() == 16) s += ":00";
        if (s.length() > 19) s = s.substring(0, 19);
        for (DateTimeFormatter f : FORMATS) {
            try { return LocalDateTime.parse(s, f); } catch (DateTimeParseException ignored) {}
        }
        return null;
    }

    public static String toDbString(LocalDateTime t) {
        return t == null ? null : t.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}

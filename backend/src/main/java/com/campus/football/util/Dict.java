package com.campus.football.util;

import com.campus.football.common.BizException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 码值字典。
 * d18_match_event.event_type 与 d27_attachment.biz_type 在库中都是 TINYINT（见概要设计表 1-9 / 表 1-17），
 * 对外接口仍用中文语义，入库前统一经本类转码，出库时再转回中文，避免「Incorrect integer value」。
 */
public final class Dict {

    private Dict() {}

    /** d18_match_event.event_type：1 进球 / 2 点球 / 3 乌龙球 / 4 助攻 / 5 换人 / 6 补时 / 7 异常 */
    public static final Map<String, Integer> EVENT_TYPE = new LinkedHashMap<>();
    static {
        EVENT_TYPE.put("进球", 1);
        EVENT_TYPE.put("点球", 2);
        EVENT_TYPE.put("乌龙球", 3);
        EVENT_TYPE.put("助攻", 4);
        EVENT_TYPE.put("换人", 5);
        EVENT_TYPE.put("补时", 6);
        EVENT_TYPE.put("异常", 7);
    }

    /** d27_attachment.biz_type：1 资格材料 / 2 申诉证据 / 3 判罚凭证 / 4 训练资料 / 5 赛况 / 6 成绩单 / 7 其他 */
    public static final Map<String, Integer> BIZ_TYPE = new LinkedHashMap<>();
    static {
        BIZ_TYPE.put("资格材料", 1);
        BIZ_TYPE.put("申诉证据", 2);
        BIZ_TYPE.put("判罚凭证", 3);
        BIZ_TYPE.put("训练资料", 4);
        BIZ_TYPE.put("赛况", 5);
        BIZ_TYPE.put("成绩单", 6);
        BIZ_TYPE.put("其他", 7);
    }

    /**
     * 通用 CRUD 码值字段归一化表：key = 「表名.字段名」，value = 中文 → 码值。
     * 与前端 dict.js 的 CODE 保持一致。通用增删改接口（/api/data/**）写入这些字段时，
     * 用户/脚本传中文或数字都能正确入库，避免 TINYINT 列收到中文触发 MySQL 1366 报错。
     * 仅登记「库中存数字码值」的字段；库中存中文的字段（如 d21_score.score_status）不在此列。
     */
    public static final Map<String, Map<String, Integer>> CRUD_CODES = new LinkedHashMap<>();
    static {
        CRUD_CODES.put("d01_account.default_role", map("学校端", 1, "学院端", 2, "裁判端", 3, "教练端", 4, "学生端", 5));
        CRUD_CODES.put("d01_account.account_status", map("正常", 1, "冻结", 0, "已注销", 2));
        CRUD_CODES.put("d02_user_role.scope_type", map("全校", 1, "本院", 2, "本队", 3, "本人", 4));
        CRUD_CODES.put("d03_permission.perm_type", map("菜单", 1, "按钮", 2, "接口", 3));
        CRUD_CODES.put("d06_venue.venue_type", map("足球场", 1, "训练场", 2));
        CRUD_CODES.put("d06_venue.status", map("可用", 1, "停用", 0));
        CRUD_CODES.put("d08_season.status", map("进行中", 1, "已结束", 2, "已归档", 3));
        CRUD_CODES.put("d10_event.event_type", map("十一人制", 1, "五人制", 2));
        CRUD_CODES.put("d10_event.status", map("正常", 1, "停用", 0));
        CRUD_CODES.put("d15_schedule.match_status", map("待开赛", 1, "进行中", 2, "待确认", 3, "已确认", 4, "已公示", 5, "已归档", 6));
        CRUD_CODES.put("d15_schedule.publish_status", map("已发布", 1, "未发布", 0));
        CRUD_CODES.put("d19_foul_record.card_type", map("黄牌", 1, "红牌", 2));
        CRUD_CODES.put("d24_appeal.appeal_type", map("判罚申诉", 1, "成绩申诉", 2, "资格申诉", 3));
        CRUD_CODES.put("d27_attachment.biz_type", BIZ_TYPE);
        CRUD_CODES.put("d37_message.msg_type", map("系统通知", 1, "训练通知", 2, "成绩回退", 3, "异常上报", 4, "审核结果", 5));
    }

    private static Map<String, Integer> map(Object... kv) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        return m;
    }

    /**
     * 通用 CRUD 写入归一化：字段登记了码表就接受中文/数字串转码；数字原样返回；
     * 未登记字段原样返回；无法识别的中文抛业务异常并提示可选值，避免落到 MySQL 报 500。
     */
    public static Object normalizeCrud(String table, String field, Object value) {
        if (value == null) return null;
        Map<String, Integer> dict = CRUD_CODES.get(table + "." + field);
        if (dict == null) return value;                       // 非码值字段：原样
        if (value instanceof Number) return value;            // 已是数字：原样
        String s = String.valueOf(value).trim();
        if (s.isEmpty()) return value;
        Integer c = dict.get(s);
        if (c != null) return c;                              // 中文 → 码值
        try { return Integer.valueOf(s); }                    // 数字字符串 → 数字
        catch (NumberFormatException e) {
            throw new BizException("字段「" + field + "」的值「" + s + "」无法识别，可选："
                    + String.join(" / ", dict.keySet()) + "（或直接填对应数字）");
        }
    }

    /** 中文 → 码值；传入数字串（前端表单直接填码）时原样解析；都失败返回 null */
    public static Integer codeOf(Map<String, Integer> dict, String label) {
        if (label == null || label.trim().isEmpty()) return null;
        String s = label.trim();
        Integer c = dict.get(s);
        if (c != null) return c;
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 码值 → 中文；未知码返回「其它(code)」，避免前端显示空白 */
    public static String labelOf(Map<String, Integer> dict, Object code) {
        if (code == null) return "";
        int c;
        try {
            c = Integer.parseInt(String.valueOf(code));
        } catch (NumberFormatException e) {
            return String.valueOf(code);
        }
        for (Map.Entry<String, Integer> e : dict.entrySet())
            if (e.getValue() == c) return e.getKey();
        return "其它(" + c + ")";
    }

    /** 事件类型中文清单，用于校验失败时提示 */
    public static String eventTypeHint() {
        return String.join(" / ", EVENT_TYPE.keySet());
    }
}

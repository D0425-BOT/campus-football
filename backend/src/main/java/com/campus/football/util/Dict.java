package com.campus.football.util;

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

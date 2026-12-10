package com.campus.football.service;

import com.campus.football.mapper.BizMapper;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** 业务规则参数统一从 d09_rule 读取（基线 v2），不在代码里写死魔法值。 */
@Service
public class RuleService {
    private final BizMapper bizMapper;
    public RuleService(BizMapper bizMapper) { this.bizMapper = bizMapper; }

    public Map<String, Object> current() { return current(1L); }

    /** 按指定赛季读取规则；找不到该赛季时回退到赛季 1，保证多赛季切换仍可操作 */
    public Map<String, Object> current(long seasonId) {
        Map<String, Object> r = seasonId > 0 ? bizMapper.rule(seasonId) : null;
        if (r == null) r = bizMapper.rule(1L);
        if (r == null) throw new IllegalStateException("d09_rule 缺少基线 v2 规则记录");
        return r;
    }
    public int cardLimit()        { return num(current(), "card_limit", 2); }
    public int suspendRounds()    { return num(current(), "suspend_rounds", 1); }
    public int redSuspendRounds() { return num(current(), "red_suspend_rounds", 1); }
    public int rosterMin()        { return num(current(), "roster_min", 11); }
    public int rosterMax()        { return num(current(), "roster_max", 20); }
    public int appealHours()      { return num(current(), "appeal_hours", 48); }
    public int publicityHours()   { return num(current(), "publicity_hours", 48); }
    public int minIntervalHours() { return num(current(), "min_match_interval_hours", 48); }
    /** 裁判同日场次上限已取消，此值恒为 null */
    public Integer refereeDailyLimit() { return null; }

    /** 按赛制返回每场应派裁判人数：1=十一人制 3 人，2=五人制 1 人；未知赛制返回 0 */
    public int refereesRequired(int eventType) { return refereesRequired(1L, eventType); }

    /** 按指定赛季的规则 + 赛制取应派人数 */
    public int refereesRequired(long seasonId, int eventType) {
        if (eventType == 1) return num(current(seasonId), "referees_11side", 3);
        if (eventType == 2) return num(current(seasonId), "referees_5side", 1);
        return 0;
    }

    /** 应派角色顺序：十一人制 1 主裁 + 2 助理；五人制仅 1 主裁 */
    public List<Integer> refereeRoles(int eventType) {
        if (eventType == 1) return Arrays.asList(1, 2, 2);
        if (eventType == 2) return Collections.singletonList(1);
        return Collections.emptyList();
    }

    public String carryScope()    { return String.valueOf(current().get("card_carry_scope")); }

    private static int num(Map<String, Object> m, String k, int def) {
        Object v = m.get(k);
        return v instanceof Number ? ((Number) v).intValue() : def;
    }
}

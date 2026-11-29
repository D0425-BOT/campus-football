package com.campus.football.service;

import com.campus.football.mapper.BizMapper;
import org.springframework.stereotype.Service;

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
    public String carryScope()    { return String.valueOf(current().get("card_carry_scope")); }

    private static int num(Map<String, Object> m, String k, int def) {
        Object v = m.get(k);
        return v instanceof Number ? ((Number) v).intValue() : def;
    }
}

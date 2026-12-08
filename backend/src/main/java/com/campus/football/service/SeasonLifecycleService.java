package com.campus.football.service;

import com.campus.football.common.BizException;
import com.campus.football.mapper.BizMapper;
import com.campus.football.mapper.CrudMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * 赛季状态流转：单向 1进行中 → 2已结束 → 3已归档，不允许回退。
 * 结束/归档前必须把该赛季所有比赛的分数录入完毕；状态一旦离开「进行中」，
 * 该赛季下所有赛事自动置为停用，不能再报名、编排、录分。
 */
@Service
public class SeasonLifecycleService {
    private final CrudMapper crud;
    private final BizMapper biz;

    public SeasonLifecycleService(CrudMapper crud, BizMapper biz) {
        this.crud = crud; this.biz = biz;
    }

    /**
     * 赛季状态变更钩子，由通用更新服务在保存 d08_season 前调用。
     * 只在 status 字段真正发生变化时做校验和联动。
     *
     * @param seasonId 赛季 ID
     * @param changes  本次提交的字段（含可能的新 status）
     */
    @Transactional
    public void onUpdate(long seasonId, Map<String, Object> changes) {
        if (!changes.containsKey("status")) return;
        Map<String, Object> old = crud.get("d08_season", seasonId);
        if (old == null) throw new BizException("赛季不存在");

        int cur = num(old.get("status"));
        int next = num(changes.get("status"));
        if (next == cur) return;

        // 状态必须落在 1/2/3
        if (next < 1 || next > 3)
            throw new BizException("赛季状态只能是 1进行中 / 2已结束 / 3已归档");

        // 单向流转，不允许回退（结束/归档后不能再改回进行中，归档后不能再改回已结束）
        if (next < cur)
            throw new BizException("赛季状态不能回退：一旦结束或归档就无法改回「进行中」");

        // 结束/归档前置条件：录分完成 + 成绩归档 + 申诉裁定 + 违纪结案，全部无未决事项。
        // 现实口径：赛季封存=所有结果生效且争议清完，只看录分会让在途申诉/未归档成绩被冻结。
        if (cur < 2 && next >= 2) {
            int pending = biz.unscoredMatchesOfSeason(seasonId);
            if (pending > 0)
                throw new BizException("还有 " + pending + " 场比赛未录入分数，请先完成全部录分再结束赛季");
            int unarchived = biz.unarchivedScoresOfSeason(seasonId);
            if (unarchived > 0)
                throw new BizException("还有 " + unarchived + " 场成绩未归档，请先完成公示与归档再结束赛季");
            int appeals = biz.pendingAppealsOfSeason(seasonId);
            if (appeals > 0)
                throw new BizException("还有 " + appeals + " 件申诉未裁定，请先裁定完再结束赛季");
            int discipline = biz.openDisciplineCount();
            if (discipline > 0)
                throw new BizException("还有 " + discipline + " 起违纪案件未结案，请先结案再结束赛季");
        }

        // 状态离开「进行中」→ 联动停用该赛季下所有赛事
        if (next >= 2) biz.disableEventsOfSeason(seasonId);
    }

    /**
     * 赛事状态变更钩子：赛季已结束/归档时，赛事不能从停用改回正常，
     * 防止通过通用表格绕过赛季联动。
     */
    @Transactional
    public void onEventUpdate(long eventId, Map<String, Object> changes) {
        if (!changes.containsKey("status")) return;
        int next = num(changes.get("status"));
        if (next != 1) return; // 只允许校验「恢复为正常」，其它状态由业务规则管
        Map<String, Object> ev = crud.get("d10_event", eventId);
        if (ev == null) return;
        Object sid = ev.get("season_id");
        if (sid == null) return;
        Map<String, Object> season = crud.get("d08_season", ((Number) sid).longValue());
        int seasonStatus = season == null ? 0 : num(season.get("status"));
        if (seasonStatus >= 2)
            throw new BizException("赛事恢复被拦下：所属赛季已结束或归档，赛事不能再改为正常");
    }

    private static int num(Object o) {
        if (o == null) return 0;
        try { return Integer.parseInt(String.valueOf(o).trim()); }
        catch (Exception e) { return 0; }
    }
}

package com.campus.football.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

/** 流程处理专用 SQL：审核、编排、成绩流转、停赛、申诉。 */
public interface FlowMapper {

    // ---------- 资格审核（学院初审 -> 学校复核） ----------
    /**
     * 学院初审的数据范围以「学生账号真实归属」为准：d11_qualification.college_id 是提交时
     * 冗余写入的历史字段，早期演示数据与账号 org_id 不一致时会串院。
     */
    @Update("UPDATE d11_qualification q LEFT JOIN d01_account a ON a.id = q.user_id "
            + "SET q.review_status = #{status}, q.update_time = NOW() "
            + "WHERE q.id = #{id} AND q.review_status = 0 "
            + "AND (#{collegeId} = 0 OR COALESCE(a.org_id, q.college_id) = #{collegeId})")
    int collegeReview(@Param("id") long id, @Param("status") int status, @Param("collegeId") long collegeId);

    @Update("UPDATE d11_qualification SET school_review_status = #{status}, school_review_by = #{by}, "
            + "school_review_time = NOW(), update_time = NOW() "
            + "WHERE id = #{id} AND review_status = 1 AND school_review_status = 0")
    int schoolReview(@Param("id") long id, @Param("status") int status, @Param("by") long by);

    /**
     * 资格申请列表。数据范围（需求 1-3 / Must have「数据权限」）：
     * collegeId > 0 时只看该学院（学院端），userId > 0 时只看本人（学生端），
     * teamId > 0 时只看该队（教练端）；三者都为 0 表示学校端看全部。
     * filterSeasonId / filterCollegeId 是页面主动选择的「想看哪一批」，属于附加过滤，
     * 只能收窄范围、不能放宽数据权限（两个条件是 AND 关系，0 表示不过滤）。
     */
    @Select("SELECT q.*, a.user_name AS student_name, a.org_id AS account_org_id, "
            + "COALESCE(a.org_id, q.college_id) AS real_college_id, "
            + "c.college_name, s.season_name "
            + "FROM d11_qualification q LEFT JOIN d01_account a ON a.id = q.user_id "
            + "LEFT JOIN d04_college c ON c.id = COALESCE(a.org_id, q.college_id) "
            + "LEFT JOIN d08_season s ON s.id = q.season_id "
            + "WHERE (#{collegeId} = 0 OR COALESCE(a.org_id, q.college_id) = #{collegeId}) "
            + "AND (#{userId} = 0 OR q.user_id = #{userId}) "
            + "AND (#{teamId} = 0 OR q.team_id = #{teamId}) "
            + "AND (#{filterSeasonId} = 0 OR q.season_id = #{filterSeasonId}) "
            + "AND (#{filterCollegeId} = 0 OR COALESCE(a.org_id, q.college_id) = #{filterCollegeId}) "
            + "ORDER BY q.id DESC")
    List<Map<String, Object>> qualificationDetail(@Param("collegeId") long collegeId,
                                                  @Param("userId") long userId,
                                                  @Param("teamId") long teamId,
                                                  @Param("filterSeasonId") long filterSeasonId,
                                                  @Param("filterCollegeId") long filterCollegeId);

    // ---------- 报名与名单 ----------
    /** 名单报送列表：学院端只看本院队伍，教练端只看本人执教队伍，学校端看全部 */
    @Select("SELECT r.*, t.team_name, e.event_name, c.college_name "
            + "FROM d12_registration r LEFT JOIN d05_team t ON t.id = r.team_id "
            + "LEFT JOIN d10_event e ON e.id = r.event_id "
            + "LEFT JOIN d04_college c ON c.id = t.college_id "
            + "WHERE (#{collegeId} = 0 OR t.college_id = #{collegeId}) "
            + "AND (#{teamId} = 0 OR t.id = #{teamId}) ORDER BY r.id DESC")
    List<Map<String, Object>> registrationDetail(@Param("collegeId") long collegeId,
                                                  @Param("teamId") long teamId);

    @Update("UPDATE d12_registration SET approve_status = #{status}, school_review_status = #{status}, "
            + "locked = #{locked}, update_time = NOW() WHERE id = #{id}")
    int registrationDecision(@Param("id") long id, @Param("status") int status, @Param("locked") int locked);

    @Update("UPDATE d13_roster SET locked = 1, list_status = 1, update_time = NOW() "
            + "WHERE team_id = #{teamId} AND event_id = #{eventId}")
    int lockRoster(@Param("teamId") long teamId, @Param("eventId") long eventId);

    /** 退回/重报时解除名单明细锁，避免历史数据出现「报送单解锁、明细仍锁定」的不一致 */
    @Update("UPDATE d13_roster SET locked = 0, update_time = NOW() "
            + "WHERE team_id = #{teamId} AND event_id = #{eventId}")
    int unlockRoster(@Param("teamId") long teamId, @Param("eventId") long eventId);

    /** 学校退回后重新报送：只允许 approve_status=2 的记录原地重置，重新走学院初审+学校复核 */
    @Update("UPDATE d12_registration SET roster_count = #{count}, approve_status = 0, "
            + "college_review_status = 1, school_review_status = 0, locked = 0, "
            + "submit_time = NOW(), update_time = NOW() "
            + "WHERE id = #{id} AND approve_status = 2")
    int resubmitRegistration(@Param("id") long id, @Param("count") int count);

    /** 退回后重报：把学校审批待办重新打开（原待办在退回时已完成） */
    @Update("UPDATE d38_todo SET todo_status = 0, finish_time = NULL, update_time = NOW() "
            + "WHERE biz_type = 3 AND biz_id = #{id} AND todo_status = 1")
    int reopenRegistrationTodo(@Param("id") long id);

    // ---------- 编排 ----------
    @Select("SELECT * FROM d15_schedule WHERE event_id = #{eventId} AND publish_status = 0 ORDER BY id")
    List<Map<String, Object>> draftSchedules(@Param("eventId") long eventId);

    /** 某场已指派的主裁判档案编号（无指派返回 0），用于发布时的连执校验 */
    @Select("SELECT COALESCE(MAX(referee_id), 0) FROM d16_referee_assign WHERE match_id = #{matchId} AND role_type = 1")
    long mainRefereeOf(@Param("matchId") long matchId);

    @Update("UPDATE d15_schedule SET publish_status = 1, match_status = 1, update_time = NOW() "
            + "WHERE event_id = #{eventId} AND publish_status = 0")
    int publishSchedules(@Param("eventId") long eventId);

    @Select("SELECT COUNT(*) FROM d15_schedule WHERE event_id = #{eventId} AND publish_status = 1")
    int publishedSchedulesOf(@Param("eventId") long eventId);

    @Select("SELECT ra.*, r.referee_no, a.user_name AS referee_name, s.match_no, s.match_time, v.venue_name "
            + "FROM d16_referee_assign ra LEFT JOIN d07_referee r ON r.id = ra.referee_id "
            + "LEFT JOIN d01_account a ON a.id = r.user_id "
            + "LEFT JOIN d15_schedule s ON s.id = ra.match_id "
            + "LEFT JOIN d06_venue v ON v.id = s.venue_id ORDER BY s.match_time, ra.id")
    List<Map<String, Object>> refereeAssignDetail();

    /** 裁判指派列表按赛事过滤（eventId=0 查全部） */
    @Select("SELECT ra.*, r.referee_no, a.user_name AS referee_name, s.match_no, s.match_time, v.venue_name "
            + "FROM d16_referee_assign ra LEFT JOIN d07_referee r ON r.id = ra.referee_id "
            + "LEFT JOIN d01_account a ON a.id = r.user_id "
            + "LEFT JOIN d15_schedule s ON s.id = ra.match_id "
            + "LEFT JOIN d06_venue v ON v.id = s.venue_id "
            + "WHERE (#{eventId} = 0 OR s.event_id = #{eventId}) ORDER BY s.match_time, ra.id")
    List<Map<String, Object>> refereeAssignDetailOfEvent(@Param("eventId") long eventId);

    /** 一键指派工作台：某赛事全部赛程 + 主裁指派现状（每场最多一条主裁记录） */
    @Select("SELECT s.id AS match_id, s.event_id, s.match_no, s.match_time, s.publish_status, s.round_no, "
            + "e.event_type, (SELECT COUNT(*) FROM d16_referee_assign x WHERE x.match_id = s.id) AS assigned_count, "
            + "ht.team_name AS home_name, at.team_name AS away_name, v.venue_name, "
            + "ra.id AS assign_id, ra.assign_status, ra.assign_time, ra.confirm_deadline, ra.change_reason, "
            + "r.referee_no AS main_referee_no, a.user_name AS main_referee_name "
            + "FROM d15_schedule s "
            + "LEFT JOIN d10_event e ON e.id = s.event_id "
            + "LEFT JOIN d05_team ht ON ht.id = s.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = s.away_team_id "
            + "LEFT JOIN d06_venue v ON v.id = s.venue_id "
            + "LEFT JOIN d16_referee_assign ra ON ra.id = (SELECT MIN(x.id) FROM d16_referee_assign x "
            + "   WHERE x.match_id = s.id AND x.role_type = 1) "
            + "LEFT JOIN d07_referee r ON r.id = ra.referee_id "
            + "LEFT JOIN d01_account a ON a.id = r.user_id "
            + "WHERE (#{eventId} = 0 OR s.event_id = #{eventId}) ORDER BY s.match_time, s.id")
    List<Map<String, Object>> assignPending(@Param("eventId") long eventId);

    /** 某场已指派的裁判与角色，用于按赛制补齐缺失角色、避免同场重复裁判 */
    @Select("SELECT referee_id, role_type FROM d16_referee_assign WHERE match_id = #{matchId} ORDER BY id")
    List<Map<String, Object>> assignRolesOf(@Param("matchId") long matchId);

    /** 裁判负载：按「裁判 + 比赛日期」统计已指派场次，用于负载均衡与同日上限校验 */
    @Select("SELECT ra.referee_id AS referee_id, DATE(s.match_time) AS day_no, COUNT(*) AS cnt "
            + "FROM d16_referee_assign ra JOIN d15_schedule s ON s.id = ra.match_id "
            + "GROUP BY ra.referee_id, DATE(s.match_time)")
    List<Map<String, Object>> refereeLoadByDay();

    // ---------- 赛况与成绩 ----------
    @Select("SELECT m.*, sc.score_status, sc.status_version, sc.home_score AS score_home, sc.away_score AS score_away, "
            + "sc.home_confirm_status, sc.home_confirm_time, sc.away_confirm_status, sc.away_confirm_time, "
            + "ht.team_name AS home_name, at.team_name AS away_name, "
            + "hc.college_name AS home_college_name, ac.college_name AS away_college_name, "
            + "CASE WHEN ht.college_id = #{collegeId} AND at.college_id = #{collegeId} THEN 'BOTH' "
            + "     WHEN ht.college_id = #{collegeId} THEN 'HOME' "
            + "     WHEN at.college_id = #{collegeId} THEN 'AWAY' ELSE '' END AS my_confirm_side "
            + "FROM d15_schedule m LEFT JOIN d21_score sc ON sc.match_id = m.id "
            + "LEFT JOIN d05_team ht ON ht.id = m.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = m.away_team_id "
            + "LEFT JOIN d04_college hc ON hc.id = ht.college_id "
            + "LEFT JOIN d04_college ac ON ac.id = at.college_id "
            + "WHERE (#{eventId} = 0 OR m.event_id = #{eventId}) "
            + "AND (#{teamId} = 0 OR m.home_team_id = #{teamId} OR m.away_team_id = #{teamId}) "
            + "ORDER BY m.match_time, m.id")
    List<Map<String, Object>> matchFlowDetail(@Param("eventId") long eventId,
                                              @Param("collegeId") long collegeId,
                                              @Param("teamId") long teamId);

    @Select("SELECT s.* FROM d21_score s WHERE s.match_id = #{matchId} LIMIT 1")
    Map<String, Object> scoreByMatch(@Param("matchId") long matchId);

    @Update("UPDATE d21_score SET home_score = #{home}, away_score = #{away}, update_time = NOW() "
            + "WHERE id = #{id} AND score_status = '待确认'")
    int updateScoreValue(@Param("id") long id, @Param("home") int home, @Param("away") int away);

    /** 比赛状态推进：带原状态条件，避免并发覆盖 */
    @Update("UPDATE d15_schedule SET match_status = #{next}, update_time = NOW() "
            + "WHERE id = #{matchId} AND match_status = #{expected}")
    int setMatchStatusIf(@Param("matchId") long matchId, @Param("expected") int expected, @Param("next") int next);

    @Update("UPDATE d21_score SET confirm_time = NOW(), update_time = NOW() WHERE id = #{id}")
    int stampConfirm(@Param("id") long id);

    /** 学院确认：side = HOME / AWAY / BOTH（同院对决一次确认即代表双方） */
    @Update("UPDATE d21_score SET "
            + "home_confirm_status = IF(#{side}='HOME' OR #{side}='BOTH', 1, home_confirm_status), "
            + "home_confirm_time = IF(#{side}='HOME' OR #{side}='BOTH', NOW(), home_confirm_time), "
            + "home_confirm_by = IF(#{side}='HOME' OR #{side}='BOTH', #{userId}, home_confirm_by), "
            + "away_confirm_status = IF(#{side}='AWAY' OR #{side}='BOTH', 1, away_confirm_status), "
            + "away_confirm_time = IF(#{side}='AWAY' OR #{side}='BOTH', NOW(), away_confirm_time), "
            + "away_confirm_by = IF(#{side}='AWAY' OR #{side}='BOTH', #{userId}, away_confirm_by), "
            + "update_time = NOW() WHERE id = #{id}")
    int stampCollegeConfirm(@Param("id") long id, @Param("side") String side, @Param("userId") long userId);

    /** 比分被裁判修改、或成绩回退时，双方确认标记全部清零，需重新确认 */
    @Update("UPDATE d21_score SET home_confirm_status = 0, home_confirm_time = NULL, home_confirm_by = NULL, "
            + "away_confirm_status = 0, away_confirm_time = NULL, away_confirm_by = NULL, "
            + "update_time = NOW() WHERE id = #{id}")
    int resetCollegeConfirm(@Param("id") long id);

    /** 公示发布时回写成绩表的公示时间（publish_time 语义为公示发布时间，不是确认时间） */
    @Update("UPDATE d21_score SET publish_time = #{publishTime}, update_time = NOW() WHERE id = #{id}")
    int stampPublish(@Param("id") long id, @Param("publishTime") String publishTime);

    @Update("UPDATE d21_score SET archive_time = NOW(), update_time = NOW() WHERE id = #{id}")
    int stampArchive(@Param("id") long id);

    @Select("SELECT * FROM d22_publicity WHERE season_id = #{seasonId} ORDER BY id DESC LIMIT 1")
    Map<String, Object> latestPublicity(@Param("seasonId") long seasonId);

    /**
     * 按成绩自己的公示发布时间精确取公示记录。
     * 发布公示时 d21_score.publish_time 与 d22_publicity.publish_time 写入同一时刻，据此关联，
     * 避免「按 season_id 取最新一条」在同一赛季多赛事分别公示时拿错公示期（归档/撤销误判）。
     */
    @Select("SELECT * FROM d22_publicity WHERE season_id = #{seasonId} AND publish_time = #{publishTime} "
            + "ORDER BY id DESC LIMIT 1")
    Map<String, Object> publicityOfScore(@Param("seasonId") long seasonId, @Param("publishTime") String publishTime);

    // ---------- 判罚与停赛 ----------
    /** 判罚列表：学生只看本人（playerId），教练只看本队比赛（teamId），学校端看全部 */
    @Select("SELECT f.*, a.user_name AS player_name, t.team_name, s.match_no, e.event_name "
            + "FROM d19_foul_record f LEFT JOIN d01_account a ON a.id = f.player_id "
            + "LEFT JOIN d15_schedule s ON s.id = f.match_id "
            + "LEFT JOIN d10_event e ON e.id = f.event_id "
            + "LEFT JOIN d05_team t ON t.id = s.home_team_id "
            + "WHERE (#{playerId} = 0 OR f.player_id = #{playerId}) "
            + "AND (#{teamId} = 0 OR s.home_team_id = #{teamId} OR s.away_team_id = #{teamId}) "
            + "ORDER BY f.id DESC")
    List<Map<String, Object>> foulDetail(@Param("playerId") long playerId, @Param("teamId") long teamId);

    @Select("SELECT COUNT(*) FROM d19_foul_record WHERE player_id = #{playerId} AND event_id = #{eventId} "
            + "AND card_type = 1 AND id <= #{upToId}")
    int yellowUpTo(@Param("playerId") long playerId, @Param("eventId") long eventId, @Param("upToId") long upToId);

    @Select("SELECT COUNT(*) FROM d20_suspension WHERE player_id = #{playerId} AND event_id = #{eventId} "
            + "AND source_match_ids = #{source}")
    int suspensionExists(@Param("playerId") long playerId, @Param("eventId") long eventId, @Param("source") String source);

    @Select("SELECT f.*, a.user_name AS player_name FROM d19_foul_record f "
            + "LEFT JOIN d01_account a ON a.id = f.player_id WHERE f.id = #{id}")
    Map<String, Object> foulById(@Param("id") long id);

    // ---------- 申诉 ----------
    @Select("SELECT m.*, r.match_end_time, s.publish_time, s.confirm_time, s.score_status, "
            + "p.publicity_end_time, p.appeal_deadline_time "
            + "FROM d15_schedule m LEFT JOIN d17_match_record r ON r.match_id = m.id "
            + "LEFT JOIN d21_score s ON s.match_id = m.id "
            + "LEFT JOIN d22_publicity p ON p.season_id = s.season_id AND p.publish_time = s.publish_time "
            + "WHERE m.id = #{matchId} ORDER BY p.id DESC LIMIT 1")
    Map<String, Object> appealBase(@Param("matchId") long matchId);

    @Update("UPDATE d24_appeal SET appeal_status = #{status}, accept_time = NOW(), update_time = NOW() WHERE id = #{id}")
    int appealStatus(@Param("id") long id, @Param("status") int status);

    /** 申诉受理：仅待受理(0)可转已受理(1)，带状态条件防重复受理 */
    @Update("UPDATE d24_appeal SET appeal_status = 1, accept_time = NOW(), update_time = NOW() "
            + "WHERE id = #{id} AND appeal_status = 0")
    int acceptAppeal(@Param("id") long id);

    /** 不予受理：仅待受理(0)可转不受理(3)，须在裁定前处理 */
    @Update("UPDATE d24_appeal SET appeal_status = 3, accept_time = NOW(), update_time = NOW() "
            + "WHERE id = #{id} AND appeal_status = 0")
    int rejectAppeal(@Param("id") long id);

    /** 公示申诉计数 +1：按该成绩对应公示记录精确累加（season_id + publish_time） */
    @Update("UPDATE d22_publicity SET appeal_count = appeal_count + 1, pause_flag = 1, update_time = NOW() "
            + "WHERE season_id = #{seasonId} AND publish_time = #{publishTime}")
    int bumpPublicityAppeal(@Param("seasonId") long seasonId, @Param("publishTime") String publishTime);

    /** 违纪结案：仅核查完成(4)可结案，写处理决定/时间/经办人并置 handle_status=5 */
    @Update("UPDATE d26_discipline_report SET handle_status = 5, handle_result = #{result}, "
            + "close_time = NOW(), close_by = #{by}, update_time = NOW() "
            + "WHERE id = #{id} AND handle_status = 4")
    int closeCase(@Param("id") long id, @Param("result") String result, @Param("by") long by);

    @Select("SELECT v.*, a.appeal_no FROM d25_verdict v LEFT JOIN d24_appeal a ON a.id = v.appeal_id ORDER BY v.id DESC")
    List<Map<String, Object>> verdictDetail();

    @Update("UPDATE d20_suspension SET waived = 1, exec_status = 3, update_time = NOW() WHERE id = #{id}")
    int waiveSuspension(@Param("id") long id);

    /**
     * 停赛自动核销：本场是「触发场次之后、上次执行场次之后」球员所属队的第一场已完赛比赛。
     * 用 exec_match_id 作为已执行游标，支持 suspend_rounds>1 的多场停赛逐场核销，
     * 避免只按比赛时间判断时多场停赛被首场一次性吃掉。同场次以 id 作并列顺序保证只取一场。
     */
    @Select("SELECT s.id, s.player_id, s.suspend_rounds FROM d20_suspension s "
            + "JOIN d15_schedule trig ON trig.id = s.match_id "
            + "JOIN d15_schedule cur ON cur.id = #{matchId} "
            + "JOIN d13_roster r ON r.user_id = s.player_id AND r.event_id = s.event_id AND r.list_status = 1 "
            + "LEFT JOIN d15_schedule last ON last.id = s.exec_match_id "
            + "WHERE s.event_id = cur.event_id AND s.exec_status <> 1 AND s.waived = 0 "
            + "AND cur.match_time > trig.match_time "
            + "AND (last.id IS NULL OR cur.match_time > last.match_time) "
            + "AND (cur.home_team_id = r.team_id OR cur.away_team_id = r.team_id) "
            + "AND NOT EXISTS (SELECT 1 FROM d15_schedule mid "
            + "  WHERE mid.event_id = s.event_id AND mid.match_status >= 3 "
            + "    AND mid.match_time > trig.match_time "
            + "    AND (last.id IS NULL OR mid.match_time > last.match_time) "
            + "    AND (mid.match_time < cur.match_time "
            + "         OR (mid.match_time = cur.match_time AND mid.id < cur.id)) "
            + "    AND (mid.home_team_id = r.team_id OR mid.away_team_id = r.team_id)) "
            + "GROUP BY s.id")
    List<Map<String, Object>> suspensionsToConsume(@Param("matchId") long matchId);

    /** 停赛足额执行：置为已执行并记录本场（suspend_rounds=1） */
    @Update("UPDATE d20_suspension SET exec_status = 1, exec_match_id = #{matchId}, update_time = NOW() "
            + "WHERE id = #{id} AND exec_status <> 1 AND waived = 0")
    int completeSuspension(@Param("id") long id, @Param("matchId") long matchId);

    /** 停赛递减一场：保留执行中状态并推进游标（suspend_rounds>1） */
    @Update("UPDATE d20_suspension SET suspend_rounds = suspend_rounds - 1, exec_match_id = #{matchId}, "
            + "update_time = NOW() WHERE id = #{id} AND suspend_rounds > 1 AND exec_status <> 1 AND waived = 0")
    int decrementSuspension(@Param("id") long id, @Param("matchId") long matchId);

    @Update("UPDATE d21_score SET score_status = '待确认', status_version = status_version + 1, "
            + "update_time = NOW() WHERE match_id = #{matchId} AND score_status IN ('已确认','已公示')")
    int rollbackScore(@Param("matchId") long matchId);

    // ---------- 待办 / 赛事发布通知清理 ----------
    @Update("UPDATE d38_todo SET todo_status = 1, finish_time = NOW(), update_time = NOW() "
            + "WHERE biz_type = #{bizType} AND biz_id = #{bizId} AND todo_status = 0")
    int finishTodo(@Param("bizType") int bizType, @Param("bizId") long bizId);

    /** 删除赛事前的归档体检：这些记录存在时只能撤销发布，不能物理删除赛事 */
    @Select("SELECT COUNT(*) FROM d21_score WHERE event_id = #{eventId}")
    int countEventScores(@Param("eventId") long eventId);

    @Select("SELECT COUNT(*) FROM d23_record_sheet r JOIN d15_schedule s ON s.id = r.match_id "
            + "WHERE s.event_id = #{eventId}")
    int countEventRecordSheets(@Param("eventId") long eventId);

    @Select("SELECT COUNT(*) FROM d25_verdict v JOIN d24_appeal a ON a.id = v.appeal_id "
            + "JOIN d15_schedule s ON s.id = a.match_id WHERE s.event_id = #{eventId}")
    int countEventVerdicts(@Param("eventId") long eventId);

    /**
     * 赛事是否有公示归档（有则只能撤销发布，不能物理删除）。
     * 公示表 d22_publicity 是「赛季级」数据（publish_scope 形如「全校」，根本不含赛事名），
     * 旧实现用 p.publish_scope LIKE e.event_name 判断，实测恒为 0 → 有公示的赛事仍可物理删除。
     * 回归公示模型本身：只要该赛事所属赛季存在公示记录，就认为该赛事已进入公示阶段。
     */
    @Select("SELECT COUNT(*) FROM d22_publicity p JOIN d10_event e ON e.season_id = p.season_id "
            + "WHERE e.id = #{eventId}")
    int countEventPublicity(@Param("eventId") long eventId);

    /** 撤销发布 / 删除某个赛事时，清掉该赛事的两级待办（7=学院转发，8=教练报名） */
    @Delete("DELETE FROM d38_todo WHERE biz_type IN (7, 8) AND biz_id = #{eventId}")
    int deleteEventFlowTodos(@Param("eventId") long eventId);

    /** 同步清掉该赛事生成的两级系统消息 */
    @Delete("DELETE FROM d37_message WHERE biz_type IN (7, 8) AND biz_id = #{eventId}")
    int deleteEventFlowMessages(@Param("eventId") long eventId);
}

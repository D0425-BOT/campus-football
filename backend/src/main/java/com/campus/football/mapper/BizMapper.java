package com.campus.football.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

/** 业务专用联表查询与校验，全部参数化。 */
public interface BizMapper {

    @Select("SELECT * FROM d09_rule WHERE season_id = #{seasonId} AND rule_version = 'v2' ORDER BY id DESC LIMIT 1")
    Map<String, Object> rule(@Param("seasonId") long seasonId);

    @Select("SELECT COUNT(*) FROM d13_roster WHERE team_id = #{teamId} AND event_id = #{eventId} AND list_status = 1")
    int rosterCount(@Param("teamId") long teamId, @Param("eventId") long eventId);

    /** 报名截止时刻（字符串，NULL=不限制）；加人/报送前统一校验 */
    @Select("SELECT DATE_FORMAT(reg_deadline, '%Y-%m-%d %H:%i:%s') FROM d10_event WHERE id = #{eventId}")
    String eventRegDeadline(@Param("eventId") long eventId);

    /** 名单报送记录的审批/锁定状态；FOR UPDATE 防并发审批绕过，必须在事务内调用 */
    @Select("SELECT id, approve_status, school_review_status, locked FROM d12_registration "
            + "WHERE team_id = #{teamId} AND event_id = #{eventId} FOR UPDATE")
    Map<String, Object> registrationLockForUpdate(@Param("teamId") long teamId,
                                                  @Param("eventId") long eventId);

    /** 队伍所属学院编号（学院端归属校验用） */
    @Select("SELECT college_id FROM d05_team WHERE id = #{teamId}")
    Long collegeIdOfTeam(@Param("teamId") long teamId);

    @Select("SELECT COUNT(*) FROM d04_college WHERE id = #{collegeId}")
    int collegeExists(@Param("collegeId") long collegeId);

    /** 学生账号所属学院（四端改进第 14 条：名单只能加本院学生） */
    @Select("SELECT org_id FROM d01_account WHERE id = #{userId}")
    Long collegeIdOfUser(@Param("userId") long userId);

    /** 名单中跨学院的球员姓名（报送名单时再次兜底校验） */
    @Select("SELECT a.user_name FROM d13_roster r LEFT JOIN d01_account a ON a.id = r.user_id "
            + "WHERE r.team_id = #{teamId} AND r.event_id = #{eventId} "
            + "AND (a.org_id IS NULL OR a.org_id <> #{collegeId})")
    List<String> foreignCollegeNamesOfRoster(@Param("teamId") long teamId,
                                             @Param("eventId") long eventId,
                                             @Param("collegeId") long collegeId);

    @Select("SELECT r.*, a.user_name AS player_name, a.account_no "
            + "FROM d13_roster r LEFT JOIN d01_account a ON a.id = r.user_id "
            + "WHERE r.team_id = #{teamId} AND r.event_id = #{eventId} ORDER BY r.id")
    List<Map<String, Object>> rosterDetail(@Param("teamId") long teamId, @Param("eventId") long eventId);

    @Select("SELECT s.*, ht.team_name AS home_name, at.team_name AS away_name, v.venue_name "
            + "FROM d15_schedule s LEFT JOIN d05_team ht ON ht.id = s.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = s.away_team_id "
            + "LEFT JOIN d06_venue v ON v.id = s.venue_id "
            + "WHERE (#{eventId} = 0 OR s.event_id = #{eventId}) ORDER BY s.match_time, s.id")
    List<Map<String, Object>> scheduleDetail(@Param("eventId") long eventId);

    /** 编排约束1：同一场地同一时段是否已有比赛（排除自身） */
    @Select("SELECT COUNT(*) FROM d15_schedule WHERE venue_id = #{venueId} AND id <> #{selfId} "
            + "AND slot_start < #{slotEnd} AND slot_end > #{slotStart}")
    int venueConflict(@Param("venueId") long venueId, @Param("slotStart") String slotStart,
                      @Param("slotEnd") String slotEnd, @Param("selfId") long selfId);

    /** 编排约束2：同一裁判同日连续执裁（上一场结束后立刻接下一场，间隔小于 90 分钟视为连执） */
    @Select("SELECT COUNT(*) FROM d16_referee_assign ra JOIN d15_schedule s ON s.id = ra.match_id "
            + "WHERE ra.referee_id = #{refereeId} AND ra.match_id <> #{selfId} "
            + "AND DATE(s.match_time) = DATE(#{matchTime}) "
            + "AND ABS(TIMESTAMPDIFF(MINUTE, s.match_time, #{matchTime})) < 90")
    int refereeContinuous(@Param("refereeId") long refereeId, @Param("matchTime") String matchTime,
                          @Param("selfId") long selfId);

    /** 编排约束3：同队两场间隔小于 48 小时 */
    @Select("SELECT COUNT(*) FROM d15_schedule WHERE id <> #{selfId} "
            + "AND (home_team_id IN (#{teamA}, #{teamB}) OR away_team_id IN (#{teamA}, #{teamB})) "
            + "AND ABS(TIMESTAMPDIFF(HOUR, match_time, #{matchTime})) < #{minHours}")
    int teamIntervalConflict(@Param("teamA") long teamA, @Param("teamB") long teamB,
                             @Param("matchTime") String matchTime, @Param("minHours") int minHours,
                             @Param("selfId") long selfId);

    @Select("SELECT COUNT(*) FROM d15_schedule WHERE home_team_id = away_team_id AND event_id = #{eventId}")
    int sameTeamConflict(@Param("eventId") long eventId);

    @Select("SELECT COUNT(*) FROM v_schedule_venue_overlap")
    int venueOverlapCount();

    /** 指定赛事内同场地时段重叠数（发布校验按赛事过滤，避免跨赛事误伤） */
    @Select("SELECT COUNT(*) FROM d15_schedule a JOIN d15_schedule b "
            + "ON a.venue_id = b.venue_id AND a.id < b.id "
            + "AND a.slot_start IS NOT NULL AND b.slot_start IS NOT NULL "
            + "AND a.slot_start < b.slot_end AND b.slot_start < a.slot_end "
            + "WHERE a.event_id = #{eventId} AND b.event_id = #{eventId}")
    int venueOverlapCountByEvent(@Param("eventId") long eventId);

    /** 停赛判定：按 球员 × 赛事 累计（不跨赛事），赛季仅用于汇总展示 */
    @Select("SELECT player_id, event_id, yellow_cards, red_cards FROM v_card_accumulation "
            + "WHERE player_id = #{playerId} AND event_id = #{eventId}")
    Map<String, Object> cardAccumulation(@Param("playerId") long playerId, @Param("eventId") long eventId);

    /** 登录账号 → 裁判档案编号（d07_referee.id）；d16/d19 存的是裁判编号，不是账号编号 */
    @Select("SELECT id FROM d07_referee WHERE user_id = #{userId} LIMIT 1")
    Long refereeIdOf(@Param("userId") long userId);

    /** 某个裁判是否被指派执法该场比赛（裁判端数据范围只限本人被指派的比赛） */
    @Select("SELECT COUNT(*) FROM d16_referee_assign WHERE match_id = #{matchId} AND referee_id = #{refereeId}")
    int countMyAssign(@Param("matchId") long matchId, @Param("refereeId") long refereeId);

    @Select("SELECT COUNT(*) FROM d19_foul_record WHERE player_id = #{playerId} AND event_id = #{eventId} "
            + "AND id <> #{excludeFoulId} AND create_time < #{beforeTime}")
    int yellowBefore(@Param("playerId") long playerId, @Param("eventId") long eventId,
                     @Param("excludeFoulId") long excludeFoulId, @Param("beforeTime") String beforeTime);

    /** 停赛名单：学生只看本人，学校/教练/裁判看全部 */
    @Select("SELECT s.*, a.user_name AS player_name, e.event_name "
            + "FROM d20_suspension s LEFT JOIN d01_account a ON a.id = s.player_id "
            + "LEFT JOIN d10_event e ON e.id = s.event_id "
            + "WHERE (#{playerId} = 0 OR s.player_id = #{playerId}) ORDER BY s.id DESC")
    List<Map<String, Object>> suspensionDetail(@Param("playerId") long playerId);

    /* ===== 消息中心（图 1-47 / 1-49）：按 receiver_id 隔离，五端共用 ===== */

    @Select("SELECT m.*, s.user_name AS sender_name FROM d37_message m "
            + "LEFT JOIN d01_account s ON s.id = m.sender_id "
            + "WHERE (m.receiver_id = #{userId} OR m.receiver_id IS NULL) ORDER BY m.id DESC LIMIT 100")
    List<Map<String, Object>> myMessages(@Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM d37_message "
            + "WHERE (receiver_id = #{userId} OR receiver_id IS NULL) AND read_status = 0")
    int unreadCount(@Param("userId") long userId);

    @Update("UPDATE d37_message SET read_status = 1, update_time = NOW() "
            + "WHERE id = #{id} AND (receiver_id = #{userId} OR receiver_id IS NULL)")
    int markMessageRead(@Param("id") long id, @Param("userId") long userId);

    @Update("UPDATE d37_message SET read_status = 1, update_time = NOW() "
            + "WHERE (receiver_id = #{userId} OR receiver_id IS NULL) AND read_status = 0")
    int markAllMessageRead(@Param("userId") long userId);

    @Select("SELECT season_id, player_id, suspend_records, total_rounds, served_rounds, waived_rounds "
            + "FROM v_suspension_season_summary ORDER BY season_id, player_id")
    List<Map<String, Object>> suspensionSeasonSummary();

    /** 成绩列表：学院端看本院队伍参与的比赛，教练端看本队比赛，学生只看本人所在队伍的比赛，其余看全部 */
    @Select("SELECT s.*, ht.team_name AS home_name, at.team_name AS away_name, sc.match_no "
            + "FROM d21_score s LEFT JOIN d15_schedule sc ON sc.id = s.match_id "
            + "LEFT JOIN d05_team ht ON ht.id = sc.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = sc.away_team_id "
            + "WHERE (#{eventId} = 0 OR s.event_id = #{eventId}) "
            + "AND (#{collegeId} = 0 OR ht.college_id = #{collegeId} OR at.college_id = #{collegeId}) "
            + "AND (#{teamId} = 0 OR sc.home_team_id = #{teamId} OR sc.away_team_id = #{teamId}) "
            + "AND (#{userId} = 0 OR sc.home_team_id IN (SELECT team_id FROM d13_roster WHERE user_id = #{userId} AND list_status = 1) "
            + "                 OR sc.away_team_id IN (SELECT team_id FROM d13_roster WHERE user_id = #{userId} AND list_status = 1)) "
            + "ORDER BY s.id DESC")
    List<Map<String, Object>> scoreDetail(@Param("eventId") long eventId,
                                          @Param("collegeId") long collegeId,
                                          @Param("teamId") long teamId,
                                          @Param("userId") long userId);

    /** 成绩六态流转：带 status 条件做乐观锁 */
    @Update("UPDATE d21_score SET score_status = #{next}, status_version = status_version + 1, "
            + "update_time = NOW() WHERE id = #{id} AND score_status = #{current} AND status_version = #{version}")
    int scoreTransition(@Param("id") long id, @Param("current") String current,
                        @Param("next") String next, @Param("version") long version);

    @Select("SELECT a.*, ht.team_name AS home_name, at.team_name AS away_name, ac.user_name AS applicant_name "
            + "FROM d24_appeal a LEFT JOIN d15_schedule s ON s.id = a.match_id "
            + "LEFT JOIN d05_team ht ON ht.id = s.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = s.away_team_id "
            + "LEFT JOIN d01_account ac ON ac.id = a.applicant_id "
            + "WHERE (#{collegeId} = 0 OR ht.college_id = #{collegeId} OR at.college_id = #{collegeId}) "
            + "AND (#{userId} = 0 OR a.applicant_id = #{userId}) ORDER BY a.id DESC")
    List<Map<String, Object>> appealDetail(@Param("collegeId") long collegeId, @Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM d24_appeal WHERE match_id = #{matchId} AND applicant_id = #{applicantId} "
            + "AND appeal_type = #{appealType}")
    int appealDuplicate(@Param("matchId") long matchId, @Param("applicantId") long applicantId,
                        @Param("appealType") int appealType);

    /** 申诉人必须是本场比赛双方报名名单中的球员（第 17 条），优先读已提交阵容 */
    @Select("SELECT COUNT(*) FROM d15_schedule s WHERE s.id = #{matchId} "
            + "AND (EXISTS (SELECT 1 FROM d13_roster r WHERE r.user_id = #{userId} AND r.list_status = 1 "
            + "  AND r.team_id IN (s.home_team_id, s.away_team_id)) "
            + "OR EXISTS (SELECT 1 FROM d32_lineup l WHERE l.user_id = #{userId} AND l.lineup_status = 1 "
            + "  AND l.match_id = s.id AND l.team_id IN (s.home_team_id, s.away_team_id)))")
    int appealEligible(@Param("matchId") long matchId, @Param("userId") long userId);

    /** 同一赛季同一学生的资格申请（第 15 条：退回后可复用原记录重新提交） */
    @Select("SELECT id, apply_no, review_status, school_review_status FROM d11_qualification "
            + "WHERE season_id = #{seasonId} AND user_id = #{userId} ORDER BY id DESC LIMIT 1")
    Map<String, Object> findQualification(@Param("seasonId") long seasonId, @Param("userId") long userId);

    /** 积分榜：主客队双向统计，胜3平1负0，按积分/净胜球排序 */
    @Select("SELECT team_id, team_name, SUM(played) AS played, SUM(win) AS win, SUM(draw) AS draw, "
            + "SUM(lose) AS lose, SUM(goals_for) AS goals_for, SUM(goals_against) AS goals_against, "
            + "SUM(points) AS points FROM ( "
            + "SELECT m.home_team_id AS team_id, t.team_name, 1 AS played, "
            + "CASE WHEN sc.home_score > sc.away_score THEN 1 ELSE 0 END AS win, "
            + "CASE WHEN sc.home_score = sc.away_score THEN 1 ELSE 0 END AS draw, "
            + "CASE WHEN sc.home_score < sc.away_score THEN 1 ELSE 0 END AS lose, "
            + "sc.home_score AS goals_for, sc.away_score AS goals_against, "
            + "CASE WHEN sc.home_score > sc.away_score THEN 3 WHEN sc.home_score = sc.away_score THEN 1 ELSE 0 END AS points "
            + "FROM d21_score sc JOIN d15_schedule m ON m.id = sc.match_id JOIN d05_team t ON t.id = m.home_team_id "
            + "WHERE sc.score_status IN ('已确认','已公示','已归档') AND (#{eventId} = 0 OR sc.event_id = #{eventId}) "
            + "UNION ALL "
            + "SELECT m.away_team_id AS team_id, t.team_name, 1 AS played, "
            + "CASE WHEN sc.away_score > sc.home_score THEN 1 ELSE 0 END AS win, "
            + "CASE WHEN sc.away_score = sc.home_score THEN 1 ELSE 0 END AS draw, "
            + "CASE WHEN sc.away_score < sc.home_score THEN 1 ELSE 0 END AS lose, "
            + "sc.away_score AS goals_for, sc.home_score AS goals_against, "
            + "CASE WHEN sc.away_score > sc.home_score THEN 3 WHEN sc.away_score = sc.home_score THEN 1 ELSE 0 END AS points "
            + "FROM d21_score sc JOIN d15_schedule m ON m.id = sc.match_id JOIN d05_team t ON t.id = m.away_team_id "
            + "WHERE sc.score_status IN ('已确认','已公示','已归档') AND (#{eventId} = 0 OR sc.event_id = #{eventId}) "
            + ") x GROUP BY team_id, team_name ORDER BY points DESC, goals_for - goals_against DESC")
    List<Map<String, Object>> standings(@Param("eventId") long eventId);

    @Select("SELECT a.id AS player_id, a.user_name AS player_name, t.team_name, COUNT(*) AS goals "
            + "FROM d18_match_event e LEFT JOIN d01_account a ON a.id = e.player_id "
            + "LEFT JOIN d05_team t ON t.id = e.team_id "
            + "LEFT JOIN d15_schedule s ON s.id = e.match_id "
            + "WHERE e.event_type = 1 AND (#{eventId} = 0 OR s.event_id = #{eventId}) "
            + "GROUP BY a.id, a.user_name, t.team_name ORDER BY goals DESC, a.id")
    List<Map<String, Object>> scorerRank(@Param("eventId") long eventId);

    @Select("SELECT COUNT(*) FROM d15_schedule WHERE #{eventId} = 0 OR event_id = #{eventId}")
    int matchCount(@Param("eventId") long eventId);

    /** 队伍数：按赛事分组统计（赛事的参赛队伍即分组表中的队伍）；eventId=0 统计全部队伍 */
    @Select("SELECT COUNT(*) FROM d14_group WHERE #{eventId} = 0 OR event_id = #{eventId}")
    int teamCountByEvent(@Param("eventId") long eventId);

    @Select("SELECT score_status, COUNT(*) AS cnt FROM d21_score "
            + "WHERE #{eventId} = 0 OR event_id = #{eventId} GROUP BY score_status")
    List<Map<String, Object>> scoreStatusStat(@Param("eventId") long eventId);

    @Select("SELECT card_type, COUNT(*) AS cnt FROM d19_foul_record "
            + "WHERE #{eventId} = 0 OR event_id = #{eventId} GROUP BY card_type")
    List<Map<String, Object>> cardStat(@Param("eventId") long eventId);

    /** 当前进行中的赛季（没有则返回 null），供首页/看板显示赛季名 */
    @Select("SELECT id, season_no, season_name FROM d08_season WHERE status = 1 "
            + "ORDER BY id DESC LIMIT 1")
    Map<String, Object> currentSeason();

    /** 某场比赛的在途申诉数（待受理 0 / 已受理 1 都算未裁定）；归档前必须为 0 */
    @Select("SELECT COUNT(*) FROM d24_appeal WHERE match_id = #{matchId} AND appeal_status < 2")
    int pendingAppealsOfMatch(@Param("matchId") long matchId);

    /** 赛季未归档成绩数：状态不为「已归档」且已录分的成绩 */
    @Select("SELECT COUNT(*) FROM d21_score WHERE season_id = #{seasonId} "
            + "AND score_status <> '已归档' AND home_score IS NOT NULL AND away_score IS NOT NULL")
    int unarchivedScoresOfSeason(@Param("seasonId") long seasonId);

    /** 赛季在途申诉数：该赛季比赛下未裁定的申诉 */
    @Select("SELECT COUNT(*) FROM d24_appeal a JOIN d15_schedule s ON s.id = a.match_id "
            + "WHERE s.season_id = #{seasonId} AND a.appeal_status < 2")
    int pendingAppealsOfSeason(@Param("seasonId") long seasonId);

    /** 赛季未结违纪数：处理状态 < 5（5=已结案） */
    @Select("SELECT COUNT(*) FROM d26_discipline_report WHERE handle_status < 5 OR handle_status IS NULL")
    int openDisciplineCount();

    /** 待办按接收人隔离：P15 / P18 / P22 / P28 各端只看自己的待办；userId=0 表示全局（仅学校端） */
    @Select("SELECT t.* FROM d38_todo t WHERE t.todo_status = 0 "
            + "AND (#{userId} = 0 OR t.receiver_id = #{userId} OR t.receiver_id IS NULL) "
            + "ORDER BY t.due_time, t.id")
    List<Map<String, Object>> pendingTodos(@Param("userId") long userId);

    @Select("SELECT * FROM d39_notice WHERE recall_flag = 0 ORDER BY publish_time DESC LIMIT 20")
    List<Map<String, Object>> notices();

    @Select("SELECT s.* FROM d15_schedule s WHERE s.match_status = 3 AND s.id NOT IN "
            + "(SELECT match_id FROM d21_score) ORDER BY s.match_time")
    List<Map<String, Object>> finishedWithoutScore();

    /** 赛季未录分比赛数：赛程已到「待确认」及以上，但成绩记录缺失或比分仍为空 */
    @Select("SELECT COUNT(*) FROM d15_schedule s LEFT JOIN d21_score g ON g.match_id = s.id "
            + "WHERE s.season_id = #{seasonId} AND s.match_status >= 2 "
            + "AND (g.id IS NULL OR g.home_score IS NULL OR g.away_score IS NULL)")
    int unscoredMatchesOfSeason(@Param("seasonId") long seasonId);

    /** 赛季结束/归档：把该赛季下所有赛事置为停用（status=0） */
    @Update("UPDATE d10_event SET status = 0, update_time = NOW() "
            + "WHERE season_id = #{seasonId} AND status = 1")
    int disableEventsOfSeason(@Param("seasonId") long seasonId);

    /** 赛事参赛队伍：已通过学校复核的报名队伍，并标记是否已入组 */
    @Select("SELECT r.team_id, t.team_name, c.college_name, g.id AS group_id, g.group_no "
            + "FROM d12_registration r "
            + "JOIN d05_team t ON t.id = r.team_id "
            + "LEFT JOIN d04_college c ON c.id = t.college_id "
            + "LEFT JOIN d14_group g ON g.team_id = r.team_id AND g.event_id = r.event_id "
            + "WHERE r.event_id = #{eventId} AND r.approve_status = 1 "
            + "ORDER BY (g.id IS NULL) DESC, t.id")
    List<Map<String, Object>> groupCandidates(@Param("eventId") long eventId);

    /** 把队伍加入赛事分组（重复入组由唯一键拦截） */
    @Insert("INSERT INTO d14_group (event_id, group_no, team_id, group_points) "
            + "VALUES (#{eventId}, #{groupNo}, #{teamId}, 0)")
    int addGroupTeam(@Param("eventId") long eventId, @Param("groupNo") String groupNo,
                     @Param("teamId") long teamId);

    /** 把队伍移出赛事分组 */
    @Delete("DELETE FROM d14_group WHERE event_id = #{eventId} AND team_id = #{teamId}")
    int removeGroupTeam(@Param("eventId") long eventId, @Param("teamId") long teamId);

    /** 该队伍是否已通过本赛事报名审核（只有审核通过的队伍才能入组） */
    @Select("SELECT COUNT(*) FROM d12_registration WHERE event_id = #{eventId} "
            + "AND team_id = #{teamId} AND approve_status = 1")
    int approvedTeamOfEvent(@Param("eventId") long eventId, @Param("teamId") long teamId);

    /** 该球员在本赛季是否通过两级资格审核（赛季通用口径：资格对赛季下所有赛事有效） */
    @Select("SELECT COUNT(*) FROM d11_qualification WHERE season_id = #{seasonId} "
            + "AND user_id = #{userId} AND review_status = 1 AND school_review_status = 1")
    int qualifiedOfSeason(@Param("seasonId") long seasonId, @Param("userId") long userId);

    /** 名单中未通过本赛季资格审核的球员姓名列表 */
    @Select("SELECT a.user_name FROM d13_roster r "
            + "LEFT JOIN d01_account a ON a.id = r.user_id "
            + "WHERE r.team_id = #{teamId} AND r.event_id = #{eventId} "
            + "AND NOT EXISTS (SELECT 1 FROM d11_qualification q "
            + "  WHERE q.season_id = #{seasonId} AND q.user_id = r.user_id "
            + "  AND q.review_status = 1 AND q.school_review_status = 1)")
    List<String> unqualifiedNamesOfRoster(@Param("teamId") long teamId, @Param("eventId") long eventId,
                                          @Param("seasonId") long seasonId);

    /** 违纪案件列表：学校端 collegeId=0 看全部；学院端只看本院上报或转给本院核查的 */
    @Select("SELECT r.*, a.user_name AS reporter_name, t.team_name, "
            + "fc.college_name AS from_college_name, tc.college_name AS to_college_name "
            + "FROM d26_discipline_report r "
            + "LEFT JOIN d01_account a ON a.id = r.reporter_id "
            + "LEFT JOIN d05_team t ON t.id = r.team_id "
            + "LEFT JOIN d04_college fc ON fc.id = r.transfer_from_org "
            + "LEFT JOIN d04_college tc ON tc.id = r.transfer_to_org "
            + "WHERE (#{collegeId} = 0 OR t.college_id = #{collegeId} OR r.transfer_to_org = #{collegeId}) "
            + "ORDER BY r.id DESC")
    List<Map<String, Object>> disciplineReportDetail(@Param("collegeId") long collegeId);

    /** 指定学院的负责人账号（d02_user_role.role_code=COLLEGE 且 scope_id=学院），用于转交通知 */
    @Select("SELECT user_id FROM d02_user_role WHERE role_code = 'COLLEGE' AND scope_id = #{collegeId} LIMIT 1")
    Long collegeAdminUserId(@Param("collegeId") long collegeId);

    /**
     * 申诉进度时间线（图 1-21）：把 d24 申诉 + d25 裁定拼成一条可读的处理轨迹。
     * 只用现有字段，不加表、不改 48h 硬规则；公示期延长不开放。
     */
    @Select("SELECT a.id, a.appeal_no, a.appeal_status, a.submit_time, a.accept_time, "
            + "a.base_type, a.base_time, a.deadline_time, a.reason, "
            + "v.verdict_type, v.verdict, v.verdict_time, v.changed, v.score_rollback_flag, "
            + "r.user_name AS reviewer_name FROM d24_appeal a "
            + "LEFT JOIN d25_verdict v ON v.appeal_id = a.id "
            + "LEFT JOIN d01_account r ON r.id = v.reviewer_id "
            + "WHERE (#{collegeId} = 0 OR EXISTS (SELECT 1 FROM d15_schedule s "
            + "  JOIN d05_team ht ON ht.id = s.home_team_id JOIN d05_team at ON at.id = s.away_team_id "
            + "  WHERE s.id = a.match_id AND (ht.college_id = #{collegeId} OR at.college_id = #{collegeId}))) "
            + "AND (#{userId} = 0 OR a.applicant_id = #{userId}) "
            + "ORDER BY a.id DESC")
    List<Map<String, Object>> appealTimeline(@Param("collegeId") long collegeId, @Param("userId") long userId);
}

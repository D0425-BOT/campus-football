package com.campus.football.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

/**
 * 裁判端执裁管理（二层 DFD 的 P16—P18）：
 * 赛前核对（图 1-30）、赛况事件（图 1-31）、异常上报（图 1-32）、
 * 记录单（图 1-33）、执裁档案（图 1-34）、任务变更（图 1-29）。
 */
public interface MatchOpsMapper {

    /* ===== 赛前核对 ===== */

    @Select("SELECT s.id, s.match_no, s.match_time, s.match_status, s.home_team_id, s.away_team_id, "
            + " s.event_id, s.season_id, "
            + " ht.team_name AS home_name, at.team_name AS away_name, v.venue_name "
            + "FROM d15_schedule s LEFT JOIN d05_team ht ON ht.id = s.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = s.away_team_id "
            + "LEFT JOIN d06_venue v ON v.id = s.venue_id WHERE s.id = #{matchId}")
    Map<String, Object> matchInfo(@Param("matchId") long matchId);

    /** 某队某赛事的参赛名单（含球员姓名、号码、位置） */
    @Select("SELECT r.id, r.user_id, r.jersey_no, r.position, r.list_status, a.user_name AS player_name "
            + "FROM d13_roster r LEFT JOIN d01_account a ON a.id = r.user_id "
            + "WHERE r.team_id = #{teamId} AND r.event_id = #{eventId} AND r.list_status = 1 "
            + "ORDER BY r.jersey_no")
    List<Map<String, Object>> rosterOf(@Param("teamId") long teamId, @Param("eventId") long eventId);

    /** 已提交的出场阵容（四端改进第 2 条）：裁判赛前核对优先读这份，没有才回退报名名单 */
    @Select("SELECT l.user_id, r.jersey_no, l.start_flag, l.position, a.user_name AS player_name "
            + "FROM d32_lineup l LEFT JOIN d01_account a ON a.id = l.user_id "
            + "LEFT JOIN d15_schedule s ON s.id = l.match_id "
            + "LEFT JOIN d13_roster r ON r.team_id = l.team_id AND r.user_id = l.user_id AND r.event_id = s.event_id "
            + "WHERE l.match_id = #{matchId} AND l.team_id = #{teamId} AND l.lineup_status = 1 "
            + "ORDER BY l.start_flag DESC, r.jersey_no, l.id")
    List<Map<String, Object>> lineupOf(@Param("matchId") long matchId, @Param("teamId") long teamId);

    /** 教练提交/撤回阵容的专用状态更新：带队伍条件，双重防止跨队篡改 */
    @Update("UPDATE d32_lineup SET lineup_status = #{status} WHERE id = #{id} AND team_id = #{teamId}")
    int setLineupStatus(@Param("id") long id, @Param("status") int status, @Param("teamId") long teamId);

    /** 该赛事中尚未执行完的停赛（exec_status=0 且未豁免） */
    @Select("SELECT p.id, p.player_id, p.suspend_rounds, p.source_card, a.user_name AS player_name "
            + "FROM d20_suspension p LEFT JOIN d01_account a ON a.id = p.player_id "
            + "WHERE p.event_id = #{eventId} AND p.exec_status = 0 AND p.waived = 0")
    List<Map<String, Object>> activeSuspensions(@Param("eventId") long eventId);

    /** 比赛状态更新带原状态条件（乐观锁），防止并发重复开赛/中止 */
    @Update("UPDATE d15_schedule SET match_status = #{status}, update_time = NOW() "
            + "WHERE id = #{matchId} AND match_status = #{expected}")
    int setMatchStatus(@Param("matchId") long matchId, @Param("status") int status, @Param("expected") int expected);

    /* ===== 比赛事件（d18） ===== */

    @Insert("INSERT INTO d18_match_event (match_id, event_minute, event_type, player_id, team_id) "
            + "VALUES (#{matchId}, #{minute}, #{eventType}, #{playerId}, #{teamId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertEvent(Map<String, Object> row);

    @Select("SELECT e.*, a.user_name AS player_name, t.team_name FROM d18_match_event e "
            + "LEFT JOIN d01_account a ON a.id = e.player_id "
            + "LEFT JOIN d05_team t ON t.id = e.team_id "
            + "WHERE e.match_id = #{matchId} ORDER BY e.event_minute, e.id")
    List<Map<String, Object>> events(@Param("matchId") long matchId);

    /** 按进球 / 点球 / 乌龙球事件推算比分（乌龙球计对方进球），用于「按事件统计应为 X:Y」提醒 */
    @Select("SELECT COALESCE(SUM(CASE WHEN ((e.event_type IN (1,2) AND e.team_id = #{homeId}) "
            + "OR (e.event_type = 3 AND e.team_id = #{awayId})) THEN 1 ELSE 0 END), 0) AS home, "
            + "COALESCE(SUM(CASE WHEN ((e.event_type IN (1,2) AND e.team_id = #{awayId}) "
            + "OR (e.event_type = 3 AND e.team_id = #{homeId})) THEN 1 ELSE 0 END), 0) AS away "
            + "FROM d18_match_event e WHERE e.match_id = #{matchId}")
    Map<String, Object> scoreSuggestion(@Param("matchId") long matchId,
                                        @Param("homeId") long homeId, @Param("awayId") long awayId);

    /* ===== 记录单（d23 与 d17） ===== */

    @Select("SELECT * FROM d23_record_sheet WHERE match_id = #{matchId} ORDER BY id DESC LIMIT 1")
    Map<String, Object> recordSheet(@Param("matchId") long matchId);

    @Select("SELECT * FROM d23_record_sheet WHERE id = #{id}")
    Map<String, Object> recordSheetById(@Param("id") long id);

    @Insert("INSERT INTO d23_record_sheet (match_id, recorder_id, check_status, locked, "
            + " home_captain_id, away_captain_id) VALUES (#{matchId}, #{recorderId}, 0, 0, "
            + " #{homeCaptainId}, #{awayCaptainId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRecordSheet(Map<String, Object> row);

    @Update("UPDATE d23_record_sheet SET referee_sign_time = NOW(), update_time = NOW() WHERE id = #{id}")
    int signReferee(@Param("id") long id);

    @Update("UPDATE d23_record_sheet SET home_sign_time = NOW(), update_time = NOW() WHERE id = #{id}")
    int signHome(@Param("id") long id);

    @Update("UPDATE d23_record_sheet SET away_sign_time = NOW(), update_time = NOW() WHERE id = #{id}")
    int signAway(@Param("id") long id);

    @Update("UPDATE d23_record_sheet SET check_status = 1, submit_time = NOW(), locked = 1, "
            + " update_time = NOW() WHERE id = #{id}")
    int submitRecordSheet(@Param("id") long id);

    /** 队长签字凭证：d27 附件 biz_type=3（判罚凭证）、biz_id=记录单编号 */
    @Select("SELECT COUNT(*) FROM d27_attachment WHERE biz_type = 3 AND biz_id = #{recordId}")
    int signProofCount(@Param("recordId") long recordId);

    @Select("SELECT id, file_no, file_name, file_url FROM d27_attachment "
            + "WHERE biz_type = 3 AND biz_id = #{recordId} ORDER BY id DESC LIMIT 1")
    Map<String, Object> latestSignProof(@Param("recordId") long recordId);

    /* ===== 异常中止裁定（四端改进第 7 条）：重赛 / 判负 / 维持比分 ===== */

    @Update("UPDATE d15_schedule SET match_status = #{status}, update_time = NOW() "
            + "WHERE id = #{matchId} AND match_status = 4")
    int resolveAbnormalMatch(@Param("matchId") long matchId, @Param("status") int status);

    @Update("UPDATE d21_score SET home_score = #{home}, away_score = #{away}, score_status = '待确认', "
            + "status_version = status_version + 1, update_time = NOW() WHERE match_id = #{matchId}")
    int setScoreOnVerdict(@Param("matchId") long matchId, @Param("home") int home, @Param("away") int away);

    @Update("UPDATE d21_score SET home_score = NULL, away_score = NULL, score_status = '待开赛', "
            + "status_version = status_version + 1, update_time = NOW() WHERE match_id = #{matchId}")
    int resetScoreForReplay(@Param("matchId") long matchId);

    @Delete("DELETE FROM d18_match_event WHERE match_id = #{matchId}")
    int clearEventsOfMatch(@Param("matchId") long matchId);

    @Delete("DELETE FROM d17_match_record WHERE match_id = #{matchId}")
    int clearRecordOfMatch(@Param("matchId") long matchId);

    @Delete("DELETE FROM d23_record_sheet WHERE match_id = #{matchId}")
    int clearSheetOfMatch(@Param("matchId") long matchId);

    /** 重赛：判罚随之作废，删除本场红黄牌记录（停赛由 SaveOps 端按触发场次豁免） */
    @Delete("DELETE FROM d19_foul_record WHERE match_id = #{matchId}")
    int clearFoulsOfMatch(@Param("matchId") long matchId);

    /** 重赛：本场触发且尚未执行的停赛一并豁免，避免比赛作废却还挂着停赛 */
    @Update("UPDATE d20_suspension SET waived = 1, exec_status = 3, update_time = NOW() "
            + "WHERE match_id = #{matchId} AND exec_status <> 1 AND waived = 0")
    int waiveSuspensionsOfMatch(@Param("matchId") long matchId);

    /* ===== 执裁档案（图 1-34） ===== */

    @Select("SELECT COUNT(*) FROM d16_referee_assign WHERE referee_id = #{refereeId} AND assign_status = 1")
    int assignedCount(@Param("refereeId") long refereeId);

    @Select("SELECT COUNT(*) FROM d19_foul_record WHERE referee_id = #{refereeId}")
    int cardCount(@Param("refereeId") long refereeId);

    @Select("SELECT COUNT(*) FROM d19_foul_record WHERE referee_id = #{refereeId} AND card_type = #{cardType}")
    int cardCountByType(@Param("refereeId") long refereeId, @Param("cardType") int cardType);

    @Select("SELECT COUNT(DISTINCT match_id) FROM d19_foul_record WHERE referee_id = #{refereeId}")
    int recordedMatchCount(@Param("refereeId") long refereeId);

    @Select("SELECT COUNT(*) FROM d25_verdict v JOIN d24_appeal a ON a.id = v.appeal_id "
            + "JOIN d19_foul_record f ON f.match_id = a.match_id "
            + "WHERE f.referee_id = #{refereeId} AND v.verdict_type = '改判'")
    int overruledCount(@Param("refereeId") long refereeId);

    /* ===== 任务变更（图 1-29） ===== */

    @Select("SELECT ra.id, ra.match_id, ra.role_type, ra.assign_status, ra.change_reason, "
            + " ra.assign_time, ra.change_apply_time, s.match_no, s.match_time, "
            + " ht.team_name AS home_name, at.team_name AS away_name, v.venue_name "
            + "FROM d16_referee_assign ra LEFT JOIN d15_schedule s ON s.id = ra.match_id "
            + "LEFT JOIN d05_team ht ON ht.id = s.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = s.away_team_id "
            + "LEFT JOIN d06_venue v ON v.id = s.venue_id "
            + "WHERE ra.referee_id = #{refereeId} ORDER BY s.match_time DESC")
    List<Map<String, Object>> myTasks(@Param("refereeId") long refereeId);

    @Update("UPDATE d16_referee_assign SET assign_status = 1, assign_time = NOW(), update_time = NOW() "
            + "WHERE id = #{id} AND referee_id = #{refereeId}")
    int confirmTask(@Param("id") long id, @Param("refereeId") long refereeId);

    @Update("UPDATE d16_referee_assign SET assign_status = 2, change_reason = #{reason}, "
            + " change_apply_time = NOW(), update_time = NOW() "
            + "WHERE id = #{id} AND referee_id = #{refereeId}")
    int applyChange(@Param("id") long id, @Param("refereeId") long refereeId, @Param("reason") String reason);
}

package com.campus.football.mapper;

import org.apache.ibatis.annotations.*;

import java.util.Map;

/**
 * 学生端个人中心（图 1-42 个人档案与参赛资格申请、图 1-45 数据画像）。
 */
public interface StudentMapper {

    @Select("SELECT id, account_no, user_name, phone, height_cm, weight_kg, play_position, "
            + "sport_exp, emergency_contact, org_id FROM d01_account WHERE id = #{id}")
    Map<String, Object> profileCard(@Param("id") long id);

    @Update("UPDATE d01_account SET height_cm = #{height}, weight_kg = #{weight}, "
            + "play_position = #{position}, sport_exp = #{exp}, emergency_contact = #{contact}, "
            + "update_time = NOW() WHERE id = #{id}")
    int updateProfileCard(@Param("id") long id,
                          @Param("height") Object height,
                          @Param("weight") Object weight,
                          @Param("position") String position,
                          @Param("exp") String exp,
                          @Param("contact") String contact);

    /** 本人所在队伍与号码（用于画像抬头） */
    @Select("SELECT r.jersey_no, r.position, t.team_name, t.id AS team_id "
            + "FROM d13_roster r LEFT JOIN d05_team t ON t.id = r.team_id "
            + "WHERE r.user_id = #{uid} AND r.list_status = 1 ORDER BY r.id DESC LIMIT 1")
    Map<String, Object> myRoster(@Param("uid") long uid);

    /* d18.event_type 为 TINYINT：1 进球 / 2 点球 / 3 乌龙球 / 4 助攻 */
    @Select("SELECT COUNT(*) FROM d18_match_event WHERE player_id = #{uid} AND event_type IN (1,2)")
    int goals(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d18_match_event WHERE player_id = #{uid} AND event_type = 4")
    int assists(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d18_match_event WHERE player_id = #{uid} AND event_type = 3")
    int ownGoals(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d19_foul_record WHERE player_id = #{uid} AND card_type = 1")
    int yellowCards(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d19_foul_record WHERE player_id = #{uid} AND card_type = 2")
    int redCards(@Param("uid") long uid);

    @Select("SELECT COALESCE(SUM(suspend_rounds), 0) FROM d20_suspension "
            + "WHERE player_id = #{uid} AND waived = 0")
    int suspendRounds(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d29_checkin WHERE user_id = #{uid}")
    int checkinTotal(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d29_checkin WHERE user_id = #{uid} AND checkin_status = 1")
    int checkinOk(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d30_leave WHERE user_id = #{uid}")
    int leaveCount(@Param("uid") long uid);

    @Select("SELECT COUNT(*) FROM d30_leave WHERE user_id = #{uid} AND approve_status = 1")
    int approvedLeaveCount(@Param("uid") long uid);

    /** 应出勤次数：本人所在队伍已下发的训练计划数（与教练端出勤汇总同一口径） */
    @Select("SELECT COUNT(*) FROM d28_training_plan p WHERE p.publish_status = 1 "
            + "AND p.team_id IN (SELECT team_id FROM d13_roster WHERE user_id = #{uid} AND list_status = 1)")
    int plannedCount(@Param("uid") long uid);

    /** 本人是否在指定队伍的有效名单里（请假前核对训练计划归属） */
    @Select("SELECT COUNT(*) FROM d13_roster WHERE user_id = #{uid} AND team_id = #{teamId} AND list_status = 1")
    int inMyTeam(@Param("uid") long uid, @Param("teamId") long teamId);

    /** 最近 10 场本人所在队伍参与、且已公示的比赛（学生数据范围限本人本队） */
    @Select("SELECT s.match_no, s.match_time, sc.home_score, sc.away_score, sc.score_status, "
            + " ht.team_name AS home_name, at.team_name AS away_name "
            + "FROM d21_score sc JOIN d15_schedule s ON s.id = sc.match_id "
            + "LEFT JOIN d05_team ht ON ht.id = s.home_team_id "
            + "LEFT JOIN d05_team at ON at.id = s.away_team_id "
            + "WHERE sc.score_status IN ('已确认','已公示','已归档') "
            + " AND (s.home_team_id IN (SELECT team_id FROM d13_roster WHERE user_id = #{uid} AND list_status = 1) "
            + "   OR s.away_team_id IN (SELECT team_id FROM d13_roster WHERE user_id = #{uid} AND list_status = 1)) "
            + "ORDER BY s.match_time DESC LIMIT 10")
    java.util.List<Map<String, Object>> recentMatches(@Param("uid") long uid);
}

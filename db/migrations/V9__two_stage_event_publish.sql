-- =====================================================================================
-- V9 增量迁移：赛事发布改为两级下发（学校 → 各学院管理员 → 本院主教练）
-- 适用：已有 campus_football 库；幂等可重复执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V9__two_stage_event_publish.sql
--
-- 业务口径（用户拍板 A/A/A/A）：
--   1. 学校点「发布赛事」→ 只发给各学院管理员（biz_type=7 待转发）
--   2. 学院管理员手动点「转发给本院主教练」→ 才给本院主教练发报名待办（biz_type=8 待报名）
--   3. 只发给主教练，不发副教练；严格两级，学院不转发教练就收不到；无超时兜底
--   4. 补发赛事 8/9（其 season_id=10 无队伍，旧逻辑按队伍找学院发不出，新逻辑按全体学院管理员可覆盖）
--
-- 待办码值：7=赛事发布待学院转发，8=赛事报名待主教练办理
-- 不新增数据表，D1—D40 不变。
-- =====================================================================================

SET NAMES utf8mb4;

-- 1) 报名菜单根治：学生端移除、教练端补回。
--    根因：sample_data.sql 里第 553 行仍写 STUDENT/M03_REGISTER，启动顺序是
--    「迁移 → sample_data」，旧版 V8 每次都被演示数据冲回学生端。
--    这次 sample_data.sql 已同步改为 COACH，本迁移再兜底一次，老库立即生效。
DELETE FROM d03_permission WHERE role_code = 'STUDENT' AND menu_code = 'M03_REGISTER';
INSERT INTO d03_permission (`role_id`, `role_code`, `menu_code`, `api_path`, `perm_type`)
SELECT 4, 'COACH', 'M03_REGISTER', '/api/m03/apply', 1
WHERE NOT EXISTS (
  SELECT 1 FROM d03_permission WHERE role_code = 'COACH' AND menu_code = 'M03_REGISTER'
);

-- 2) 清理旧逻辑遗留：学校直接发给教练/其他非学院管理员的赛事报名待办（biz_type=7）。
--    新口径下 biz_type=7 的接收人只能是学院管理员，否则教练端会看到无权转发的待办。
DELETE t FROM d38_todo t
JOIN d01_account a ON a.id = t.receiver_id
WHERE t.biz_type = 7 AND (a.default_role <> 2 OR a.org_id IS NULL OR a.org_id <= 0);

-- 3) 补发：所有已发布赛事 → 各学院管理员（biz_type=7 待办 + 系统消息），幂等。
--    按「全体学院管理员」而非「赛季参赛队伍所属学院」下发，赛事 8/9 挂在无队伍的赛季 10 也能补发到位。
INSERT INTO d38_todo (`todo_no`, `receiver_id`, `biz_type`, `biz_id`, `todo_status`, `due_time`)
SELECT CONCAT('EVTD', e.id, '-', a.id), a.id, 7, e.id, 0, e.reg_deadline
FROM d10_event e
JOIN d01_account a ON a.default_role = 2 AND a.org_id > 0 AND a.account_status = 1
LEFT JOIN d38_todo t ON t.biz_type = 7 AND t.biz_id = e.id AND t.receiver_id = a.id
WHERE e.publish_status = 1 AND e.status = 1 AND t.id IS NULL;

INSERT INTO d37_message (`msg_no`, `sender_id`, `receiver_id`, `msg_type`, `title`, `content`, `read_status`, `send_time`)
SELECT CONCAT('EVTM', e.id, '-', a.id), 1, a.id, 1,
       CONCAT('赛事开放报名：', e.event_name),
       CONCAT('「', e.event_name, '」已由学校发布，请转发给本院主教练并组织报名。报名截止：',
              IFNULL(DATE_FORMAT(e.reg_deadline, '%Y-%m-%d %H:%i:%s'), '未设置')),
       0, NOW()
FROM d10_event e
JOIN d01_account a ON a.default_role = 2 AND a.org_id > 0 AND a.account_status = 1
LEFT JOIN d37_message m ON m.msg_no = CONCAT('EVTM', e.id, '-', a.id)
WHERE e.publish_status = 1 AND e.status = 1 AND m.id IS NULL;

-- 4) 确认结果
SELECT '报名菜单' AS item, role_code, menu_code FROM d03_permission WHERE menu_code = 'M03_REGISTER' ORDER BY role_code;
SELECT '待学院转发' AS item, biz_type, COUNT(*) AS cnt FROM d38_todo WHERE biz_type = 7 GROUP BY biz_type;
SELECT '赛事发布状态' AS item, id, event_name, publish_status FROM d10_event ORDER BY id;

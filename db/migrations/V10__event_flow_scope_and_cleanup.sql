-- =====================================================================================
-- V10 增量迁移：赛事删除联动 + 教练端本队数据隔离
-- 适用：已有 campus_football 库；幂等可重复执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V10__event_flow_scope_and_cleanup.sql
--
-- 业务口径：
--   1. 删除「某个赛事 d10_event」时，必须清理该赛事对应的两级待办：
--      biz_type=7（学院待转发）、biz_type=8（教练待报名），biz_id=event_id。
--   2. 教练端资格审核/报送记录只能看本人执教队伍，不再按 0 值哨兵放行全量。
--      d11_qualification 增加 team_id（申报队伍），历史按 d13_roster 回填。
--   3. 系统消息增加 biz_type/biz_id，便于撤销发布/删除赛事时一并清理关联通知。
-- 不新增数据表，D1—D40 不变。
-- =====================================================================================

SET NAMES utf8mb4;

-- 1) d11_qualification.team_id：资格申请的申报队伍（教练端按本队过滤）
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd11_qualification' AND COLUMN_NAME = 'team_id');
SET @s = IF(@c = 0,
  'ALTER TABLE `d11_qualification` ADD COLUMN `team_id` BIGINT NULL COMMENT ''【补充】申报队伍，教练端按本队隔离'' AFTER `season_id`',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c = (SELECT COUNT(*) FROM information_schema.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd11_qualification' AND INDEX_NAME = 'idx_d11_team');
SET @s = IF(@c = 0,
  'CREATE INDEX `idx_d11_team` ON `d11_qualification` (`team_id`)',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 历史回填：同一学生同一赛季若在多支队伍名单中出现，取编号最小的队伍；回填不到的保持 NULL
UPDATE `d11_qualification` q
JOIN (
  SELECT user_id, season_id, MIN(team_id) AS team_id
  FROM `d13_roster`
  WHERE team_id IS NOT NULL
  GROUP BY user_id, season_id
) r ON r.user_id = q.user_id AND r.season_id = q.season_id
SET q.team_id = r.team_id
WHERE q.team_id IS NULL;

-- 2) d37_message.biz_type / biz_id：系统消息挂到具体业务对象，删除赛事时可清理
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd37_message' AND COLUMN_NAME = 'biz_type');
SET @s = IF(@c = 0,
  'ALTER TABLE `d37_message` ADD COLUMN `biz_type` TINYINT NULL COMMENT ''【补充】业务类型：7待学院转发 8待教练报名'' AFTER `msg_type`',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd37_message' AND COLUMN_NAME = 'biz_id');
SET @s = IF(@c = 0,
  'ALTER TABLE `d37_message` ADD COLUMN `biz_id` BIGINT NULL COMMENT ''【补充】业务对象编号，赛事发布时为 event_id'' AFTER `biz_type`',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c = (SELECT COUNT(*) FROM information_schema.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd37_message' AND INDEX_NAME = 'idx_d37_biz');
SET @s = IF(@c = 0,
  'CREATE INDEX `idx_d37_biz` ON `d37_message` (`biz_type`, `biz_id`)',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 历史两级发布消息回填：仅回填本系统生成的三类标题，避免误伤其它通知
UPDATE `d37_message` m
JOIN `d10_event` e ON m.title LIKE CONCAT('%', e.event_name, '%')
SET m.biz_type = 7, m.biz_id = e.id
-- 注意：标题实际用全角冒号「：」，旧版这里写半角「:」导致回填全落空；
-- 统一改用宽松前缀匹配（全角/半角通吃），并由 V11 迁移再兜底一次。
WHERE m.biz_id IS NULL
  AND (m.title LIKE '赛事待转发%' OR m.title LIKE '赛事开放报名%');

UPDATE `d37_message` m
JOIN `d10_event` e ON m.title LIKE CONCAT('%', e.event_name, '%')
SET m.biz_type = 8, m.biz_id = e.id
WHERE m.biz_id IS NULL AND m.title LIKE '赛事报名%';

-- 3) 修复历史脏数据：赛事已不存在但待办/消息仍挂着的两级通知
DELETE t FROM `d38_todo` t
LEFT JOIN `d10_event` e ON e.id = t.biz_id
WHERE t.biz_type IN (7, 8) AND e.id IS NULL;

DELETE m FROM `d37_message` m
LEFT JOIN `d10_event` e ON e.id = m.biz_id
WHERE m.biz_type IN (7, 8) AND m.biz_id IS NOT NULL AND e.id IS NULL;

SELECT 'V10 完成' AS item,
       (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd11_qualification' AND COLUMN_NAME = 'team_id') AS d11_team_id,
       (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd37_message' AND COLUMN_NAME = 'biz_id') AS d37_biz_id,
       (SELECT COUNT(*) FROM d38_todo WHERE biz_type IN (7,8)) AS two_stage_todos;

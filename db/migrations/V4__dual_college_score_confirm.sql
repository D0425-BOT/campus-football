-- =====================================================================================
-- V4 增量迁移：成绩双方学院分别确认（主队学院 + 客队学院都要确认）
-- 适用：已有 campus_football 库；全新安装请直接跑 db/schema.sql（已含同名字段）
-- 幂等：MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断后动态执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V4__dual_college_score_confirm.sql
--
-- 规则：成绩六态不变。待确认 → 已确认 需要参赛双方学院各自确认一次；
--       第一方确认后仍停留在「待确认」，双方都确认才流转到「已确认」。
--       同一学院两支队伍的内战，该学院一次确认即视为双方均已确认。
-- =====================================================================================

-- ---- d21_score：双方学院确认标记 ----
SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd21_score' AND COLUMN_NAME = 'home_confirm_status');
SET @sql = IF(@col = 0,
    'ALTER TABLE d21_score ADD COLUMN `home_confirm_status` TINYINT NOT NULL DEFAULT 0 COMMENT ''【补充】主队所属学院确认 0未确认 1已确认'' AFTER `confirm_time`',
    'SELECT ''skip: d21.home_confirm_status exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd21_score' AND COLUMN_NAME = 'home_confirm_time');
SET @sql = IF(@col = 0,
    'ALTER TABLE d21_score ADD COLUMN `home_confirm_time` DATETIME NULL COMMENT ''【补充】主队学院确认时间'' AFTER `home_confirm_status`',
    'SELECT ''skip: d21.home_confirm_time exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd21_score' AND COLUMN_NAME = 'home_confirm_by');
SET @sql = IF(@col = 0,
    'ALTER TABLE d21_score ADD COLUMN `home_confirm_by` BIGINT NULL COMMENT ''【补充】主队学院确认人账号id'' AFTER `home_confirm_time`',
    'SELECT ''skip: d21.home_confirm_by exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd21_score' AND COLUMN_NAME = 'away_confirm_status');
SET @sql = IF(@col = 0,
    'ALTER TABLE d21_score ADD COLUMN `away_confirm_status` TINYINT NOT NULL DEFAULT 0 COMMENT ''【补充】客队所属学院确认 0未确认 1已确认'' AFTER `home_confirm_by`',
    'SELECT ''skip: d21.away_confirm_status exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd21_score' AND COLUMN_NAME = 'away_confirm_time');
SET @sql = IF(@col = 0,
    'ALTER TABLE d21_score ADD COLUMN `away_confirm_time` DATETIME NULL COMMENT ''【补充】客队学院确认时间'' AFTER `away_confirm_status`',
    'SELECT ''skip: d21.away_confirm_time exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd21_score' AND COLUMN_NAME = 'away_confirm_by');
SET @sql = IF(@col = 0,
    'ALTER TABLE d21_score ADD COLUMN `away_confirm_by` BIGINT NULL COMMENT ''【补充】客队学院确认人账号id'' AFTER `away_confirm_time`',
    'SELECT ''skip: d21.away_confirm_by exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---- 老数据兼容：已经走完确认的成绩（已确认/已公示/已归档）视为双方已确认，避免历史数据卡在状态机 ----
UPDATE d21_score
   SET home_confirm_status = 1,
       away_confirm_status = 1,
       home_confirm_time = COALESCE(confirm_time, update_time),
       away_confirm_time = COALESCE(confirm_time, update_time)
 WHERE score_status IN ('已确认','已公示','已归档')
   AND (home_confirm_status = 0 OR away_confirm_status = 0);

-- ---- 确认结果 ----
SELECT COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd21_score' AND COLUMN_NAME LIKE '%confirm%'
ORDER BY ORDINAL_POSITION;

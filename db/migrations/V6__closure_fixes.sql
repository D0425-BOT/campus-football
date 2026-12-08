-- =====================================================================================
-- V6 增量迁移：业务闭环收口（违纪结案字段）
-- 适用：已有 campus_football 库；全新安装直接跑 db/schema.sql（已含同名字段）
-- 幂等：MySQL 8.0 无 ADD COLUMN IF NOT EXISTS，用 information_schema 判断后动态执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V6__closure_fixes.sql
--
-- 说明：本轮其余修复（停赛自动核销 / 归档卡申诉 / 改判解耦 / 名单撤回 / 申诉受理）
--       全部复用现有字段，只有「违纪案件结案」需要落处理决定与时间/经办人三列。
--       不新增数据表，D1—D40 不变。
-- =====================================================================================

SET @db = DATABASE();

-- d26 结案：处理决定 / 结案时间 / 结案人
SET @c1 = (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'handle_result');
SET @sql = IF(@c1 = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `handle_result` VARCHAR(255) NULL COMMENT ''【补充】学校结案处理决定（警告/停赛/扣分/取消资格等）'' AFTER `check_time`',
    'SELECT ''skip: d26.handle_result exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c2 = (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'close_time');
SET @sql = IF(@c2 = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `close_time` DATETIME NULL COMMENT ''【补充】结案时间（handle_status=5）'' AFTER `handle_result`',
    'SELECT ''skip: d26.close_time exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c3 = (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'close_by');
SET @sql = IF(@c3 = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `close_by` BIGINT NULL COMMENT ''【补充】结案经办人账号'' AFTER `close_time`',
    'SELECT ''skip: d26.close_by exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---- 确认结果 ----
SELECT COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd26_discipline_report'
  AND COLUMN_NAME IN ('handle_result', 'close_time', 'close_by');

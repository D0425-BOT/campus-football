-- =====================================================================================
-- V5 增量迁移：赛事报名截止时间
-- 适用：已有 campus_football 库；全新安装请直接跑 db/schema.sql（已含同名字段）
-- 幂等：MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断后动态执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V5__event_registration_deadline.sql
--
-- 规则：报名（名单加人 / 首次报送 / 退回后重新报送）必须在赛事报名截止时刻之前完成。
--       reg_deadline IS NULL 表示不限制；截止时间含该时刻，超过即拦下。
-- =====================================================================================

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd10_event' AND COLUMN_NAME = 'reg_deadline');
-- 只在「本次真的新增了字段」时补默认截止时间；后续学校主动清空表示不限制，重启不得覆盖。
SET @added = IF(@col = 0, 1, 0);
SET @sql = IF(@col = 0,
    'ALTER TABLE d10_event ADD COLUMN `reg_deadline` DATETIME NULL COMMENT ''【补充】报名截止时刻（含该时刻）；NULL=不限制，学校端在赛事配置中维护'' AFTER `status`',
    'SELECT ''skip: d10.reg_deadline exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 老赛事兜底：未配置截止时间的，从迁移时刻起给 30 天报名窗口，避免演示数据被立刻全部锁死。
-- 学校端可在「赛季赛事 → 赛事配置」里改成任意时刻；清空则恢复为不限制。
UPDATE d10_event
   SET reg_deadline = DATE_ADD(NOW(), INTERVAL 30 DAY)
 WHERE @added = 1 AND reg_deadline IS NULL;

-- ---- 确认结果 ----
SELECT COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd10_event' AND COLUMN_NAME = 'reg_deadline';

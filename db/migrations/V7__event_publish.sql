-- =====================================================================================
-- V7 增量迁移：赛事发布开关
-- 适用：已有 campus_football 库；全新安装直接跑 db/schema.sql（已含同名字段）
-- 幂等：MySQL 8.0 无 ADD COLUMN IF NOT EXISTS，用 information_schema 判断后动态执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V7__event_publish.sql
--
-- 说明：新建赛事默认 publish_status=0（草稿），学校点「发布」后改成 1。
--       学院端报名页只显示已发布赛事，并通过待办 + 消息通知各学院报名。
--       与 d10_event.status 互不干扰（status 仍由赛季生命周期控制）。
--       不新增数据表，D1—D40 不变。
-- =====================================================================================

SET @db = DATABASE();

SET @c1 = (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd10_event' AND COLUMN_NAME = 'publish_status');
SET @sql = IF(@c1 = 0,
    'ALTER TABLE d10_event ADD COLUMN `publish_status` TINYINT NOT NULL DEFAULT 0 COMMENT ''【补充】赛事发布状态：0草稿未发布，1已发布（学院端仅可见已发布赛事）'' AFTER `status`',
    'SELECT ''skip: d10.publish_status exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 存量赛事视为已发布，避免升级后学院端报名列表突然变空
UPDATE d10_event SET publish_status = 1 WHERE publish_status IS NULL OR publish_status = 0;

-- ---- 确认结果 ----
SELECT COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd10_event' AND COLUMN_NAME = 'publish_status';

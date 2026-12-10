-- =====================================================================================
-- V12 增量迁移：按赛制确定每场应派裁判人数
-- 适用：已有 campus_football 库；全新安装直接跑 db/schema.sql（已含同名字段）
-- 幂等：MySQL 8.0 无 ADD COLUMN IF NOT EXISTS，用 information_schema 判断后动态执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V12__referee_count_by_event_type.sql
--
-- 规则：十一人制（d10_event.event_type=1）每场 3 名裁判（1 主裁 + 2 助理裁判）；
--       五人制（event_type=2）每场 1 名裁判（1 主裁）。
--       人数取自赛季规则表 d09_rule，不新增业务表，D1—D40 不变。
--       存量指派记录不自动补人，由「一键指派」按缺口补齐，开赛前按人数校验。
-- =====================================================================================

SET @db = DATABASE();

SET @c1 = (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd09_rule' AND COLUMN_NAME = 'referees_11side');
SET @sql = IF(@c1 = 0,
    'ALTER TABLE d09_rule ADD COLUMN `referees_11side` TINYINT NOT NULL DEFAULT 3 COMMENT ''【补充】十一人制每场应派裁判人数（1主裁+2助理）'' AFTER `referee_daily_limit`',
    'SELECT ''skip: d09.referees_11side exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c2 = (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd09_rule' AND COLUMN_NAME = 'referees_5side');
SET @sql = IF(@c2 = 0,
    'ALTER TABLE d09_rule ADD COLUMN `referees_5side` TINYINT NOT NULL DEFAULT 1 COMMENT ''【补充】五人制每场应派裁判人数（1主裁）'' AFTER `referees_11side`',
    'SELECT ''skip: d09.referees_5side exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 老库的规则行补齐默认值（ADD COLUMN 已有默认值，这里仅兜底异常 0 值）
UPDATE d09_rule SET referees_11side = 3 WHERE referees_11side IS NULL OR referees_11side = 0;
UPDATE d09_rule SET referees_5side = 1 WHERE referees_5side IS NULL OR referees_5side = 0;

-- 规程正文补一句，便于在规则页看到新口径（已包含则不动）
UPDATE d09_rule
   SET rule_text = CONCAT(rule_text, '；十一人制每场派3名裁判、五人制每场派1名裁判')
 WHERE rule_text IS NOT NULL AND rule_text NOT LIKE '%十一人制每场派3名裁判%';

-- ---- 确认结果 ----
SELECT COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'd09_rule'
  AND COLUMN_NAME IN ('referees_11side', 'referees_5side');

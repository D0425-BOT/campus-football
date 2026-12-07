-- =====================================================================================
-- V2 增量迁移：账号注销留存（1-7） + 违纪跨院转交（1-28）
-- 适用：已有 campus_football 库、不想清库重建的场景
-- 全新安装：直接跑 db/schema.sql 即可，本脚本无需执行
-- 幂等：MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断后动态执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V2__account_logout_discipline_transfer.sql
-- =====================================================================================

-- ---- d01_account：注销时间与原因 ----
SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd01_account' AND COLUMN_NAME = 'logout_time');
SET @sql = IF(@col = 0,
    'ALTER TABLE d01_account ADD COLUMN `logout_time` DATETIME NULL COMMENT ''【补充】注销时间（注销后历史数据保留，账号不可登录）'' AFTER `emergency_contact`',
    'SELECT ''skip: d01_account.logout_time exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd01_account' AND COLUMN_NAME = 'logout_reason');
SET @sql = IF(@col = 0,
    'ALTER TABLE d01_account ADD COLUMN `logout_reason` VARCHAR(255) NULL COMMENT ''【补充】注销原因'' AFTER `logout_time`',
    'SELECT ''skip: d01_account.logout_reason exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 账号状态注释扩展为 1正常 2注销 0冻结（注释变更无副作用，重复执行安全）
ALTER TABLE d01_account MODIFY COLUMN `account_status` TINYINT NOT NULL DEFAULT 1
    COMMENT '【基线v2】账号状态 1正常 2注销 0冻结';

-- ---- d26_discipline_report：跨院转交与核查 ----
SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'transfer_from_org');
SET @sql = IF(@col = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `transfer_from_org` BIGINT NULL COMMENT ''【补充】转出学院（跨院核查）'' AFTER `update_time`',
    'SELECT ''skip: d26 transfer fields exist'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'transfer_to_org');
SET @sql = IF(@col = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `transfer_to_org` BIGINT NULL COMMENT ''【补充】接收学院（跨院核查）'' AFTER `transfer_from_org`',
    'SELECT ''skip: d26.transfer_to_org exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'transfer_status');
SET @sql = IF(@col = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `transfer_status` TINYINT NOT NULL DEFAULT 0 COMMENT ''【补充】转交状态 0未转交 1待核查 2已核查'' AFTER `transfer_to_org`',
    'SELECT ''skip: d26.transfer_status exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'transfer_time');
SET @sql = IF(@col = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `transfer_time` DATETIME NULL COMMENT ''【补充】转交时间'' AFTER `transfer_status`',
    'SELECT ''skip: d26.transfer_time exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'transfer_reason');
SET @sql = IF(@col = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `transfer_reason` VARCHAR(255) NULL COMMENT ''【补充】转交原因'' AFTER `transfer_time`',
    'SELECT ''skip: d26.transfer_reason exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'check_opinion');
SET @sql = IF(@col = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `check_opinion` TEXT NULL COMMENT ''【补充】接收学院核查意见'' AFTER `transfer_reason`',
    'SELECT ''skip: d26.check_opinion exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME = 'check_time');
SET @sql = IF(@col = 0,
    'ALTER TABLE d26_discipline_report ADD COLUMN `check_time` DATETIME NULL COMMENT ''【补充】核查完成时间'' AFTER `check_opinion`',
    'SELECT ''skip: d26.check_time exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---- 确认结果 ----
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND ((TABLE_NAME = 'd01_account' AND COLUMN_NAME IN ('logout_time','logout_reason'))
    OR (TABLE_NAME = 'd26_discipline_report' AND COLUMN_NAME LIKE 'transfer%'
        OR COLUMN_NAME IN ('check_opinion','check_time')))
ORDER BY TABLE_NAME, ORDINAL_POSITION;

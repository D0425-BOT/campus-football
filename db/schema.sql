-- =====================================================================================
-- 东大足球联赛管理系统的设计与实现 —— 数据库建库脚本
-- 数据库：MySQL 8.0 / InnoDB / utf8mb4 / utf8mb4_0900_ai_ci
-- 生成依据：《概要设计》表 1-7 ~ 表 1-46（D1—D40，40 张表）
--           《业务规则基线说明（v2）》（2026-11-14 生效，优先级高于四份最终版文档）
--
-- 【建库方式】A + C：本脚本一次建齐 40 张表；后续结构变更一律走 migrations/V2__xxx.sql
--             增量脚本，禁止在 Spring Boot 中启用 hibernate/JPA 的 ddl-auto，
--             也不用 create-drop / update 反向生成表。
-- 【幂等性】CREATE DATABASE IF NOT EXISTS + CREATE TABLE IF NOT EXISTS +
--           CREATE OR REPLACE VIEW + INSERT IGNORE，可重复执行；
--           若需清空重建，请手工执行文件末尾「附：重置脚本」中已注释的 DROP 语句。
-- 【执行】mysql -uroot -p < schema.sql
--
-- -------------------------------------------------------------------------------------
-- 【状态与编码字典】（与基线 v2 一致，代码实现须按此对照）
--   角色 role_code / default_role：1 SCHOOL 学校端 / 2 COLLEGE 学院端 / 3 REFEREE 裁判端
--                                 4 COACH 教练端 / 5 STUDENT 学生端
--   数据范围 scope_type：1 全校 / 2 本院 / 3 本队 / 4 本人；scope_id=0 表示不限范围
--   成绩 6 态 score_status：待开赛→进行中→待确认→已确认→已公示→已归档（逐级流转，
--                            UPDATE ... WHERE id=? AND score_status=当前值，影响行数 0 则重试）
--   牌型 card_type：1 黄牌 / 2 红牌；黄牌累计 2 张停 1 场，红牌停 1 场
--   停赛累计维度：球员 × 赛事（d19/d20 的 event_id），换赛事清零、不跨赛事累计；
--                  season_id 仅用于按赛季汇总展示，不回写、不参与判定
--   名单人数：11–20 人；学院初审 → 学校复核两级资格审核，通过后锁定
--   公示期 48 小时；申诉须在「比赛结束或公示结束后 48 小时内」提交（起算点沿用 v1，
--              未改为公示发布起算）；同一事项只可申诉一次
--   编排三约束：① 同一场地同一时段只排一场 ② 同一裁判同日不得连续执裁两场
--               ③ 同一队伍两场间隔 ≥48 小时；不设裁判同日总场次上限
-- -------------------------------------------------------------------------------------
-- 【表名对照】D1 d01_account ... D40 d40_statistics，每张表的 COMMENT 均写明 D 编号与中文名。
-- 【测试账号】5 个，密码统一 Football@2026（BCrypt 哈希已写入，可直接对接
--              Spring Security BCryptPasswordEncoder）；正式环境务必改密。
-- =====================================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `campus_football` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `campus_football`;


-- =====================================================================================
-- 一、五端账号与权限底座（D1—D3）
-- =====================================================================================


-- D1 账号表（对应概要设计表 1-7）
CREATE TABLE IF NOT EXISTS `d01_account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `account_no` VARCHAR(32) NULL COMMENT '学号或工号，登录账号',
  `user_name` VARCHAR(50) NULL COMMENT '姓名',
  `phone` VARCHAR(20) NULL COMMENT '绑定手机号',
  `password_hash` VARCHAR(255) NULL COMMENT '密码哈希',
  `default_role` TINYINT NULL COMMENT '默认角色类型',
  `org_id` BIGINT NULL COMMENT '所属学院或队伍',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `account_status` TINYINT NOT NULL DEFAULT 1 COMMENT '【基线v2】账号状态 1正常 2注销 0冻结',
  `last_login_time` DATETIME NULL COMMENT '【补充】最后登录时间',
  `height_cm` DECIMAL(5,1) NULL COMMENT '【补充】身高(cm)，图1-4/1-42 个人档案',
  `weight_kg` DECIMAL(5,1) NULL COMMENT '【补充】体重(kg)，图1-4/1-42 个人档案',
  `play_position` VARCHAR(16) NULL COMMENT '【补充】场上位置，图1-4/1-42 个人档案',
  `sport_exp` VARCHAR(255) NULL COMMENT '【补充】运动经历，图1-4/1-42 个人档案',
  `emergency_contact` VARCHAR(64) NULL COMMENT '【补充】紧急联系人，图1-4 个人档案',
  `logout_time` DATETIME NULL COMMENT '【补充】注销时间（注销后历史数据保留，账号不可登录）',
  `logout_reason` VARCHAR(255) NULL COMMENT '【补充】注销原因',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d01_account_no` (account_no),
  KEY `idx_d01_org` (org_id),
  KEY `idx_d01_role` (default_role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D1 账号表';


-- D2 用户角色关联表（对应概要设计表 1-8）
CREATE TABLE IF NOT EXISTS `d02_user_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT NULL COMMENT '用户编号',
  `role_id` BIGINT NULL COMMENT '角色编号',
  `scope_type` TINYINT NULL COMMENT '数据范围类型（全校/本院/本队/本人）',
  `scope_id` BIGINT NOT NULL DEFAULT 0 COMMENT '范围对象编号；0=不限范围（全校）',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `role_code` VARCHAR(32) NOT NULL DEFAULT '' COMMENT '【基线v2】角色编码 SCHOOL/COLLEGE/REFEREE/COACH/STUDENT',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d02_user_role` (user_id, role_id, scope_type, scope_id),
  KEY `idx_d02_role_code` (role_code),
  CONSTRAINT `fk_d02_user_role_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D2 用户角色关联表';


-- D3 权限表（对应概要设计表 1-9）
CREATE TABLE IF NOT EXISTS `d03_permission` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `role_id` BIGINT NULL COMMENT '角色编号',
  `menu_code` VARCHAR(64) NULL COMMENT '菜单或按钮编码',
  `api_path` VARCHAR(128) NULL COMMENT '可访问接口路径',
  `perm_type` TINYINT NULL COMMENT '权限类型',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `role_code` VARCHAR(32) NOT NULL DEFAULT '' COMMENT '【基线v2】角色编码，与 d02_user_role.role_code 对应',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d03_permission` (role_id, menu_code, api_path),
  KEY `idx_d03_role` (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D3 权限表';


-- =====================================================================================
-- 二、赛季与基础数据（D4—D10）
-- =====================================================================================


-- D4 学院表（对应概要设计表 1-10）
CREATE TABLE IF NOT EXISTS `d04_college` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `college_no` VARCHAR(32) NULL COMMENT '学院编号',
  `college_name` VARCHAR(64) NULL COMMENT '学院名称',
  `contact_name` VARCHAR(50) NULL COMMENT '学院体育工作负责人',
  `contact_phone` VARCHAR(20) NULL COMMENT '联系电话',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d04_college_no` (college_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D4 学院表';


-- D5 队伍表（对应概要设计表 1-11）
CREATE TABLE IF NOT EXISTS `d05_team` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `team_no` VARCHAR(32) NULL COMMENT '队伍编号',
  `team_name` VARCHAR(64) NULL COMMENT '队伍名称',
  `college_id` BIGINT NULL COMMENT '所属学院',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `captain_id` BIGINT NULL COMMENT '队长',
  `coach_id` BIGINT NULL COMMENT '教练',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d05_team_no` (team_no),
  CONSTRAINT `fk_d05_team_college_id` FOREIGN KEY (`college_id`) REFERENCES `d04_college` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d05_team_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d05_team_captain_id` FOREIGN KEY (`captain_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d05_team_coach_id` FOREIGN KEY (`coach_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D5 队伍表';


-- D6 场地表（对应概要设计表 1-12）
CREATE TABLE IF NOT EXISTS `d06_venue` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `venue_no` VARCHAR(32) NULL COMMENT '场地编号',
  `venue_name` VARCHAR(64) NULL COMMENT '场地名称',
  `venue_type` TINYINT NULL COMMENT '场地类型',
  `open_slots` VARCHAR(255) NULL COMMENT '可用时段',
  `status` TINYINT NULL COMMENT '启用状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `slot_minutes` INT NOT NULL DEFAULT 90 COMMENT '【补充】单个时段分钟数，编排约束按此时长计算',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d06_venue_no` (venue_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D6 场地表';


-- D7 裁判表（对应概要设计表 1-13）
CREATE TABLE IF NOT EXISTS `d07_referee` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `referee_no` VARCHAR(32) NULL COMMENT '裁判编号',
  `user_id` BIGINT NULL COMMENT '关联账号',
  `referee_level` VARCHAR(32) NULL COMMENT '裁判等级',
  `cert_no` VARCHAR(64) NULL COMMENT '证书编号',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d07_referee_no` (referee_no),
  UNIQUE KEY `uk_d07_referee_user` (user_id),
  CONSTRAINT `fk_d07_referee_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D7 裁判表';


-- D8 赛季表（对应概要设计表 1-14）
CREATE TABLE IF NOT EXISTS `d08_season` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `season_no` VARCHAR(32) NULL COMMENT '赛季编号',
  `season_name` VARCHAR(64) NULL COMMENT '赛季名称',
  `start_date` DATE NULL COMMENT '开始日期',
  `end_date` DATE NULL COMMENT '结束日期',
  `phase` VARCHAR(32) NULL COMMENT '赛季阶段',
  `status` TINYINT NULL COMMENT '赛季状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d08_season_no` (season_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D8 赛季表';


-- D9 竞赛规程表（对应概要设计表 1-15）
CREATE TABLE IF NOT EXISTS `d09_rule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `rule_no` VARCHAR(32) NULL COMMENT '规程条款号',
  `rule_text` TEXT NULL COMMENT '规程正文',
  `card_limit` TINYINT NOT NULL DEFAULT 2 COMMENT '黄牌累计停赛阈值，默认 2 张（基线v2）',
  `suspend_rounds` TINYINT NOT NULL DEFAULT 1 COMMENT '黄牌累计触发后的停赛场次，默认 1 场（基线v2）',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `red_suspend_rounds` TINYINT NOT NULL DEFAULT 1 COMMENT '【基线v2】红牌停赛场次，默认 1 场',
  `card_carry_scope` VARCHAR(16) NOT NULL DEFAULT 'EVENT' COMMENT '【基线v2】累计维度 EVENT=球员×赛事（不跨赛事，换赛事清零）',
  `roster_min` TINYINT NOT NULL DEFAULT 11 COMMENT '【基线v2】名单人数下限 11 人',
  `roster_max` TINYINT NOT NULL DEFAULT 20 COMMENT '【基线v2】名单人数上限 20 人',
  `appeal_hours` INT NOT NULL DEFAULT 48 COMMENT '【基线v2】申诉时限 48 小时',
  `publicity_hours` INT NOT NULL DEFAULT 48 COMMENT '【基线v2】公示期 48 小时',
  `min_match_interval_hours` INT NOT NULL DEFAULT 48 COMMENT '【基线v2】同队两场比赛最小间隔 48 小时',
  `referee_daily_limit` INT NULL DEFAULT NULL COMMENT '【基线v2】同日执裁场次上限；NULL=已取消上限，仅校验同日不连续执裁',
  `rule_version` VARCHAR(16) NOT NULL DEFAULT 'v2' COMMENT '【基线v2】规则版本号',
  `effective_from` DATETIME NULL COMMENT '【基线v2】规则生效时间；调整不追溯已公示比赛',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d09_rule_no` (season_id, rule_no, rule_version),
  KEY `idx_d09_season` (season_id),
  CONSTRAINT chk_d09_card_limit CHECK (card_limit >= 1),
  CONSTRAINT chk_d09_roster_range CHECK (roster_min = 11 AND roster_max = 20),
  CONSTRAINT chk_d09_carry_scope CHECK (card_carry_scope = 'EVENT'),
  CONSTRAINT chk_d09_referee_no_limit CHECK (referee_daily_limit IS NULL),
  CONSTRAINT chk_d09_hours CHECK (appeal_hours = 48 AND publicity_hours = 48 AND min_match_interval_hours = 48),
  CONSTRAINT `fk_d09_rule_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D9 竞赛规程表';


-- D10 赛事表（对应概要设计表 1-16）
CREATE TABLE IF NOT EXISTS `d10_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `event_no` VARCHAR(32) NULL COMMENT '赛事编号',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `event_name` VARCHAR(64) NULL COMMENT '赛事名称',
  `event_type` TINYINT NULL COMMENT '赛制类型',
  `status` TINYINT NULL COMMENT '赛事状态',
  `publish_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】赛事发布状态：0草稿未发布，1已发布（学院端仅可见已发布赛事）',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `reg_deadline` DATETIME NULL COMMENT '【补充】报名截止时刻（含该时刻）；NULL=不限制，学校端在赛事配置中维护',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d10_event_no` (event_no),
  CONSTRAINT `fk_d10_event_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D10 赛事表';


-- =====================================================================================
-- 三、报名与名单（D11—D13）
-- =====================================================================================


-- D11 资格申请表（对应概要设计表 1-17）
CREATE TABLE IF NOT EXISTS `d11_qualification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `apply_no` VARCHAR(32) NULL COMMENT '资格申请编号',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `team_id` BIGINT NULL COMMENT '【补充】申报队伍，教练端按本队隔离',
  `user_id` BIGINT NULL COMMENT '申请学生',
  `college_id` BIGINT NULL COMMENT '所属学院',
  `physical_ok` TINYINT NULL COMMENT '体检合格标记',
  `insurance_ok` TINYINT NULL COMMENT '保险有效标记',
  `review_status` TINYINT NULL COMMENT '初审状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `school_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学校端复核 0待审 1通过 2退回（两级资格审核）',
  `school_review_by` BIGINT NULL COMMENT '【补充】复核人',
  `school_review_time` DATETIME NULL COMMENT '【补充】复核时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d11_apply_no` (apply_no),
  UNIQUE KEY `uk_d11_season_user` (season_id, user_id),
  CONSTRAINT `fk_d11_qualification_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d11_qualification_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d11_qualification_college_id` FOREIGN KEY (`college_id`) REFERENCES `d04_college` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d11_qualification_school_review_by` FOREIGN KEY (`school_review_by`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D11 资格申请表';


-- D12 报名表（对应概要设计表 1-18）
CREATE TABLE IF NOT EXISTS `d12_registration` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `reg_no` VARCHAR(32) NULL COMMENT '报名编号',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `event_id` BIGINT NULL COMMENT '所属赛事',
  `team_id` BIGINT NULL COMMENT '报名队伍',
  `submit_time` DATETIME NULL COMMENT '报送时间',
  `approve_status` TINYINT NULL COMMENT '审批状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `roster_count` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】名单人数，须落在 11–20 区间',
  `college_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学院初审状态 0待审 1通过 2退回',
  `school_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学校复核状态 0待审 1通过 2退回',
  `locked` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】名单锁定 1锁定（通过后不可改）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d12_reg_no` (reg_no),
  UNIQUE KEY `uk_d12_event_team` (event_id, team_id),
  CONSTRAINT `fk_d12_registration_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d12_registration_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d12_registration_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D12 报名表';


-- D13 参赛名单表（对应概要设计表 1-19）
CREATE TABLE IF NOT EXISTS `d13_roster` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `team_id` BIGINT NULL COMMENT '所属队伍',
  `event_id` BIGINT NULL COMMENT '所属赛事',
  `user_id` BIGINT NULL COMMENT '参赛学生',
  `jersey_no` VARCHAR(16) NULL COMMENT '球衣号码',
  `position` VARCHAR(32) NULL COMMENT '场上位置',
  `list_status` TINYINT NULL COMMENT '名单状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `college_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学院初审状态',
  `school_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学校复核状态',
  `locked` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】名单锁定标记',
  `season_id` BIGINT NULL COMMENT '【补充】所属赛季，用于同一球员同赛季只代表一队校验',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d13_roster_player` (team_id, event_id, user_id),
  UNIQUE KEY `uk_d13_roster_jersey` (team_id, event_id, jersey_no),
  CONSTRAINT `fk_d13_roster_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d13_roster_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d13_roster_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d13_roster_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D13 参赛名单表';


-- =====================================================================================
-- 四、赛程编排与执裁（D14—D18）
-- =====================================================================================


-- D14 分组表（对应概要设计表 1-20）
CREATE TABLE IF NOT EXISTS `d14_group` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `event_id` BIGINT NULL COMMENT '所属赛事',
  `group_no` VARCHAR(16) NULL COMMENT '小组编号',
  `team_id` BIGINT NULL COMMENT '入组队伍',
  `group_points` INT NULL COMMENT '小组积分',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d14_event_team` (event_id, team_id),
  CONSTRAINT `fk_d14_group_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d14_group_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D14 分组表';


-- D15 赛程表（对应概要设计表 1-21）
CREATE TABLE IF NOT EXISTS `d15_schedule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_no` VARCHAR(32) NULL COMMENT '场次编号',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `event_id` BIGINT NULL COMMENT '所属赛事',
  `home_team_id` BIGINT NULL COMMENT '主队',
  `away_team_id` BIGINT NULL COMMENT '客队',
  `venue_id` BIGINT NULL COMMENT '比赛场地',
  `match_time` DATETIME NULL COMMENT '比赛时间',
  `match_status` TINYINT NULL COMMENT '比赛状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `slot_start` DATETIME NULL COMMENT '【基线v2】时段开始，场地冲突唯一键依据',
  `slot_end` DATETIME NULL COMMENT '【基线v2】时段结束，场地区间重叠检查依据',
  `round_no` INT NULL COMMENT '【补充】轮次',
  `publish_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】发布状态 0未发布 1已发布；冲突未清零不允许置 1',
  `change_reason` VARCHAR(255) NULL COMMENT '【基线v2】发布后单场改期原因（留痕）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d15_match_no` (match_no),
  UNIQUE KEY `uk_d15_venue_slot` (venue_id, slot_start),
  KEY `idx_d15_time` (match_time),
  KEY `idx_d15_round` (round_no),
  CONSTRAINT `fk_d15_schedule_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d15_schedule_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d15_schedule_home_team_id` FOREIGN KEY (`home_team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d15_schedule_away_team_id` FOREIGN KEY (`away_team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d15_schedule_venue_id` FOREIGN KEY (`venue_id`) REFERENCES `d06_venue` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D15 赛程表';


-- D16 裁判指派表（对应概要设计表 1-22）
CREATE TABLE IF NOT EXISTS `d16_referee_assign` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `referee_id` BIGINT NULL COMMENT '裁判编号',
  `role_type` TINYINT NULL COMMENT '执裁角色',
  `assign_status` TINYINT NULL COMMENT '指派状态',
  `change_reason` VARCHAR(255) NULL COMMENT '变更原因',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `assign_time` DATETIME NULL COMMENT '【补充】指派时间',
  `confirm_deadline` DATETIME NULL COMMENT '【补充】确认截止（指派后 24 小时）',
  `change_apply_time` DATETIME NULL COMMENT '【补充】改派申请时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d16_assign` (match_id, referee_id, role_type),
  CONSTRAINT `fk_d16_referee_assign_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d16_referee_assign_referee_id` FOREIGN KEY (`referee_id`) REFERENCES `d07_referee` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D16 裁判指派表';


-- D17 比赛记录表（对应概要设计表 1-23）
CREATE TABLE IF NOT EXISTS `d17_match_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `home_score` INT NULL COMMENT '主队比分',
  `away_score` INT NULL COMMENT '客队比分',
  `record_status` TINYINT NULL COMMENT '记录状态',
  `confirm_by` BIGINT NULL COMMENT '确认人',
  `confirm_time` DATETIME NULL COMMENT '确认时间',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `match_end_time` DATETIME NULL COMMENT '【基线v2】比赛结束时刻；申诉 48 小时起算基准之一',
  `referee_sign` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】裁判签字确认',
  `home_captain_sign` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】主队队长签字确认',
  `away_captain_sign` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】客队队长签字确认',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d17_match` (match_id),
  CONSTRAINT `fk_d17_match_record_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d17_match_record_confirm_by` FOREIGN KEY (`confirm_by`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D17 比赛记录表';


-- D18 比赛事件表（对应概要设计表 1-24）
CREATE TABLE IF NOT EXISTS `d18_match_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `event_minute` INT NULL COMMENT '发生分钟',
  `event_type` TINYINT NULL COMMENT '事件类型（进球/换人等）',
  `player_id` BIGINT NULL COMMENT '涉及球员',
  `team_id` BIGINT NULL COMMENT '涉及队伍',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  KEY `idx_d18_match` (match_id),
  CONSTRAINT `fk_d18_match_event_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d18_match_event_player_id` FOREIGN KEY (`player_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d18_match_event_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D18 比赛事件表';


-- =====================================================================================
-- 五、判罚、成绩、公示与申诉（D19—D27）
-- =====================================================================================


-- D19 判罚记录表（对应概要设计表 1-25）
CREATE TABLE IF NOT EXISTS `d19_foul_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `player_id` BIGINT NULL COMMENT '被判罚球员',
  `event_id` BIGINT NULL COMMENT '【基线v2】所属赛事：停赛累计判定的唯一维度（球员 × 赛事）',
  `card_type` TINYINT NULL COMMENT '牌型（黄/红）',
  `foul_desc` VARCHAR(255) NULL COMMENT '判罚说明',
  `referee_id` BIGINT NULL COMMENT '执裁裁判',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `season_id` BIGINT NULL COMMENT '【基线v2】所属赛季；仅用于汇总展示，不参与累计与判定',
  `foul_minute` INT NULL COMMENT '【补充】判罚发生分钟',
  PRIMARY KEY (`id`),
  KEY `idx_d19_cumulate` (player_id, event_id, card_type),
  CONSTRAINT `fk_d19_foul_record_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d19_foul_record_player_id` FOREIGN KEY (`player_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d19_foul_record_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d19_foul_record_referee_id` FOREIGN KEY (`referee_id`) REFERENCES `d07_referee` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d19_foul_record_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D19 判罚记录表';


-- D20 停赛名单表（对应概要设计表 1-26）
CREATE TABLE IF NOT EXISTS `d20_suspension` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `player_id` BIGINT NULL COMMENT '停赛球员',
  `event_id` BIGINT NULL COMMENT '【基线v2】所属赛事：换赛事清零，不跨赛事累计',
  `season_id` BIGINT NULL COMMENT '【基线v2】所属赛季：仅用于汇总展示，不参与累计与判定',
  `match_id` BIGINT NULL COMMENT '触发比赛',
  `suspend_rounds` INT NULL COMMENT '应停赛场次',
  `source_card` VARCHAR(64) NULL COMMENT '触发依据',
  `exec_status` TINYINT NULL COMMENT '执行状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `card_count` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】触发时累计牌数（判罚依据）',
  `source_match_ids` VARCHAR(255) NULL COMMENT '【基线v2】依据场次编号列表',
  `exec_match_id` BIGINT NULL COMMENT '【基线v2】实际执行的停赛场次',
  `waived` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】1=申诉改判后撤销停赛',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d20_suspend` (player_id, event_id, match_id, source_card),
  KEY `idx_d20_season` (season_id, player_id),
  CONSTRAINT `fk_d20_suspension_player_id` FOREIGN KEY (`player_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d20_suspension_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d20_suspension_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d20_suspension_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d20_suspension_exec_match_id` FOREIGN KEY (`exec_match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D20 停赛名单表';


-- D21 成绩表（对应概要设计表 1-27）
CREATE TABLE IF NOT EXISTS `d21_score` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `event_id` BIGINT NULL COMMENT '所属赛事',
  `home_score` INT NULL COMMENT '主队比分',
  `away_score` INT NULL COMMENT '客队比分',
  `score_status` VARCHAR(32) NOT NULL DEFAULT '待开赛' COMMENT '【基线v2】成绩状态机：待开赛→进行中→待确认→已确认→已公示→已归档；逐级流转，更新须带 status 条件做乐观锁',
  `publish_time` DATETIME NULL COMMENT '公示时间',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `status_version` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】乐观锁版本号；更新须带 status 与 version 条件',
  `confirm_time` DATETIME NULL COMMENT '【补充】成绩确认时间（双方学院均确认时写入）',
  `home_confirm_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】主队所属学院确认 0未确认 1已确认',
  `home_confirm_time` DATETIME NULL COMMENT '【补充】主队学院确认时间',
  `home_confirm_by` BIGINT NULL COMMENT '【补充】主队学院确认人账号id',
  `away_confirm_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】客队所属学院确认 0未确认 1已确认',
  `away_confirm_time` DATETIME NULL COMMENT '【补充】客队学院确认时间',
  `away_confirm_by` BIGINT NULL COMMENT '【补充】客队学院确认人账号id',
  `archive_time` DATETIME NULL COMMENT '【基线v2】归档冻结时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d21_match` (match_id),
  KEY `idx_d21_status` (score_status),
  CONSTRAINT chk_d21_score_status CHECK (score_status IN ('待开赛','进行中','待确认','已确认','已公示','已归档')),
  CONSTRAINT `fk_d21_score_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d21_score_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d21_score_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D21 成绩表';


-- D22 公示记录表（对应概要设计表 1-28）
CREATE TABLE IF NOT EXISTS `d22_publicity` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `publish_no` VARCHAR(32) NULL COMMENT '公示批次',
  `season_id` BIGINT NULL COMMENT '所属赛季',
  `publish_scope` VARCHAR(128) NULL COMMENT '公示范围',
  `publish_time` DATETIME NULL COMMENT '公示时间',
  `operator_id` BIGINT NULL COMMENT '发布人',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `publicity_start_time` DATETIME NULL COMMENT '【基线v2】公示开始时间',
  `publicity_end_time` DATETIME NULL COMMENT '【基线v2】公示结束时间（开始 +48 小时；裁定后重新计算）',
  `appeal_deadline_time` DATETIME NULL COMMENT '【基线v2】申诉截止：比赛结束或公示结束后 +48 小时',
  `pause_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】1=公示期内收到申诉，暂停公示',
  `appeal_count` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】本批次申诉件数',
  `archive_time` DATETIME NULL COMMENT '【基线v2】期满无申诉自动归档时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d22_publish_no` (publish_no),
  KEY `idx_d22_time` (publicity_start_time),
  CONSTRAINT `fk_d22_publicity_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d22_publicity_operator_id` FOREIGN KEY (`operator_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D22 公示记录表';


-- D23 记录单表（对应概要设计表 1-29）
CREATE TABLE IF NOT EXISTS `d23_record_sheet` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `file_id` BIGINT NULL COMMENT '记录单附件',
  `recorder_id` BIGINT NULL COMMENT '记录人',
  `submit_time` DATETIME NULL COMMENT '提交时间',
  `check_status` TINYINT NULL COMMENT '核对状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `home_captain_id` BIGINT NULL COMMENT '【补充】主队队长',
  `away_captain_id` BIGINT NULL COMMENT '【补充】客队队长',
  `referee_sign_time` DATETIME NULL COMMENT '【补充】裁判签认时间',
  `home_sign_time` DATETIME NULL COMMENT '【补充】主队签认时间',
  `away_sign_time` DATETIME NULL COMMENT '【补充】客队签认时间',
  `locked` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】报送后锁定，不可再修改',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d23_match` (match_id),
  CONSTRAINT `fk_d23_record_sheet_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d23_record_sheet_file_id` FOREIGN KEY (`file_id`) REFERENCES `d27_attachment` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d23_record_sheet_recorder_id` FOREIGN KEY (`recorder_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d23_record_sheet_home_captain_id` FOREIGN KEY (`home_captain_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d23_record_sheet_away_captain_id` FOREIGN KEY (`away_captain_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D23 记录单表';


-- D24 申诉单表（对应概要设计表 1-30）
CREATE TABLE IF NOT EXISTS `d24_appeal` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `appeal_no` VARCHAR(32) NULL COMMENT '申诉编号',
  `match_id` BIGINT NULL COMMENT '涉及比赛',
  `applicant_id` BIGINT NULL COMMENT '申请人',
  `appeal_type` TINYINT NULL COMMENT '申诉类型',
  `reason` TEXT NULL COMMENT '申诉理由',
  `appeal_status` TINYINT NULL COMMENT '受理状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `submit_time` DATETIME NULL COMMENT '【基线v2】申诉提交时间',
  `base_type` VARCHAR(24) NULL COMMENT '【基线v2】起算基准 MATCH_END=比赛结束 / PUBLICITY_END=公示结束',
  `base_time` DATETIME NULL COMMENT '【基线v2】基准时刻；申诉须在基准时刻后 48 小时内提交',
  `deadline_time` DATETIME NULL COMMENT '【基线v2】申诉截止时刻 = base_time + 48 小时（应用层写入）',
  `evidence_file_id` BIGINT NULL COMMENT '【补充】证据附件',
  `accept_time` DATETIME NULL COMMENT '【补充】受理时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d24_appeal_no` (appeal_no),
  UNIQUE KEY `uk_d24_once` (match_id, applicant_id, appeal_type),
  KEY `idx_d24_deadline` (deadline_time),
  CONSTRAINT chk_d24_deadline CHECK (deadline_time IS NULL OR base_time IS NULL OR deadline_time > base_time),
  CONSTRAINT `fk_d24_appeal_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d24_appeal_applicant_id` FOREIGN KEY (`applicant_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d24_appeal_evidence_file_id` FOREIGN KEY (`evidence_file_id`) REFERENCES `d27_attachment` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D24 申诉单表';


-- D25 裁定记录表（对应概要设计表 1-31）
CREATE TABLE IF NOT EXISTS `d25_verdict` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `appeal_id` BIGINT NULL COMMENT '申诉编号',
  `reviewer_id` BIGINT NULL COMMENT '裁定人',
  `verdict` TEXT NULL COMMENT '裁定结论',
  `verdict_time` DATETIME NULL COMMENT '裁定时间',
  `changed` TINYINT NULL COMMENT '是否改判',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `verdict_type` VARCHAR(16) NULL COMMENT '【基线v2】裁定类型 维持 / 改判 / 撤销',
  `score_rollback_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】是否回写成绩',
  `suspension_waived_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】改判后是否撤销停赛场次',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d25_appeal` (appeal_id),
  CONSTRAINT `fk_d25_verdict_appeal_id` FOREIGN KEY (`appeal_id`) REFERENCES `d24_appeal` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d25_verdict_reviewer_id` FOREIGN KEY (`reviewer_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D25 裁定记录表';


-- D26 违纪上报表（对应概要设计表 1-32）
CREATE TABLE IF NOT EXISTS `d26_discipline_report` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `report_no` VARCHAR(32) NULL COMMENT '违纪上报编号',
  `reporter_id` BIGINT NULL COMMENT '上报人',
  `team_id` BIGINT NULL COMMENT '涉及队伍',
  `incident_desc` TEXT NULL COMMENT '违纪事实',
  `handle_status` TINYINT NULL COMMENT '处理状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `transfer_from_org` BIGINT NULL COMMENT '【补充】转出学院（跨院核查）',
  `transfer_to_org` BIGINT NULL COMMENT '【补充】接收学院（跨院核查）',
  `transfer_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】转交状态 0未转交 1待核查 2已核查',
  `transfer_time` DATETIME NULL COMMENT '【补充】转交时间',
  `transfer_reason` VARCHAR(255) NULL COMMENT '【补充】转交原因',
  `check_opinion` TEXT NULL COMMENT '【补充】接收学院核查意见',
  `check_time` DATETIME NULL COMMENT '【补充】核查完成时间',
  `handle_result` VARCHAR(255) NULL COMMENT '【补充】学校结案处理决定（警告/停赛/扣分/取消资格等）',
  `close_time` DATETIME NULL COMMENT '【补充】结案时间（handle_status=5）',
  `close_by` BIGINT NULL COMMENT '【补充】结案经办人账号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d26_report_no` (report_no),
  CONSTRAINT `fk_d26_discipline_report_reporter_id` FOREIGN KEY (`reporter_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d26_discipline_report_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D26 违纪上报表';


-- D27 附件表（对应概要设计表 1-33）
CREATE TABLE IF NOT EXISTS `d27_attachment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `file_no` VARCHAR(64) NULL COMMENT '附件编号',
  `biz_type` TINYINT NULL COMMENT '业务类型',
  `biz_id` BIGINT NULL COMMENT '业务对象编号',
  `file_name` VARCHAR(255) NULL COMMENT '原始文件名',
  `file_url` VARCHAR(255) NULL COMMENT '存储路径',
  `upload_by` BIGINT NULL COMMENT '上传人',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `file_size` BIGINT NULL COMMENT '【补充】文件字节数',
  `mime_type` VARCHAR(64) NULL COMMENT '【补充】文件类型',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d27_file_no` (file_no),
  KEY `idx_d27_biz` (biz_type, biz_id),
  CONSTRAINT `fk_d27_attachment_upload_by` FOREIGN KEY (`upload_by`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D27 附件表';


-- =====================================================================================
-- 六、训练、阵容与评价（D28—D36）
-- =====================================================================================


-- D28 训练计划表（对应概要设计表 1-34）
CREATE TABLE IF NOT EXISTS `d28_training_plan` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `team_id` BIGINT NULL COMMENT '所属队伍',
  `coach_id` BIGINT NULL COMMENT '制定教练',
  `plan_week` VARCHAR(32) NULL COMMENT '训练周次',
  `plan_date` DATE NULL COMMENT '训练日期',
  `plan_content` TEXT NULL COMMENT '训练内容',
  `publish_status` TINYINT NULL COMMENT '下发状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_d28_training_plan_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d28_training_plan_coach_id` FOREIGN KEY (`coach_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D28 训练计划表';


-- D29 打卡记录表（对应概要设计表 1-35）
CREATE TABLE IF NOT EXISTS `d29_checkin` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `plan_id` BIGINT NULL COMMENT '训练计划编号',
  `user_id` BIGINT NULL COMMENT '打卡学生',
  `checkin_time` DATETIME NULL COMMENT '打卡时间',
  `location` VARCHAR(128) NULL COMMENT '打卡位置',
  `checkin_status` TINYINT NULL COMMENT '打卡状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d29_checkin_once` (plan_id, user_id),
  KEY `idx_d29_time` (checkin_time),
  CONSTRAINT `fk_d29_checkin_plan_id` FOREIGN KEY (`plan_id`) REFERENCES `d28_training_plan` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d29_checkin_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D29 打卡记录表';


-- D30 请假单表（对应概要设计表 1-36）
CREATE TABLE IF NOT EXISTS `d30_leave` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `plan_id` BIGINT NULL COMMENT '训练计划编号',
  `user_id` BIGINT NULL COMMENT '请假学生',
  `leave_type` TINYINT NULL COMMENT '请假类型',
  `reason` VARCHAR(255) NULL COMMENT '请假事由',
  `approve_status` TINYINT NULL COMMENT '审批状态',
  `approver_id` BIGINT NULL COMMENT '审批人',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d30_leave_once` (plan_id, user_id, leave_type),
  CONSTRAINT `fk_d30_leave_plan_id` FOREIGN KEY (`plan_id`) REFERENCES `d28_training_plan` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d30_leave_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d30_leave_approver_id` FOREIGN KEY (`approver_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D30 请假单表';


-- D31 出勤统计表（对应概要设计表 1-37）
CREATE TABLE IF NOT EXISTS `d31_attendance` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `team_id` BIGINT NULL COMMENT '所属队伍',
  `user_id` BIGINT NULL COMMENT '学生',
  `month_no` VARCHAR(16) NULL COMMENT '统计月份',
  `attend_count` INT NULL COMMENT '出勤次数',
  `leave_count` INT NULL COMMENT '请假次数',
  `attendance_rate` DECIMAL(5,2) NULL COMMENT '出勤率',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d31_attendance` (team_id, user_id, month_no),
  CONSTRAINT `fk_d31_attendance_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d31_attendance_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D31 出勤统计表';


-- D32 阵容表（对应概要设计表 1-38）
CREATE TABLE IF NOT EXISTS `d32_lineup` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `team_id` BIGINT NULL COMMENT '所属队伍',
  `user_id` BIGINT NULL COMMENT '球员',
  `start_flag` TINYINT NULL COMMENT '是否首发',
  `position` VARCHAR(32) NULL COMMENT '场上位置',
  `lineup_status` TINYINT NULL COMMENT '提交状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d32_lineup` (match_id, team_id, user_id),
  CONSTRAINT `fk_d32_lineup_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d32_lineup_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d32_lineup_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D32 阵容表';


-- D33 伤病记录表（对应概要设计表 1-39）
CREATE TABLE IF NOT EXISTS `d33_injury` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT NULL COMMENT '球员',
  `team_id` BIGINT NULL COMMENT '所属队伍',
  `injury_desc` VARCHAR(255) NULL COMMENT '伤病情况',
  `occur_date` DATE NULL COMMENT '发生日期',
  `recover_status` TINYINT NULL COMMENT '恢复状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_d33_injury_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d33_injury_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D33 伤病记录表';


-- D34 训练评价表（对应概要设计表 1-40）
CREATE TABLE IF NOT EXISTS `d34_training_eval` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT NULL COMMENT '被评价学生',
  `coach_id` BIGINT NULL COMMENT '评价教练',
  `eval_period` VARCHAR(32) NULL COMMENT '评价周期',
  `tech_score` INT NULL COMMENT '技术评分',
  `attitude_score` INT NULL COMMENT '态度评分',
  `comment` VARCHAR(255) NULL COMMENT '评语',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d34_eval` (user_id, coach_id, eval_period),
  CONSTRAINT `fk_d34_training_eval_user_id` FOREIGN KEY (`user_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d34_training_eval_coach_id` FOREIGN KEY (`coach_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D34 训练评价表';


-- D35 复盘记录表（对应概要设计表 1-41）
CREATE TABLE IF NOT EXISTS `d35_review` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `match_id` BIGINT NULL COMMENT '比赛编号',
  `team_id` BIGINT NULL COMMENT '复盘队伍',
  `coach_id` BIGINT NULL COMMENT '复盘教练',
  `stat_data` TEXT NULL COMMENT '技术统计快照',
  `review_text` TEXT NULL COMMENT '复盘结论',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d35_review` (match_id, team_id, coach_id),
  CONSTRAINT `fk_d35_review_match_id` FOREIGN KEY (`match_id`) REFERENCES `d15_schedule` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d35_review_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d35_review_coach_id` FOREIGN KEY (`coach_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D35 复盘记录表';


-- D36 场地申请表（对应概要设计表 1-42）
CREATE TABLE IF NOT EXISTS `d36_venue_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `venue_id` BIGINT NULL COMMENT '申请场地',
  `team_id` BIGINT NULL COMMENT '申请队伍',
  `applicant_id` BIGINT NULL COMMENT '申请人',
  `apply_date` DATE NULL COMMENT '申请日期',
  `time_slot` VARCHAR(64) NULL COMMENT '申请时段',
  `approve_status` TINYINT NULL COMMENT '审批状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d36_apply` (venue_id, apply_date, time_slot, team_id),
  CONSTRAINT `fk_d36_venue_apply_venue_id` FOREIGN KEY (`venue_id`) REFERENCES `d06_venue` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d36_venue_apply_team_id` FOREIGN KEY (`team_id`) REFERENCES `d05_team` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d36_venue_apply_applicant_id` FOREIGN KEY (`applicant_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D36 场地申请表';


-- =====================================================================================
-- 七、消息、待办、公告与统计（D37—D40）
-- =====================================================================================


-- D37 消息表（对应概要设计表 1-43）
CREATE TABLE IF NOT EXISTS `d37_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `msg_no` VARCHAR(32) NULL COMMENT '消息编号',
  `sender_id` BIGINT NULL COMMENT '发送人',
  `receiver_id` BIGINT NULL COMMENT '接收人',
  `msg_type` TINYINT NULL COMMENT '消息类型',
  `biz_type` TINYINT NULL COMMENT '【补充】业务类型：7待学院转发 8待教练报名',
  `biz_id` BIGINT NULL COMMENT '【补充】业务对象编号，赛事发布时为 event_id',
  `title` VARCHAR(128) NULL COMMENT '消息标题',
  `content` TEXT NULL COMMENT '消息正文',
  `read_status` TINYINT NULL COMMENT '阅读状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `send_time` DATETIME NULL COMMENT '【补充】发送时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d37_msg_no` (msg_no),
  KEY `idx_d37_receiver` (receiver_id, read_status),
  CONSTRAINT `fk_d37_message_sender_id` FOREIGN KEY (`sender_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d37_message_receiver_id` FOREIGN KEY (`receiver_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D37 消息表';


-- D38 待办表（对应概要设计表 1-44）
CREATE TABLE IF NOT EXISTS `d38_todo` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `todo_no` VARCHAR(32) NULL COMMENT '待办编号',
  `receiver_id` BIGINT NULL COMMENT '接收人',
  `biz_type` TINYINT NULL COMMENT '业务类型',
  `biz_id` BIGINT NULL COMMENT '业务对象编号',
  `todo_status` TINYINT NULL COMMENT '办结状态',
  `due_time` DATETIME NULL COMMENT '截止时间',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `finish_time` DATETIME NULL COMMENT '【补充】办结时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d38_todo_no` (todo_no),
  KEY `idx_d38_biz` (biz_type, biz_id),
  KEY `idx_d38_due` (due_time),
  CONSTRAINT `fk_d38_todo_receiver_id` FOREIGN KEY (`receiver_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D38 待办表';


-- D39 公告表（对应概要设计表 1-45）
CREATE TABLE IF NOT EXISTS `d39_notice` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `notice_no` VARCHAR(32) NULL COMMENT '公告编号',
  `publisher_id` BIGINT NULL COMMENT '发布人',
  `title` VARCHAR(128) NULL COMMENT '公告标题',
  `content` TEXT NULL COMMENT '公告正文',
  `scope_type` TINYINT NULL COMMENT '接收范围类型',
  `publish_time` DATETIME NULL COMMENT '发布时间',
  `recall_reason` VARCHAR(255) NULL COMMENT '撤回原因',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  `recall_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】撤回标记',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d39_notice_no` (notice_no),
  KEY `idx_d39_time` (publish_time),
  CONSTRAINT `fk_d39_notice_publisher_id` FOREIGN KEY (`publisher_id`) REFERENCES `d01_account` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D39 公告表';


-- D40 数据统计表（对应概要设计表 1-46）
CREATE TABLE IF NOT EXISTS `d40_statistics` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `stat_no` VARCHAR(32) NULL COMMENT '统计编号',
  `season_id` BIGINT NULL COMMENT '统计赛季',
  `event_id` BIGINT NULL COMMENT '统计赛事',
  `college_id` BIGINT NULL COMMENT '统计学院',
  `stat_dim` TINYINT NULL COMMENT '统计维度',
  `stat_value` DECIMAL(12,2) NULL COMMENT '统计值',
  `stat_time` DATETIME NULL COMMENT '统计时间',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_d40_stat_no` (stat_no),
  KEY `idx_d40_dim` (season_id, event_id, stat_dim),
  CONSTRAINT `fk_d40_statistics_season_id` FOREIGN KEY (`season_id`) REFERENCES `d08_season` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d40_statistics_event_id` FOREIGN KEY (`event_id`) REFERENCES `d10_event` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_d40_statistics_college_id` FOREIGN KEY (`college_id`) REFERENCES `d04_college` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D40 数据统计表';


-- =====================================================================================
-- 业务规则只读视图：把基线 v2 的五条规则变成可直接查询的数据库对象
-- =====================================================================================

-- 规则 1：按「球员 × 赛事」累计牌数（判定唯一维度，换赛事清零）
CREATE OR REPLACE VIEW `v_card_accumulation` AS
SELECT f.player_id,
       f.event_id,
       SUM(CASE WHEN f.card_type = 1 THEN 1 ELSE 0 END) AS yellow_cards,
       SUM(CASE WHEN f.card_type = 2 THEN 1 ELSE 0 END) AS red_cards
FROM `d19_foul_record` f
GROUP BY f.player_id, f.event_id;

-- 规则 1-边界：按赛季汇总停赛记录（只读展示，不参与累计与判定）
CREATE OR REPLACE VIEW `v_suspension_season_summary` AS
SELECT s.season_id,
       s.player_id,
       COUNT(*)                                              AS suspend_records,
       SUM(s.suspend_rounds)                                 AS total_rounds,
       SUM(CASE WHEN s.exec_status = 2 THEN 1 ELSE 0 END)    AS served_rounds,
       SUM(CASE WHEN s.waived = 1 THEN 1 ELSE 0 END)         AS waived_rounds
FROM `d20_suspension` s
GROUP BY s.season_id, s.player_id;

-- 规则 4：名单人数违规清单（11–20 人）；返回 0 行才允许提交名单
CREATE OR REPLACE VIEW `v_roster_count_violation` AS
SELECT r.event_id, r.team_id, COUNT(*) AS roster_size
FROM `d13_roster` r
GROUP BY r.event_id, r.team_id
HAVING COUNT(*) < 11 OR COUNT(*) > 20;

-- 规则 5-①：同一场地同一时段区间重叠检查；返回 0 行才允许发布赛程
CREATE OR REPLACE VIEW `v_schedule_venue_overlap` AS
SELECT a.id        AS match_a,
       b.id        AS match_b,
       a.venue_id,
       a.slot_start AS a_start,
       a.slot_end   AS a_end,
       b.slot_start AS b_start,
       b.slot_end   AS b_end
FROM `d15_schedule` a
JOIN `d15_schedule` b
  ON a.venue_id = b.venue_id
 AND a.id < b.id
 AND a.slot_start IS NOT NULL
 AND b.slot_start IS NOT NULL
WHERE a.slot_start < b.slot_end
  AND b.slot_start < a.slot_end;

-- 主客队不得相同（该列带外键，MySQL 不允许对其建 CHECK，故用视图校验）
CREATE OR REPLACE VIEW `v_schedule_same_team` AS
SELECT id, match_no, home_team_id, away_team_id
FROM `d15_schedule`
WHERE home_team_id = away_team_id;

-- 成绩状态分布看板（6 态，供 M10 数据看板直接取数）
CREATE OR REPLACE VIEW `v_score_status_summary` AS
SELECT s.event_id, s.score_status, COUNT(*) AS match_count
FROM `d21_score` s
GROUP BY s.event_id, s.score_status;

-- =====================================================================================
-- 发布/受理前的四条校验 SQL（返回 0 行才可通过；建议在 Service 层以同逻辑实现）
-- -------------------------------------------------------------------------------------
-- 规则 5-② 同一裁判同日连续执裁（按 90 分钟场次时长判断相邻场次；不限制同日总场次）
--   SELECT ra.referee_id, s.id, s.match_time,
--          LAG(s.match_time) OVER (PARTITION BY ra.referee_id, DATE(s.match_time)
--                                  ORDER BY s.match_time) AS prev_time
--   FROM d16_referee_assign ra JOIN d15_schedule s ON s.id = ra.match_id
--   WHERE ra.assign_status = 1;
--   再用 TIMESTAMPDIFF(MINUTE, prev_time, match_time) < 90 过滤出连续执裁的场次。
--
-- 规则 5-③ 同队两场间隔 < 48 小时
--   SELECT t.team_id, a.id, b.id, a.match_time, b.match_time,
--          TIMESTAMPDIFF(HOUR, a.match_time, b.match_time) AS gap_hours
--   FROM (SELECT id, home_team_id AS team_id, match_time FROM d15_schedule
--         UNION ALL SELECT id, away_team_id, match_time FROM d15_schedule) t
--   JOIN d15_schedule a ON a.id = t.id JOIN d15_schedule b ON b.id = t.id
--   WHERE ... ;（实现时按球队分组后用 LEAD(match_time) 求相邻场次差值，>=48 才通过）
--
-- 规则 3 申诉时限：提交时校验 NOW() <= DATE_ADD(base_time, INTERVAL 48 HOUR)；
--   base_type = MATCH_END 时 base_time=d17_match_record.match_end_time，
--   base_type = PUBLICITY_END 时 base_time=d22_publicity.publicity_end_time。
--   同一事项唯一性由 uk_d24_once(match_id, applicant_id, appeal_type) 保证。
--
-- 规则 2 成绩状态机：UPDATE d21_score SET score_status=?, status_version=status_version+1
--   WHERE id=? AND score_status=? AND status_version=?; 受影响行数为 0 时提示刷新重试。
-- =====================================================================================


-- =====================================================================================
-- 种子数据（INSERT IGNORE，可重复执行）
-- 5 个测试账号密码统一：Football@2026，哈希为 BCrypt($2a$10$)，
-- 与 Spring Security 6.x 的 BCryptPasswordEncoder 直接兼容。
-- =====================================================================================

-- 五端角色菜单与接口权限（D3）
INSERT IGNORE INTO `d03_permission`
  (`id`, `role_id`, `role_code`, `menu_code`, `api_path`, `perm_type`) VALUES
 (1, 1, 'SCHOOL',   'M01_AUTH',     '/api/m01/**', 1),
 (2, 1, 'SCHOOL',   'M02_BASE',     '/api/m02/**', 1),
 (3, 1, 'SCHOOL',   'M04_SCHEDULE', '/api/m04/**', 1),
 (4, 1, 'SCHOOL',   'M06_SCORE',    '/api/m06/**', 1),
 (5, 1, 'SCHOOL',   'M07_DISCIPLINE','/api/m07/**', 1),
 (6, 2, 'COLLEGE',  'M03_REGISTER', '/api/m03/**', 1),
 (7, 2, 'COLLEGE',  'M08_TRAINING', '/api/m08/**', 1),
 (8, 3, 'REFEREE',  'M05_REFEREE',  '/api/m05/**', 1),
 (9, 4, 'COACH',    'M08_TEAM',     '/api/m08/**', 1),
 (10, 5, 'STUDENT', 'M09_MY',       '/api/m09/**', 1);

-- 学院（D4）
INSERT IGNORE INTO `d04_college` (`id`, `college_no`, `college_name`, `contact_name`, `contact_phone`) VALUES
 (1, 'COL001', '信息学院', '王老师', '13800000101'),
 (2, 'COL002', '经济管理学院', '李老师', '13800000102'),
 (3, 'COL003', '人文与艺术学院', '张老师', '13800000103');

-- 场地（D6）
INSERT IGNORE INTO `d06_venue` (`id`, `venue_no`, `venue_name`, `venue_type`, `open_slots`, `status`, `slot_minutes`) VALUES
 (1, 'VEN001', '东区足球场', 1, '08:00-12:00,14:00-18:00', 1, 90),
 (2, 'VEN002', '西区五人制球场', 2, '08:00-12:00,14:00-18:00', 1, 60);

-- 赛季（D8）
INSERT IGNORE INTO `d08_season` (`id`, `season_no`, `season_name`, `start_date`, `end_date`, `phase`, `status`) VALUES
 (1, 'SEA2026', '2026 赛季', '2026-03-01', '2026-06-30', '筹备', 1);

-- 竞赛规程（D9）—— 基线 v2 五条规则全部落为可配置参数
INSERT IGNORE INTO `d09_rule`
 (`id`, `season_id`, `rule_no`, `rule_text`, `card_limit`, `suspend_rounds`,
  `red_suspend_rounds`, `card_carry_scope`, `roster_min`, `roster_max`,
  `appeal_hours`, `publicity_hours`, `min_match_interval_hours`,
  `referee_daily_limit`, `rule_version`, `effective_from`) VALUES
 (1, 1, 'RULE-2026-01',
  '黄牌累计2张停1场、红牌停1场，按球员×赛事累计且不跨赛事；成绩六态逐级流转；申诉与公示期均48小时；名单11-20人；编排三约束；裁判同日不连续执裁且不设场次上限。',
  2, 1, 1, 'EVENT', 11, 20, 48, 48, 48, NULL, 'v2', '2026-11-14 00:00:00');

-- 赛事（D10）
INSERT IGNORE INTO `d10_event` (`id`, `event_no`, `season_id`, `event_name`, `event_type`, `status`, `publish_status`, `reg_deadline`) VALUES
 (1, 'EVT2026A', 1, '2026 春季十一人制联赛', 1, 1, 1, DATE_ADD(NOW(), INTERVAL 30 DAY)),
 (2, 'EVT2026B', 1, '2026 春季五人制杯赛', 2, 1, 1, DATE_ADD(NOW(), INTERVAL 30 DAY));

-- 五端测试账号（D1）
INSERT IGNORE INTO `d01_account`
 (`id`, `account_no`, `user_name`, `phone`, `password_hash`, `default_role`, `org_id`, `account_status`) VALUES
 (1, 'SCH001', '学校管理员', '13800000001', '$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC', 1, NULL, 1),
 (2, 'COL000', '学院负责人', '13800000002', '$2a$10$o597qwdX5WAJIG0y.FQvg.glXwaroGQ68UnVuSkRB05tHLP8tWB6G', 2, 1, 1),
 (3, 'REF001', '裁判员',     '13800000003', '$2a$10$V7buY95L.FYndtCS3wBFz.Op/k/wBgKZOn9KYkD41.AtE6FKV58YK', 3, NULL, 1),
 (4, 'COA001', '教练员',     '13800000004', '$2a$10$jDrDjM02fqCHGB/wg4rSseGFMHXyXhnarFX/2PfTtLVU724dO/Sp6', 4, 1, 1),
 (5, 'STU001', '学生球员',   '13800000005', '$2a$10$1g1AGGznODlRDzYRu/LH2eIk9KdN7/Et9uSHT5XL21W2RHF.MN1PG', 5, 1, 1);

-- 账号—角色—数据范围（D2）
INSERT IGNORE INTO `d02_user_role`
 (`id`, `user_id`, `role_id`, `role_code`, `scope_type`, `scope_id`) VALUES
 (1, 1, 1, 'SCHOOL',   1, 0),
 (2, 2, 2, 'COLLEGE',  2, 1),
 (3, 3, 3, 'REFEREE',  4, 3),
 (4, 4, 4, 'COACH',    3, 1),
 (5, 5, 5, 'STUDENT',  4, 5);

-- 裁判档案（D7）
INSERT IGNORE INTO `d07_referee` (`id`, `referee_no`, `user_id`, `referee_level`, `cert_no`) VALUES
 (1, 'REF001', 3, '国家二级', 'CERT-2026-001');

-- 示例队伍（D5）
INSERT IGNORE INTO `d05_team`
 (`id`, `team_no`, `team_name`, `college_id`, `season_id`, `captain_id`, `coach_id`) VALUES
 (1, 'TEAM001', '信息学院足球俱乐部', 1, 1, NULL, 4),
 (2, 'TEAM002', '经管学院足球俱乐部', 2, 1, NULL, NULL);

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================================
-- 附：重置脚本（仅在需要清空重建时手工放开，切勿在生产执行）
--   DROP DATABASE IF EXISTS `campus_football`;
-- 后续结构变更示例（A+C 中的 C）：
--   migrations/V2__add_xxx_column.sql —— 只写 ALTER，不重建表、不丢数据。
-- =====================================================================================

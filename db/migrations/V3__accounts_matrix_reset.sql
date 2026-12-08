-- ====================================================================================
-- V3 账号与权限矩阵重置（幂等，可重复执行）
-- 学校管理员 1 / 学院管理员 11（1 总管 + 10 本院）/ 裁判 15 / 教练 20（每院 2）/ 学生 200（每院 20）
-- 合计 247 个账号，统一密码 Football@2026
-- 生成脚本：db/_src/gen_accounts_matrix.py —— 改矩阵请改脚本后重跑，别手改本 SQL
-- ====================================================================================
SET NAMES utf8mb4;
SET @PWD = '$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC';

-- 0) 确保 10 个学院存在（学院名可按实际修改）
INSERT IGNORE INTO `d04_college` (`id`,`college_no`,`college_name`,`contact_name`,`contact_phone`) VALUES
(1,'COL001','信息学院','王老师','13800000101'),
(2,'COL002','经济管理学院','李老师','13800000102'),
(3,'COL003','人文与艺术学院','张老师','13800000103'),
(4,'COL004','机电工程学院','陈老师','13800000104'),
(5,'COL005','土木建筑工程学院','刘老师','13800000105'),
(6,'COL006','外国语学院','赵老师','13800000106'),
(7,'COL007','理学院','周老师','13800000107'),
(8,'COL008','法学院','吴老师','13800000108'),
(9,'COL009','医学院','郑老师','13800000109'),
(10,'COL010','工商管理学院','孙老师','13800000110');

-- 1) 学校管理员：保留 20260001
UPDATE `d01_account` SET `user_name`='学校管理员', `org_id`=NULL, `account_status`=1 WHERE `account_no`='20260001';

-- 2) 总学院管理员：20260002 的 org_id=0，前端不过滤学院，可查看全部 10 个学院
UPDATE `d01_account` SET `user_name`='总学院管理员', `org_id`=0, `account_status`=1 WHERE `account_no`='20260002';
UPDATE `d02_user_role` SET `scope_id`=0
 WHERE `role_code`='COLLEGE' AND `user_id`=(SELECT id FROM (SELECT id FROM `d01_account` WHERE `account_no`='20260002') t);

-- 3) 10 名本院管理员：20260011..20260019 已覆盖学院 2..10，补 20260020 覆盖学院 1
INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES
(9200,'20260020','信息学院负责人','13800000020',@PWD,2,1,1);
INSERT IGNORE INTO `d02_user_role` (`id`,`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`) VALUES
(9801,9200,2,'COLLEGE',2,1);
-- 把本院管理员的数据范围强制对齐账号归属学院，避免串院
UPDATE `d01_account` a JOIN `d02_user_role` r ON r.`user_id`=a.`id` AND r.`role_code`='COLLEGE'
SET r.`scope_id`=a.`org_id`, r.`scope_type`=2
WHERE a.`default_role`=2 AND a.`account_no`<>'20260002' AND a.`org_id` BETWEEN 1 AND 10;

-- 4) 裁判 15 名：保留 20260003 + REF20260001..03，补 11 名
INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES
(9301,'REF20260004','裁判员4','13700000004',@PWD,3,NULL,1),
(9302,'REF20260005','裁判员5','13700000005',@PWD,3,NULL,1),
(9303,'REF20260006','裁判员6','13700000006',@PWD,3,NULL,1),
(9304,'REF20260007','裁判员7','13700000007',@PWD,3,NULL,1),
(9305,'REF20260008','裁判员8','13700000008',@PWD,3,NULL,1),
(9306,'REF20260009','裁判员9','13700000009',@PWD,3,NULL,1),
(9307,'REF20260010','裁判员10','13700000010',@PWD,3,NULL,1),
(9308,'REF20260011','裁判员11','13700000011',@PWD,3,NULL,1),
(9309,'REF20260012','裁判员12','13700000012',@PWD,3,NULL,1),
(9310,'REF20260013','裁判员13','13700000013',@PWD,3,NULL,1),
(9311,'REF20260014','裁判员14','13700000014',@PWD,3,NULL,1);
INSERT IGNORE INTO `d07_referee` (`id`,`referee_no`,`user_id`,`referee_level`,`cert_no`) VALUES
(5,'REF005',9301,'国家二级','CERT-2026-005'),
(6,'REF006',9302,'国家二级','CERT-2026-006'),
(7,'REF007',9303,'国家二级','CERT-2026-007'),
(8,'REF008',9304,'国家二级','CERT-2026-008'),
(9,'REF009',9305,'国家二级','CERT-2026-009'),
(10,'REF010',9306,'国家二级','CERT-2026-010'),
(11,'REF011',9307,'国家二级','CERT-2026-011'),
(12,'REF012',9308,'国家二级','CERT-2026-012'),
(13,'REF013',9309,'国家二级','CERT-2026-013'),
(14,'REF014',9310,'国家二级','CERT-2026-014'),
(15,'REF015',9311,'国家二级','CERT-2026-015');
-- 关键：所有裁判账号都补 d02_user_role，否则登录后 role_code 为空，执裁任务页不可用
INSERT IGNORE INTO `d02_user_role` (`id`,`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`)
SELECT 9810 + `id`, `id`, 3, 'REFEREE', 4, `id` FROM `d01_account` WHERE `default_role`=3;

-- 5) 教练 20 名：每院主教练 + 副教练；学院1 主教练沿用 20260004
INSERT IGNORE INTO `d05_team` (`id`,`team_no`,`team_name`,`college_id`,`season_id`,`captain_id`,`coach_id`) VALUES
(33,'TEAM011','工商学院足球队',10,1,NULL,NULL);

INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES
(9401,'COA01B','信息学院副教练','136000001B',@PWD,4,1,1),
(9402,'COA02A','经管学院主教练','136000002A',@PWD,4,2,1),
(9403,'COA02B','经管学院副教练','136000002B',@PWD,4,2,1),
(9404,'COA03A','人文学院主教练','136000003A',@PWD,4,3,1),
(9405,'COA03B','人文学院副教练','136000003B',@PWD,4,3,1),
(9406,'COA04A','机电学院主教练','136000004A',@PWD,4,4,1),
(9407,'COA04B','机电学院副教练','136000004B',@PWD,4,4,1),
(9408,'COA05A','土建学院主教练','136000005A',@PWD,4,5,1),
(9409,'COA05B','土建学院副教练','136000005B',@PWD,4,5,1),
(9410,'COA06A','外语学院主教练','136000006A',@PWD,4,6,1),
(9411,'COA06B','外语学院副教练','136000006B',@PWD,4,6,1),
(9412,'COA07A','理学院主教练','136000007A',@PWD,4,7,1),
(9413,'COA07B','理学院副教练','136000007B',@PWD,4,7,1),
(9414,'COA08A','法学院主教练','136000008A',@PWD,4,8,1),
(9415,'COA08B','法学院副教练','136000008B',@PWD,4,8,1),
(9416,'COA09A','医学院主教练','136000009A',@PWD,4,9,1),
(9417,'COA09B','医学院副教练','136000009B',@PWD,4,9,1),
(9418,'COA10A','工商学院主教练','136000010A',@PWD,4,10,1),
(9419,'COA10B','工商学院副教练','136000010B',@PWD,4,10,1);
INSERT IGNORE INTO `d02_user_role` (`id`,`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`) VALUES
(9830,9401,4,'COACH',3,10),
(9831,9402,4,'COACH',3,2),
(9832,9403,4,'COACH',3,2),
(9833,9404,4,'COACH',3,3),
(9834,9405,4,'COACH',3,3),
(9835,9406,4,'COACH',3,4),
(9836,9407,4,'COACH',3,4),
(9837,9408,4,'COACH',3,5),
(9838,9409,4,'COACH',3,5),
(9839,9410,4,'COACH',3,6),
(9840,9411,4,'COACH',3,6),
(9841,9412,4,'COACH',3,7),
(9842,9413,4,'COACH',3,7),
(9843,9414,4,'COACH',3,8),
(9844,9415,4,'COACH',3,8),
(9845,9416,4,'COACH',3,9),
(9846,9417,4,'COACH',3,9),
(9847,9418,4,'COACH',3,33),
(9848,9419,4,'COACH',3,33);
-- 学院1主教练 20260004 归属队伍保持 TEAM001
UPDATE `d02_user_role` SET `role_code`='COACH', `scope_type`=3, `scope_id`=1
 WHERE `user_id`=(SELECT id FROM (SELECT id FROM `d01_account` WHERE `account_no`='20260004') t) AND `role_code`='COACH';

-- 6) 学生 200 名：每院 20 名
-- 历史数据里 STU1181..STU1200（信息二队球员）归属学院1，导致学院1 有 40 人、学院10 只有 1 人。
-- 把这 20 人整建制迁到学院10 并改名；多出来的 STU1020（无任何业务引用）删除，使总数精确为 200。
UPDATE `d01_account` SET `org_id`=10 WHERE `account_no` BETWEEN 'STU1181' AND 'STU1200';
UPDATE `d01_account` SET `user_name`='工商队球员01' WHERE `account_no`='STU1181';
UPDATE `d01_account` SET `user_name`='工商队球员02' WHERE `account_no`='STU1182';
UPDATE `d01_account` SET `user_name`='工商队球员03' WHERE `account_no`='STU1183';
UPDATE `d01_account` SET `user_name`='工商队球员04' WHERE `account_no`='STU1184';
UPDATE `d01_account` SET `user_name`='工商队球员05' WHERE `account_no`='STU1185';
UPDATE `d01_account` SET `user_name`='工商队球员06' WHERE `account_no`='STU1186';
UPDATE `d01_account` SET `user_name`='工商队球员07' WHERE `account_no`='STU1187';
UPDATE `d01_account` SET `user_name`='工商队球员08' WHERE `account_no`='STU1188';
UPDATE `d01_account` SET `user_name`='工商队球员09' WHERE `account_no`='STU1189';
UPDATE `d01_account` SET `user_name`='工商队球员10' WHERE `account_no`='STU1190';
UPDATE `d01_account` SET `user_name`='工商队球员11' WHERE `account_no`='STU1191';
UPDATE `d01_account` SET `user_name`='工商队球员12' WHERE `account_no`='STU1192';
UPDATE `d01_account` SET `user_name`='工商队球员13' WHERE `account_no`='STU1193';
UPDATE `d01_account` SET `user_name`='工商队球员14' WHERE `account_no`='STU1194';
UPDATE `d01_account` SET `user_name`='工商队球员15' WHERE `account_no`='STU1195';
UPDATE `d01_account` SET `user_name`='工商队球员16' WHERE `account_no`='STU1196';
UPDATE `d01_account` SET `user_name`='工商队球员17' WHERE `account_no`='STU1197';
UPDATE `d01_account` SET `user_name`='工商队球员18' WHERE `account_no`='STU1198';
UPDATE `d01_account` SET `user_name`='工商队球员19' WHERE `account_no`='STU1199';
UPDATE `d01_account` SET `user_name`='工商队球员20' WHERE `account_no`='STU1200';
DELETE FROM `d02_user_role` WHERE `user_id`=1020;
DELETE FROM `d01_account` WHERE `id`=1020 AND `account_no`='STU1020';
-- 兜底：所有学生账号都必须有 STUDENT 角色行
INSERT IGNORE INTO `d02_user_role` (`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`)
SELECT a.`id`, 5, 'STUDENT', 4, a.`id` FROM `d01_account` a WHERE a.`default_role`=5;

-- 7) 权限表保持 17 行（含学校端报表中心 M18_REPORT），由 sample_data.sql 维护

-- 8) 结果自检（正常应见：学校1 / 学院11 / 裁判15 / 教练20 / 学生200，合计247）
SELECT `default_role`, COUNT(*) AS cnt FROM `d01_account` GROUP BY `default_role` ORDER BY `default_role`;
SELECT COUNT(*) AS total_accounts FROM `d01_account`;
SELECT COUNT(*) AS referees_with_profile FROM `d07_referee`;

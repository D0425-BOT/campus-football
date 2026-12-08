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
-- 学院1主教练（账号 id=4）归属队伍保持 TEAM001
UPDATE `d02_user_role` SET `role_code`='COACH', `scope_type`=3, `scope_id`=1
 WHERE `user_id`=4 AND `role_code`='COACH';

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

-- 6.5) 统一账号编号为「字母前缀 + 3 位序号」，看账号即可辨认角色与序号
--   SCH001 学校管理员 / COL000 总学院管理员 / COL001-010 本院管理员（按学院）
--   REF001-015 裁判 / COA001-020 教练（每院 2 名）/ STU001-200 学生（每院 20 名）
UPDATE `d01_account` SET `account_no`='SCH001' WHERE `id`=1;
UPDATE `d01_account` SET `account_no`='COL000' WHERE `id`=2;
UPDATE `d01_account` SET `account_no`='COL001' WHERE `id`=9200;
UPDATE `d01_account` SET `account_no`='COL002' WHERE `id`=9101;
UPDATE `d01_account` SET `account_no`='COL003' WHERE `id`=9102;
UPDATE `d01_account` SET `account_no`='COL004' WHERE `id`=9103;
UPDATE `d01_account` SET `account_no`='COL005' WHERE `id`=9104;
UPDATE `d01_account` SET `account_no`='COL006' WHERE `id`=9105;
UPDATE `d01_account` SET `account_no`='COL007' WHERE `id`=9106;
UPDATE `d01_account` SET `account_no`='COL008' WHERE `id`=9107;
UPDATE `d01_account` SET `account_no`='COL009' WHERE `id`=9108;
UPDATE `d01_account` SET `account_no`='COL010' WHERE `id`=9109;
UPDATE `d01_account` SET `account_no`='REF001' WHERE `id`=3;
UPDATE `d01_account` SET `account_no`='REF002' WHERE `id`=9001;
UPDATE `d01_account` SET `account_no`='REF003' WHERE `id`=9002;
UPDATE `d01_account` SET `account_no`='REF004' WHERE `id`=9003;
UPDATE `d01_account` SET `account_no`='REF005' WHERE `id`=9301;
UPDATE `d01_account` SET `account_no`='REF006' WHERE `id`=9302;
UPDATE `d01_account` SET `account_no`='REF007' WHERE `id`=9303;
UPDATE `d01_account` SET `account_no`='REF008' WHERE `id`=9304;
UPDATE `d01_account` SET `account_no`='REF009' WHERE `id`=9305;
UPDATE `d01_account` SET `account_no`='REF010' WHERE `id`=9306;
UPDATE `d01_account` SET `account_no`='REF011' WHERE `id`=9307;
UPDATE `d01_account` SET `account_no`='REF012' WHERE `id`=9308;
UPDATE `d01_account` SET `account_no`='REF013' WHERE `id`=9309;
UPDATE `d01_account` SET `account_no`='REF014' WHERE `id`=9310;
UPDATE `d01_account` SET `account_no`='REF015' WHERE `id`=9311;
UPDATE `d01_account` SET `account_no`='COA001' WHERE `id`=4;
UPDATE `d01_account` SET `account_no`='COA002' WHERE `id`=9401;
UPDATE `d01_account` SET `account_no`='COA003' WHERE `id`=9402;
UPDATE `d01_account` SET `account_no`='COA004' WHERE `id`=9403;
UPDATE `d01_account` SET `account_no`='COA005' WHERE `id`=9404;
UPDATE `d01_account` SET `account_no`='COA006' WHERE `id`=9405;
UPDATE `d01_account` SET `account_no`='COA007' WHERE `id`=9406;
UPDATE `d01_account` SET `account_no`='COA008' WHERE `id`=9407;
UPDATE `d01_account` SET `account_no`='COA009' WHERE `id`=9408;
UPDATE `d01_account` SET `account_no`='COA010' WHERE `id`=9409;
UPDATE `d01_account` SET `account_no`='COA011' WHERE `id`=9410;
UPDATE `d01_account` SET `account_no`='COA012' WHERE `id`=9411;
UPDATE `d01_account` SET `account_no`='COA013' WHERE `id`=9412;
UPDATE `d01_account` SET `account_no`='COA014' WHERE `id`=9413;
UPDATE `d01_account` SET `account_no`='COA015' WHERE `id`=9414;
UPDATE `d01_account` SET `account_no`='COA016' WHERE `id`=9415;
UPDATE `d01_account` SET `account_no`='COA017' WHERE `id`=9416;
UPDATE `d01_account` SET `account_no`='COA018' WHERE `id`=9417;
UPDATE `d01_account` SET `account_no`='COA019' WHERE `id`=9418;
UPDATE `d01_account` SET `account_no`='COA020' WHERE `id`=9419;
UPDATE `d01_account` SET `account_no`='STU001' WHERE `id`=5;
UPDATE `d01_account` SET `account_no`='STU002' WHERE `id`=1001;
UPDATE `d01_account` SET `account_no`='STU003' WHERE `id`=1002;
UPDATE `d01_account` SET `account_no`='STU004' WHERE `id`=1003;
UPDATE `d01_account` SET `account_no`='STU005' WHERE `id`=1004;
UPDATE `d01_account` SET `account_no`='STU006' WHERE `id`=1005;
UPDATE `d01_account` SET `account_no`='STU007' WHERE `id`=1006;
UPDATE `d01_account` SET `account_no`='STU008' WHERE `id`=1007;
UPDATE `d01_account` SET `account_no`='STU009' WHERE `id`=1008;
UPDATE `d01_account` SET `account_no`='STU010' WHERE `id`=1009;
UPDATE `d01_account` SET `account_no`='STU011' WHERE `id`=1010;
UPDATE `d01_account` SET `account_no`='STU012' WHERE `id`=1011;
UPDATE `d01_account` SET `account_no`='STU013' WHERE `id`=1012;
UPDATE `d01_account` SET `account_no`='STU014' WHERE `id`=1013;
UPDATE `d01_account` SET `account_no`='STU015' WHERE `id`=1014;
UPDATE `d01_account` SET `account_no`='STU016' WHERE `id`=1015;
UPDATE `d01_account` SET `account_no`='STU017' WHERE `id`=1016;
UPDATE `d01_account` SET `account_no`='STU018' WHERE `id`=1017;
UPDATE `d01_account` SET `account_no`='STU019' WHERE `id`=1018;
UPDATE `d01_account` SET `account_no`='STU020' WHERE `id`=1019;
UPDATE `d01_account` SET `account_no`='STU021' WHERE `id`=1021;
UPDATE `d01_account` SET `account_no`='STU022' WHERE `id`=1022;
UPDATE `d01_account` SET `account_no`='STU023' WHERE `id`=1023;
UPDATE `d01_account` SET `account_no`='STU024' WHERE `id`=1024;
UPDATE `d01_account` SET `account_no`='STU025' WHERE `id`=1025;
UPDATE `d01_account` SET `account_no`='STU026' WHERE `id`=1026;
UPDATE `d01_account` SET `account_no`='STU027' WHERE `id`=1027;
UPDATE `d01_account` SET `account_no`='STU028' WHERE `id`=1028;
UPDATE `d01_account` SET `account_no`='STU029' WHERE `id`=1029;
UPDATE `d01_account` SET `account_no`='STU030' WHERE `id`=1030;
UPDATE `d01_account` SET `account_no`='STU031' WHERE `id`=1031;
UPDATE `d01_account` SET `account_no`='STU032' WHERE `id`=1032;
UPDATE `d01_account` SET `account_no`='STU033' WHERE `id`=1033;
UPDATE `d01_account` SET `account_no`='STU034' WHERE `id`=1034;
UPDATE `d01_account` SET `account_no`='STU035' WHERE `id`=1035;
UPDATE `d01_account` SET `account_no`='STU036' WHERE `id`=1036;
UPDATE `d01_account` SET `account_no`='STU037' WHERE `id`=1037;
UPDATE `d01_account` SET `account_no`='STU038' WHERE `id`=1038;
UPDATE `d01_account` SET `account_no`='STU039' WHERE `id`=1039;
UPDATE `d01_account` SET `account_no`='STU040' WHERE `id`=1040;
UPDATE `d01_account` SET `account_no`='STU041' WHERE `id`=1041;
UPDATE `d01_account` SET `account_no`='STU042' WHERE `id`=1042;
UPDATE `d01_account` SET `account_no`='STU043' WHERE `id`=1043;
UPDATE `d01_account` SET `account_no`='STU044' WHERE `id`=1044;
UPDATE `d01_account` SET `account_no`='STU045' WHERE `id`=1045;
UPDATE `d01_account` SET `account_no`='STU046' WHERE `id`=1046;
UPDATE `d01_account` SET `account_no`='STU047' WHERE `id`=1047;
UPDATE `d01_account` SET `account_no`='STU048' WHERE `id`=1048;
UPDATE `d01_account` SET `account_no`='STU049' WHERE `id`=1049;
UPDATE `d01_account` SET `account_no`='STU050' WHERE `id`=1050;
UPDATE `d01_account` SET `account_no`='STU051' WHERE `id`=1051;
UPDATE `d01_account` SET `account_no`='STU052' WHERE `id`=1052;
UPDATE `d01_account` SET `account_no`='STU053' WHERE `id`=1053;
UPDATE `d01_account` SET `account_no`='STU054' WHERE `id`=1054;
UPDATE `d01_account` SET `account_no`='STU055' WHERE `id`=1055;
UPDATE `d01_account` SET `account_no`='STU056' WHERE `id`=1056;
UPDATE `d01_account` SET `account_no`='STU057' WHERE `id`=1057;
UPDATE `d01_account` SET `account_no`='STU058' WHERE `id`=1058;
UPDATE `d01_account` SET `account_no`='STU059' WHERE `id`=1059;
UPDATE `d01_account` SET `account_no`='STU060' WHERE `id`=1060;
UPDATE `d01_account` SET `account_no`='STU061' WHERE `id`=1061;
UPDATE `d01_account` SET `account_no`='STU062' WHERE `id`=1062;
UPDATE `d01_account` SET `account_no`='STU063' WHERE `id`=1063;
UPDATE `d01_account` SET `account_no`='STU064' WHERE `id`=1064;
UPDATE `d01_account` SET `account_no`='STU065' WHERE `id`=1065;
UPDATE `d01_account` SET `account_no`='STU066' WHERE `id`=1066;
UPDATE `d01_account` SET `account_no`='STU067' WHERE `id`=1067;
UPDATE `d01_account` SET `account_no`='STU068' WHERE `id`=1068;
UPDATE `d01_account` SET `account_no`='STU069' WHERE `id`=1069;
UPDATE `d01_account` SET `account_no`='STU070' WHERE `id`=1070;
UPDATE `d01_account` SET `account_no`='STU071' WHERE `id`=1071;
UPDATE `d01_account` SET `account_no`='STU072' WHERE `id`=1072;
UPDATE `d01_account` SET `account_no`='STU073' WHERE `id`=1073;
UPDATE `d01_account` SET `account_no`='STU074' WHERE `id`=1074;
UPDATE `d01_account` SET `account_no`='STU075' WHERE `id`=1075;
UPDATE `d01_account` SET `account_no`='STU076' WHERE `id`=1076;
UPDATE `d01_account` SET `account_no`='STU077' WHERE `id`=1077;
UPDATE `d01_account` SET `account_no`='STU078' WHERE `id`=1078;
UPDATE `d01_account` SET `account_no`='STU079' WHERE `id`=1079;
UPDATE `d01_account` SET `account_no`='STU080' WHERE `id`=1080;
UPDATE `d01_account` SET `account_no`='STU081' WHERE `id`=1081;
UPDATE `d01_account` SET `account_no`='STU082' WHERE `id`=1082;
UPDATE `d01_account` SET `account_no`='STU083' WHERE `id`=1083;
UPDATE `d01_account` SET `account_no`='STU084' WHERE `id`=1084;
UPDATE `d01_account` SET `account_no`='STU085' WHERE `id`=1085;
UPDATE `d01_account` SET `account_no`='STU086' WHERE `id`=1086;
UPDATE `d01_account` SET `account_no`='STU087' WHERE `id`=1087;
UPDATE `d01_account` SET `account_no`='STU088' WHERE `id`=1088;
UPDATE `d01_account` SET `account_no`='STU089' WHERE `id`=1089;
UPDATE `d01_account` SET `account_no`='STU090' WHERE `id`=1090;
UPDATE `d01_account` SET `account_no`='STU091' WHERE `id`=1091;
UPDATE `d01_account` SET `account_no`='STU092' WHERE `id`=1092;
UPDATE `d01_account` SET `account_no`='STU093' WHERE `id`=1093;
UPDATE `d01_account` SET `account_no`='STU094' WHERE `id`=1094;
UPDATE `d01_account` SET `account_no`='STU095' WHERE `id`=1095;
UPDATE `d01_account` SET `account_no`='STU096' WHERE `id`=1096;
UPDATE `d01_account` SET `account_no`='STU097' WHERE `id`=1097;
UPDATE `d01_account` SET `account_no`='STU098' WHERE `id`=1098;
UPDATE `d01_account` SET `account_no`='STU099' WHERE `id`=1099;
UPDATE `d01_account` SET `account_no`='STU100' WHERE `id`=1100;
UPDATE `d01_account` SET `account_no`='STU101' WHERE `id`=1101;
UPDATE `d01_account` SET `account_no`='STU102' WHERE `id`=1102;
UPDATE `d01_account` SET `account_no`='STU103' WHERE `id`=1103;
UPDATE `d01_account` SET `account_no`='STU104' WHERE `id`=1104;
UPDATE `d01_account` SET `account_no`='STU105' WHERE `id`=1105;
UPDATE `d01_account` SET `account_no`='STU106' WHERE `id`=1106;
UPDATE `d01_account` SET `account_no`='STU107' WHERE `id`=1107;
UPDATE `d01_account` SET `account_no`='STU108' WHERE `id`=1108;
UPDATE `d01_account` SET `account_no`='STU109' WHERE `id`=1109;
UPDATE `d01_account` SET `account_no`='STU110' WHERE `id`=1110;
UPDATE `d01_account` SET `account_no`='STU111' WHERE `id`=1111;
UPDATE `d01_account` SET `account_no`='STU112' WHERE `id`=1112;
UPDATE `d01_account` SET `account_no`='STU113' WHERE `id`=1113;
UPDATE `d01_account` SET `account_no`='STU114' WHERE `id`=1114;
UPDATE `d01_account` SET `account_no`='STU115' WHERE `id`=1115;
UPDATE `d01_account` SET `account_no`='STU116' WHERE `id`=1116;
UPDATE `d01_account` SET `account_no`='STU117' WHERE `id`=1117;
UPDATE `d01_account` SET `account_no`='STU118' WHERE `id`=1118;
UPDATE `d01_account` SET `account_no`='STU119' WHERE `id`=1119;
UPDATE `d01_account` SET `account_no`='STU120' WHERE `id`=1120;
UPDATE `d01_account` SET `account_no`='STU121' WHERE `id`=1121;
UPDATE `d01_account` SET `account_no`='STU122' WHERE `id`=1122;
UPDATE `d01_account` SET `account_no`='STU123' WHERE `id`=1123;
UPDATE `d01_account` SET `account_no`='STU124' WHERE `id`=1124;
UPDATE `d01_account` SET `account_no`='STU125' WHERE `id`=1125;
UPDATE `d01_account` SET `account_no`='STU126' WHERE `id`=1126;
UPDATE `d01_account` SET `account_no`='STU127' WHERE `id`=1127;
UPDATE `d01_account` SET `account_no`='STU128' WHERE `id`=1128;
UPDATE `d01_account` SET `account_no`='STU129' WHERE `id`=1129;
UPDATE `d01_account` SET `account_no`='STU130' WHERE `id`=1130;
UPDATE `d01_account` SET `account_no`='STU131' WHERE `id`=1131;
UPDATE `d01_account` SET `account_no`='STU132' WHERE `id`=1132;
UPDATE `d01_account` SET `account_no`='STU133' WHERE `id`=1133;
UPDATE `d01_account` SET `account_no`='STU134' WHERE `id`=1134;
UPDATE `d01_account` SET `account_no`='STU135' WHERE `id`=1135;
UPDATE `d01_account` SET `account_no`='STU136' WHERE `id`=1136;
UPDATE `d01_account` SET `account_no`='STU137' WHERE `id`=1137;
UPDATE `d01_account` SET `account_no`='STU138' WHERE `id`=1138;
UPDATE `d01_account` SET `account_no`='STU139' WHERE `id`=1139;
UPDATE `d01_account` SET `account_no`='STU140' WHERE `id`=1140;
UPDATE `d01_account` SET `account_no`='STU141' WHERE `id`=1141;
UPDATE `d01_account` SET `account_no`='STU142' WHERE `id`=1142;
UPDATE `d01_account` SET `account_no`='STU143' WHERE `id`=1143;
UPDATE `d01_account` SET `account_no`='STU144' WHERE `id`=1144;
UPDATE `d01_account` SET `account_no`='STU145' WHERE `id`=1145;
UPDATE `d01_account` SET `account_no`='STU146' WHERE `id`=1146;
UPDATE `d01_account` SET `account_no`='STU147' WHERE `id`=1147;
UPDATE `d01_account` SET `account_no`='STU148' WHERE `id`=1148;
UPDATE `d01_account` SET `account_no`='STU149' WHERE `id`=1149;
UPDATE `d01_account` SET `account_no`='STU150' WHERE `id`=1150;
UPDATE `d01_account` SET `account_no`='STU151' WHERE `id`=1151;
UPDATE `d01_account` SET `account_no`='STU152' WHERE `id`=1152;
UPDATE `d01_account` SET `account_no`='STU153' WHERE `id`=1153;
UPDATE `d01_account` SET `account_no`='STU154' WHERE `id`=1154;
UPDATE `d01_account` SET `account_no`='STU155' WHERE `id`=1155;
UPDATE `d01_account` SET `account_no`='STU156' WHERE `id`=1156;
UPDATE `d01_account` SET `account_no`='STU157' WHERE `id`=1157;
UPDATE `d01_account` SET `account_no`='STU158' WHERE `id`=1158;
UPDATE `d01_account` SET `account_no`='STU159' WHERE `id`=1159;
UPDATE `d01_account` SET `account_no`='STU160' WHERE `id`=1160;
UPDATE `d01_account` SET `account_no`='STU161' WHERE `id`=1161;
UPDATE `d01_account` SET `account_no`='STU162' WHERE `id`=1162;
UPDATE `d01_account` SET `account_no`='STU163' WHERE `id`=1163;
UPDATE `d01_account` SET `account_no`='STU164' WHERE `id`=1164;
UPDATE `d01_account` SET `account_no`='STU165' WHERE `id`=1165;
UPDATE `d01_account` SET `account_no`='STU166' WHERE `id`=1166;
UPDATE `d01_account` SET `account_no`='STU167' WHERE `id`=1167;
UPDATE `d01_account` SET `account_no`='STU168' WHERE `id`=1168;
UPDATE `d01_account` SET `account_no`='STU169' WHERE `id`=1169;
UPDATE `d01_account` SET `account_no`='STU170' WHERE `id`=1170;
UPDATE `d01_account` SET `account_no`='STU171' WHERE `id`=1171;
UPDATE `d01_account` SET `account_no`='STU172' WHERE `id`=1172;
UPDATE `d01_account` SET `account_no`='STU173' WHERE `id`=1173;
UPDATE `d01_account` SET `account_no`='STU174' WHERE `id`=1174;
UPDATE `d01_account` SET `account_no`='STU175' WHERE `id`=1175;
UPDATE `d01_account` SET `account_no`='STU176' WHERE `id`=1176;
UPDATE `d01_account` SET `account_no`='STU177' WHERE `id`=1177;
UPDATE `d01_account` SET `account_no`='STU178' WHERE `id`=1178;
UPDATE `d01_account` SET `account_no`='STU179' WHERE `id`=1179;
UPDATE `d01_account` SET `account_no`='STU180' WHERE `id`=1180;
UPDATE `d01_account` SET `account_no`='STU181' WHERE `id`=1181;
UPDATE `d01_account` SET `account_no`='STU182' WHERE `id`=1182;
UPDATE `d01_account` SET `account_no`='STU183' WHERE `id`=1183;
UPDATE `d01_account` SET `account_no`='STU184' WHERE `id`=1184;
UPDATE `d01_account` SET `account_no`='STU185' WHERE `id`=1185;
UPDATE `d01_account` SET `account_no`='STU186' WHERE `id`=1186;
UPDATE `d01_account` SET `account_no`='STU187' WHERE `id`=1187;
UPDATE `d01_account` SET `account_no`='STU188' WHERE `id`=1188;
UPDATE `d01_account` SET `account_no`='STU189' WHERE `id`=1189;
UPDATE `d01_account` SET `account_no`='STU190' WHERE `id`=1190;
UPDATE `d01_account` SET `account_no`='STU191' WHERE `id`=1191;
UPDATE `d01_account` SET `account_no`='STU192' WHERE `id`=1192;
UPDATE `d01_account` SET `account_no`='STU193' WHERE `id`=1193;
UPDATE `d01_account` SET `account_no`='STU194' WHERE `id`=1194;
UPDATE `d01_account` SET `account_no`='STU195' WHERE `id`=1195;
UPDATE `d01_account` SET `account_no`='STU196' WHERE `id`=1196;
UPDATE `d01_account` SET `account_no`='STU197' WHERE `id`=1197;
UPDATE `d01_account` SET `account_no`='STU198' WHERE `id`=1198;
UPDATE `d01_account` SET `account_no`='STU199' WHERE `id`=1199;
UPDATE `d01_account` SET `account_no`='STU200' WHERE `id`=1200;
-- 裁判姓名统一为 裁判员01-15
UPDATE `d01_account` SET `user_name`='裁判员01' WHERE `account_no`='REF001';
UPDATE `d01_account` SET `user_name`='裁判员02' WHERE `account_no`='REF002';
UPDATE `d01_account` SET `user_name`='裁判员03' WHERE `account_no`='REF003';
UPDATE `d01_account` SET `user_name`='裁判员04' WHERE `account_no`='REF004';
UPDATE `d01_account` SET `user_name`='裁判员05' WHERE `account_no`='REF005';
UPDATE `d01_account` SET `user_name`='裁判员06' WHERE `account_no`='REF006';
UPDATE `d01_account` SET `user_name`='裁判员07' WHERE `account_no`='REF007';
UPDATE `d01_account` SET `user_name`='裁判员08' WHERE `account_no`='REF008';
UPDATE `d01_account` SET `user_name`='裁判员09' WHERE `account_no`='REF009';
UPDATE `d01_account` SET `user_name`='裁判员10' WHERE `account_no`='REF010';
UPDATE `d01_account` SET `user_name`='裁判员11' WHERE `account_no`='REF011';
UPDATE `d01_account` SET `user_name`='裁判员12' WHERE `account_no`='REF012';
UPDATE `d01_account` SET `user_name`='裁判员13' WHERE `account_no`='REF013';
UPDATE `d01_account` SET `user_name`='裁判员14' WHERE `account_no`='REF014';
UPDATE `d01_account` SET `user_name`='裁判员15' WHERE `account_no`='REF015';

-- 7) 权限表保持 17 行（含学校端报表中心 M18_REPORT），由 sample_data.sql 维护

-- 8) 结果自检（正常应见：学校1 / 学院11 / 裁判15 / 教练20 / 学生200，合计247）
SELECT `default_role`, COUNT(*) AS cnt FROM `d01_account` GROUP BY `default_role` ORDER BY `default_role`;
SELECT COUNT(*) AS total_accounts FROM `d01_account`;
SELECT COUNT(*) AS referees_with_profile FROM `d07_referee`;

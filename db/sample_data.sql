-- 东大校园足球俱乐部联赛综合管理系统 · 整赛季演示数据（幂等，可重复执行）;

-- 依赖顺序：账号/学院/场地/裁判 -> 队伍 -> 名单/分组 -> 赛程 -> 指派/赛况/成绩 -> 判罚/停赛/申诉 -> 待办/通知/统计;

SET NAMES utf8mb4;

INSERT IGNORE INTO `d04_college` (`id`,`college_no`,`college_name`,`contact_name`,`contact_phone`) VALUES
(4,'COL004','机电工程学院','陈老师','13800000104'),
(5,'COL005','土木建筑工程学院','刘老师','13800000105'),
(6,'COL006','外国语学院','赵老师','13800000106'),
(7,'COL007','理学院','周老师','13800000107'),
(8,'COL008','法学院','吴老师','13800000108'),
(9,'COL009','医学院','郑老师','13800000109'),
(10,'COL010','工商管理学院','孙老师','13800000110');

INSERT IGNORE INTO `d06_venue` (`id`,`venue_no`,`venue_name`,`venue_type`,`open_slots`,`status`,`slot_minutes`) VALUES
(3,'VEN003','北区标准足球场',1,'08:00-12:00,14:00-18:00',1,90),
(4,'VEN004','南区训练场',1,'08:00-12:00,14:00-18:00',1,90),
(5,'VEN005','体育馆五人制场',1,'08:00-12:00,14:00-18:00',1,90);

INSERT IGNORE INTO `d05_team` (`id`,`team_no`,`team_name`,`college_id`,`season_id`,`captain_id`,`coach_id`) VALUES
(3,'TEAM003','人文学院足球队',3,1,NULL,NULL),
(4,'TEAM004','机电学院足球队',4,1,NULL,NULL),
(5,'TEAM005','土建学院足球队',5,1,NULL,NULL),
(6,'TEAM006','外国语学院足球队',6,1,NULL,NULL),
(7,'TEAM007','理学院足球队',7,1,NULL,NULL),
(8,'TEAM008','法学院足球队',8,1,NULL,NULL),
(9,'TEAM009','医学院足球队',9,1,NULL,NULL),
(10,'TEAM010','工商学院足球队',10,1,NULL,NULL);

INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES
(1001,'STU002','信息队球员01','13900001001','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1002,'STU003','信息队球员02','13900001002','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1003,'STU004','信息队球员03','13900001003','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1004,'STU005','信息队球员04','13900001004','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1005,'STU006','信息队球员05','13900001005','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1006,'STU007','信息队球员06','13900001006','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1007,'STU008','信息队球员07','13900001007','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1008,'STU009','信息队球员08','13900001008','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1009,'STU010','信息队球员09','13900001009','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1010,'STU011','信息队球员10','13900001010','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1011,'STU012','信息队球员11','13900001011','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1012,'STU013','信息队球员12','13900001012','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1013,'STU014','信息队球员13','13900001013','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1014,'STU015','信息队球员14','13900001014','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1015,'STU016','信息队球员15','13900001015','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1016,'STU017','信息队球员16','13900001016','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1017,'STU018','信息队球员17','13900001017','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1018,'STU019','信息队球员18','13900001018','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1019,'STU020','信息队球员19','13900001019','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,1,1),
(1021,'STU021','经管队球员01','13900001021','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1022,'STU022','经管队球员02','13900001022','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1023,'STU023','经管队球员03','13900001023','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1024,'STU024','经管队球员04','13900001024','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1025,'STU025','经管队球员05','13900001025','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1026,'STU026','经管队球员06','13900001026','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1027,'STU027','经管队球员07','13900001027','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1028,'STU028','经管队球员08','13900001028','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1029,'STU029','经管队球员09','13900001029','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1030,'STU030','经管队球员10','13900001030','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1031,'STU031','经管队球员11','13900001031','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1032,'STU032','经管队球员12','13900001032','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1033,'STU033','经管队球员13','13900001033','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1034,'STU034','经管队球员14','13900001034','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1035,'STU035','经管队球员15','13900001035','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1036,'STU036','经管队球员16','13900001036','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1037,'STU037','经管队球员17','13900001037','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1038,'STU038','经管队球员18','13900001038','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1039,'STU039','经管队球员19','13900001039','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1040,'STU040','经管队球员20','13900001040','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,2,1),
(1041,'STU041','人文队球员01','13900001041','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1042,'STU042','人文队球员02','13900001042','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1043,'STU043','人文队球员03','13900001043','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1044,'STU044','人文队球员04','13900001044','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1045,'STU045','人文队球员05','13900001045','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1046,'STU046','人文队球员06','13900001046','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1047,'STU047','人文队球员07','13900001047','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1048,'STU048','人文队球员08','13900001048','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1049,'STU049','人文队球员09','13900001049','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1050,'STU050','人文队球员10','13900001050','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1051,'STU051','人文队球员11','13900001051','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1052,'STU052','人文队球员12','13900001052','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1053,'STU053','人文队球员13','13900001053','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1054,'STU054','人文队球员14','13900001054','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1055,'STU055','人文队球员15','13900001055','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1056,'STU056','人文队球员16','13900001056','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1057,'STU057','人文队球员17','13900001057','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1058,'STU058','人文队球员18','13900001058','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1059,'STU059','人文队球员19','13900001059','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1060,'STU060','人文队球员20','13900001060','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,3,1),
(1061,'STU061','机电队球员01','13900001061','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1062,'STU062','机电队球员02','13900001062','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1063,'STU063','机电队球员03','13900001063','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1064,'STU064','机电队球员04','13900001064','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1065,'STU065','机电队球员05','13900001065','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1066,'STU066','机电队球员06','13900001066','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1067,'STU067','机电队球员07','13900001067','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1068,'STU068','机电队球员08','13900001068','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1069,'STU069','机电队球员09','13900001069','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1070,'STU070','机电队球员10','13900001070','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1071,'STU071','机电队球员11','13900001071','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1072,'STU072','机电队球员12','13900001072','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1073,'STU073','机电队球员13','13900001073','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1074,'STU074','机电队球员14','13900001074','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1075,'STU075','机电队球员15','13900001075','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1076,'STU076','机电队球员16','13900001076','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1077,'STU077','机电队球员17','13900001077','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1078,'STU078','机电队球员18','13900001078','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1079,'STU079','机电队球员19','13900001079','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1080,'STU080','机电队球员20','13900001080','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,4,1),
(1081,'STU081','土建队球员01','13900001081','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1082,'STU082','土建队球员02','13900001082','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1083,'STU083','土建队球员03','13900001083','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1084,'STU084','土建队球员04','13900001084','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1085,'STU085','土建队球员05','13900001085','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1086,'STU086','土建队球员06','13900001086','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1087,'STU087','土建队球员07','13900001087','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1088,'STU088','土建队球员08','13900001088','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1089,'STU089','土建队球员09','13900001089','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1090,'STU090','土建队球员10','13900001090','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1091,'STU091','土建队球员11','13900001091','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1092,'STU092','土建队球员12','13900001092','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1093,'STU093','土建队球员13','13900001093','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1094,'STU094','土建队球员14','13900001094','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1095,'STU095','土建队球员15','13900001095','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1096,'STU096','土建队球员16','13900001096','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1097,'STU097','土建队球员17','13900001097','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1098,'STU098','土建队球员18','13900001098','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1099,'STU099','土建队球员19','13900001099','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1100,'STU100','土建队球员20','13900001100','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,5,1),
(1101,'STU101','外国队球员01','13900001101','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1102,'STU102','外国队球员02','13900001102','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1103,'STU103','外国队球员03','13900001103','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1104,'STU104','外国队球员04','13900001104','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1105,'STU105','外国队球员05','13900001105','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1106,'STU106','外国队球员06','13900001106','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1107,'STU107','外国队球员07','13900001107','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1108,'STU108','外国队球员08','13900001108','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1109,'STU109','外国队球员09','13900001109','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1110,'STU110','外国队球员10','13900001110','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1111,'STU111','外国队球员11','13900001111','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1112,'STU112','外国队球员12','13900001112','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1113,'STU113','外国队球员13','13900001113','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1114,'STU114','外国队球员14','13900001114','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1115,'STU115','外国队球员15','13900001115','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1116,'STU116','外国队球员16','13900001116','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1117,'STU117','外国队球员17','13900001117','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1118,'STU118','外国队球员18','13900001118','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1119,'STU119','外国队球员19','13900001119','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1120,'STU120','外国队球员20','13900001120','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,6,1),
(1121,'STU121','理学队球员01','13900001121','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1122,'STU122','理学队球员02','13900001122','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1123,'STU123','理学队球员03','13900001123','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1124,'STU124','理学队球员04','13900001124','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1125,'STU125','理学队球员05','13900001125','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1126,'STU126','理学队球员06','13900001126','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1127,'STU127','理学队球员07','13900001127','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1128,'STU128','理学队球员08','13900001128','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1129,'STU129','理学队球员09','13900001129','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1130,'STU130','理学队球员10','13900001130','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1131,'STU131','理学队球员11','13900001131','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1132,'STU132','理学队球员12','13900001132','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1133,'STU133','理学队球员13','13900001133','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1134,'STU134','理学队球员14','13900001134','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1135,'STU135','理学队球员15','13900001135','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1136,'STU136','理学队球员16','13900001136','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1137,'STU137','理学队球员17','13900001137','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1138,'STU138','理学队球员18','13900001138','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1139,'STU139','理学队球员19','13900001139','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1140,'STU140','理学队球员20','13900001140','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,7,1),
(1141,'STU141','法学队球员01','13900001141','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1142,'STU142','法学队球员02','13900001142','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1143,'STU143','法学队球员03','13900001143','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1144,'STU144','法学队球员04','13900001144','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1145,'STU145','法学队球员05','13900001145','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1146,'STU146','法学队球员06','13900001146','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1147,'STU147','法学队球员07','13900001147','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1148,'STU148','法学队球员08','13900001148','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1149,'STU149','法学队球员09','13900001149','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1150,'STU150','法学队球员10','13900001150','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1151,'STU151','法学队球员11','13900001151','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1152,'STU152','法学队球员12','13900001152','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1153,'STU153','法学队球员13','13900001153','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1154,'STU154','法学队球员14','13900001154','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1155,'STU155','法学队球员15','13900001155','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1156,'STU156','法学队球员16','13900001156','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1157,'STU157','法学队球员17','13900001157','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1158,'STU158','法学队球员18','13900001158','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1159,'STU159','法学队球员19','13900001159','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1160,'STU160','法学队球员20','13900001160','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,8,1),
(1161,'STU161','医学队球员01','13900001161','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1162,'STU162','医学队球员02','13900001162','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1163,'STU163','医学队球员03','13900001163','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1164,'STU164','医学队球员04','13900001164','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1165,'STU165','医学队球员05','13900001165','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1166,'STU166','医学队球员06','13900001166','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1167,'STU167','医学队球员07','13900001167','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1168,'STU168','医学队球员08','13900001168','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1169,'STU169','医学队球员09','13900001169','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1170,'STU170','医学队球员10','13900001170','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1171,'STU171','医学队球员11','13900001171','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1172,'STU172','医学队球员12','13900001172','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1173,'STU173','医学队球员13','13900001173','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1174,'STU174','医学队球员14','13900001174','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1175,'STU175','医学队球员15','13900001175','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1176,'STU176','医学队球员16','13900001176','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1177,'STU177','医学队球员17','13900001177','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1178,'STU178','医学队球员18','13900001178','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1179,'STU179','医学队球员19','13900001179','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1180,'STU180','医学队球员20','13900001180','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,9,1),
(1181,'STU181','工商队球员01','13900001181','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1182,'STU182','工商队球员02','13900001182','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1183,'STU183','工商队球员03','13900001183','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1184,'STU184','工商队球员04','13900001184','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1185,'STU185','工商队球员05','13900001185','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1186,'STU186','工商队球员06','13900001186','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1187,'STU187','工商队球员07','13900001187','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1188,'STU188','工商队球员08','13900001188','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1189,'STU189','工商队球员09','13900001189','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1190,'STU190','工商队球员10','13900001190','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1191,'STU191','工商队球员11','13900001191','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1192,'STU192','工商队球员12','13900001192','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1193,'STU193','工商队球员13','13900001193','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1194,'STU194','工商队球员14','13900001194','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1195,'STU195','工商队球员15','13900001195','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1196,'STU196','工商队球员16','13900001196','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1197,'STU197','工商队球员17','13900001197','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1198,'STU198','工商队球员18','13900001198','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1199,'STU199','工商队球员19','13900001199','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1),
(1200,'STU200','工商队球员20','13900001200','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',5,10,1);

INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES
(9001,'REF002','裁判员1','13700000001','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',3,NULL,1),
(9002,'REF003','裁判员2','13700000002','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',3,NULL,1),
(9003,'REF004','裁判员3','13700000003','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',3,NULL,1);

INSERT IGNORE INTO `d07_referee` (`id`,`referee_no`,`user_id`,`referee_level`,`cert_no`) VALUES
(2,'REF002',9001,'国家二级','CERT-2026-002'),
(3,'REF003',9002,'国家二级','CERT-2026-003'),
(4,'REF004',9003,'国家二级','CERT-2026-004');

INSERT IGNORE INTO `d13_roster` (`id`,`team_id`,`event_id`,`user_id`,`jersey_no`,`position`,`list_status`,`college_review_status`,`school_review_status`,`locked`,`season_id`) VALUES
(200,1,1,5,'23','中场',1,1,1,0,1),
(1,1,1,1001,1,'中场',1,1,1,0,1),
(2,1,1,1002,2,'后卫',1,1,1,0,1),
(3,1,1,1003,3,'守门员',1,1,1,0,1),
(4,1,1,1004,4,'前锋',1,1,1,0,1),
(5,1,1,1005,5,'中场',1,1,1,0,1),
(6,1,1,1006,6,'后卫',1,1,1,0,1),
(7,1,1,1007,7,'守门员',1,1,1,0,1),
(8,1,1,1008,8,'前锋',1,1,1,0,1),
(9,1,1,1009,9,'中场',1,1,1,0,1),
(10,1,1,1010,10,'后卫',1,1,1,0,1),
(11,1,1,1011,11,'守门员',1,1,1,0,1),
(12,1,1,1012,12,'前锋',1,1,1,0,1),
(13,2,1,1021,1,'中场',1,1,1,0,1),
(14,2,1,1022,2,'后卫',1,1,1,0,1),
(15,2,1,1023,3,'守门员',1,1,1,0,1),
(16,2,1,1024,4,'前锋',1,1,1,0,1),
(17,2,1,1025,5,'中场',1,1,1,0,1),
(18,2,1,1026,6,'后卫',1,1,1,0,1),
(19,2,1,1027,7,'守门员',1,1,1,0,1),
(20,2,1,1028,8,'前锋',1,1,1,0,1),
(21,2,1,1029,9,'中场',1,1,1,0,1),
(22,2,1,1030,10,'后卫',1,1,1,0,1),
(23,2,1,1031,11,'守门员',1,1,1,0,1),
(24,2,1,1032,12,'前锋',1,1,1,0,1),
(25,3,1,1041,1,'中场',1,1,0,0,1),
(26,3,1,1042,2,'后卫',1,1,0,0,1),
(27,3,1,1043,3,'守门员',1,1,0,0,1),
(28,3,1,1044,4,'前锋',1,1,0,0,1),
(29,3,1,1045,5,'中场',1,1,0,0,1),
(30,3,1,1046,6,'后卫',1,1,0,0,1),
(31,3,1,1047,7,'守门员',1,1,0,0,1),
(32,3,1,1048,8,'前锋',1,1,0,0,1),
(33,3,1,1049,9,'中场',1,1,0,0,1),
(34,3,1,1050,10,'后卫',1,1,0,0,1),
(35,3,1,1051,11,'守门员',1,1,0,0,1),
(36,3,1,1052,12,'前锋',1,1,0,0,1),
(37,4,1,1061,1,'中场',1,1,0,0,1),
(38,4,1,1062,2,'后卫',1,1,0,0,1),
(39,4,1,1063,3,'守门员',1,1,0,0,1),
(40,4,1,1064,4,'前锋',1,1,0,0,1),
(41,4,1,1065,5,'中场',1,1,0,0,1),
(42,4,1,1066,6,'后卫',1,1,0,0,1),
(43,4,1,1067,7,'守门员',1,1,0,0,1),
(44,4,1,1068,8,'前锋',1,1,0,0,1),
(45,4,1,1069,9,'中场',1,1,0,0,1),
(46,4,1,1070,10,'后卫',1,1,0,0,1),
(47,4,1,1071,11,'守门员',1,1,0,0,1),
(48,4,1,1072,12,'前锋',1,1,0,0,1),
(49,5,1,1081,1,'中场',1,1,0,0,1),
(50,5,1,1082,2,'后卫',1,1,0,0,1),
(51,5,1,1083,3,'守门员',1,1,0,0,1),
(52,5,1,1084,4,'前锋',1,1,0,0,1),
(53,5,1,1085,5,'中场',1,1,0,0,1),
(54,5,1,1086,6,'后卫',1,1,0,0,1),
(55,5,1,1087,7,'守门员',1,1,0,0,1),
(56,5,1,1088,8,'前锋',1,1,0,0,1),
(57,5,1,1089,9,'中场',1,1,0,0,1),
(58,5,1,1090,10,'后卫',1,1,0,0,1),
(59,5,1,1091,11,'守门员',1,1,0,0,1),
(60,5,1,1092,12,'前锋',1,1,0,0,1),
(61,6,1,1101,1,'中场',1,1,0,0,1),
(62,6,1,1102,2,'后卫',1,1,0,0,1),
(63,6,1,1103,3,'守门员',1,1,0,0,1),
(64,6,1,1104,4,'前锋',1,1,0,0,1),
(65,6,1,1105,5,'中场',1,1,0,0,1),
(66,6,1,1106,6,'后卫',1,1,0,0,1),
(67,6,1,1107,7,'守门员',1,1,0,0,1),
(68,6,1,1108,8,'前锋',1,1,0,0,1),
(69,6,1,1109,9,'中场',1,1,0,0,1),
(70,6,1,1110,10,'后卫',1,1,0,0,1),
(71,6,1,1111,11,'守门员',1,1,0,0,1),
(72,6,1,1112,12,'前锋',1,1,0,0,1),
(73,7,1,1121,1,'中场',1,1,0,0,1),
(74,7,1,1122,2,'后卫',1,1,0,0,1),
(75,7,1,1123,3,'守门员',1,1,0,0,1),
(76,7,1,1124,4,'前锋',1,1,0,0,1),
(77,7,1,1125,5,'中场',1,1,0,0,1),
(78,7,1,1126,6,'后卫',1,1,0,0,1),
(79,7,1,1127,7,'守门员',1,1,0,0,1),
(80,7,1,1128,8,'前锋',1,1,0,0,1),
(81,7,1,1129,9,'中场',1,1,0,0,1),
(82,7,1,1130,10,'后卫',1,1,0,0,1),
(83,7,1,1131,11,'守门员',1,1,0,0,1),
(84,7,1,1132,12,'前锋',1,1,0,0,1),
(85,8,1,1141,1,'中场',1,1,0,0,1),
(86,8,1,1142,2,'后卫',1,1,0,0,1),
(87,8,1,1143,3,'守门员',1,1,0,0,1),
(88,8,1,1144,4,'前锋',1,1,0,0,1),
(89,8,1,1145,5,'中场',1,1,0,0,1),
(90,8,1,1146,6,'后卫',1,1,0,0,1),
(91,8,1,1147,7,'守门员',1,1,0,0,1),
(92,8,1,1148,8,'前锋',1,1,0,0,1),
(93,8,1,1149,9,'中场',1,1,0,0,1),
(94,8,1,1150,10,'后卫',1,1,0,0,1),
(95,8,1,1151,11,'守门员',1,1,0,0,1),
(96,8,1,1152,12,'前锋',1,1,0,0,1),
(97,9,1,1161,1,'中场',1,1,0,0,1),
(98,9,1,1162,2,'后卫',1,1,0,0,1),
(99,9,1,1163,3,'守门员',1,1,0,0,1),
(100,9,1,1164,4,'前锋',1,1,0,0,1),
(101,9,1,1165,5,'中场',1,1,0,0,1),
(102,9,1,1166,6,'后卫',1,1,0,0,1),
(103,9,1,1167,7,'守门员',1,1,0,0,1),
(104,9,1,1168,8,'前锋',1,1,0,0,1),
(105,9,1,1169,9,'中场',1,1,0,0,1),
(106,9,1,1170,10,'后卫',1,1,0,0,1),
(107,9,1,1171,11,'守门员',1,1,0,0,1),
(108,9,1,1172,12,'前锋',1,1,0,0,1),
(109,10,1,1181,1,'中场',1,1,0,0,1),
(110,10,1,1182,2,'后卫',1,1,0,0,1),
(111,10,1,1183,3,'守门员',1,1,0,0,1),
(112,10,1,1184,4,'前锋',1,1,0,0,1),
(113,10,1,1185,5,'中场',1,1,0,0,1),
(114,10,1,1186,6,'后卫',1,1,0,0,1),
(115,10,1,1187,7,'守门员',1,1,0,0,1),
(116,10,1,1188,8,'前锋',1,1,0,0,1),
(117,10,1,1189,9,'中场',1,1,0,0,1),
(118,10,1,1190,10,'后卫',1,1,0,0,1);

INSERT IGNORE INTO `d14_group` (`id`,`event_id`,`group_no`,`team_id`,`group_points`) VALUES
(1,1,'A',1,0),
(2,1,'A',2,0),
(3,1,'A',3,0),
(4,1,'A',4,0),
(5,1,'A',5,0),
(6,1,'B',6,0),
(7,1,'B',7,0),
(8,1,'B',8,0),
(9,1,'B',9,0),
(10,1,'B',10,0);

-- college_id 一律等于学生账号 org_id：下面 1001–1008 全部属于信息学院 #1，
-- 不能按 1..8 顺序写，否则「信息队球员02」会被显示成「经济管理学院」并串院。
-- 1181–1200 属于工商学院 #10，其资格记录末尾统一按账号 org_id 修正。
-- review_status 合法码值只有 0 待审 / 1 通过 / 2 退回，3 会让列表错误显示成「待审」。
INSERT IGNORE INTO `d11_qualification` (`id`,`apply_no`,`season_id`,`user_id`,`college_id`,`physical_ok`,`insurance_ok`,`review_status`,`school_review_status`,`school_review_by`,`school_review_time`) VALUES
(1,'Q2026001',1,1001,1,1,1,1,0,NULL,NULL),
(2,'Q2026002',1,1002,1,1,1,2,1,1,'2026-03-01 10:00:00'),
(3,'Q2026003',1,1003,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(4,'Q2026004',1,1004,1,1,1,0,0,NULL,NULL),
(5,'Q2026005',1,1005,1,1,1,1,0,NULL,NULL),
(6,'Q2026006',1,1006,1,1,1,2,1,1,'2026-03-01 10:00:00'),
(7,'Q2026007',1,1007,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(8,'Q2026008',1,1008,1,1,1,0,0,NULL,NULL),
-- team10 名单球员（1181~1195）的赛季资格，已通过两级审核，供名单报送校验
(20,'Q2026020',1,1181,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(21,'Q2026021',1,1182,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(22,'Q2026022',1,1183,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(23,'Q2026023',1,1184,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(24,'Q2026024',1,1185,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(25,'Q2026025',1,1186,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(26,'Q2026026',1,1187,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(27,'Q2026027',1,1188,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(28,'Q2026028',1,1189,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(29,'Q2026029',1,1190,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(30,'Q2026030',1,1191,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(31,'Q2026031',1,1192,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(32,'Q2026032',1,1193,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(33,'Q2026033',1,1194,1,1,1,1,1,1,'2026-03-01 10:00:00'),
(34,'Q2026034',1,1195,1,1,1,1,1,1,'2026-03-01 10:00:00');

INSERT IGNORE INTO `d12_registration` (`id`,`reg_no`,`season_id`,`event_id`,`team_id`,`submit_time`,`approve_status`,`roster_count`,`college_review_status`,`school_review_status`,`locked`) VALUES
(1,'R2026001',1,1,1,'2026-03-01 09:00:00',1,12,1,1,1),
(2,'R2026002',1,1,2,'2026-03-02 09:00:00',1,12,1,1,1),
(3,'R2026003',1,1,3,'2026-03-03 09:00:00',1,12,1,1,1),
(4,'R2026004',1,1,4,'2026-03-04 09:00:00',0,12,1,0,0);

INSERT IGNORE INTO `d15_schedule` (`id`,`match_no`,`season_id`,`event_id`,`home_team_id`,`away_team_id`,`venue_id`,`match_time`,`slot_start`,`slot_end`,`round_no`,`match_status`,`publish_status`,`change_reason`) VALUES
(1,'M2026-001',1,1,1,2,1,'2026-03-07 14:00:00','2026-03-07 14:00:00','2026-03-07 15:30:00',1,3,1,NULL),
(2,'M2026-002',1,1,3,4,2,'2026-03-07 17:00:00','2026-03-07 17:00:00','2026-03-07 18:30:00',1,3,1,NULL),
(3,'M2026-003',1,1,5,6,1,'2026-03-10 14:00:00','2026-03-10 14:00:00','2026-03-10 15:30:00',2,3,1,NULL),
(4,'M2026-004',1,1,7,8,2,'2026-03-10 17:00:00','2026-03-10 17:00:00','2026-03-10 18:30:00',2,3,1,NULL),
(5,'M2026-005',1,1,1,3,1,'2026-03-13 14:00:00','2026-03-13 14:00:00','2026-03-13 15:30:00',3,1,1,NULL),
(6,'M2026-006',1,1,2,4,2,'2026-03-13 17:00:00','2026-03-13 17:00:00','2026-03-13 18:30:00',3,1,1,NULL),
(7,'M2026-007',1,1,5,7,1,'2026-03-16 14:00:00','2026-03-16 14:00:00','2026-03-16 15:30:00',4,1,1,NULL),
(8,'M2026-008',1,1,9,10,2,'2026-03-16 17:00:00','2026-03-16 17:00:00','2026-03-16 18:30:00',4,1,1,NULL),
(9,'M2026-009',1,1,2,5,3,'2026-03-19 14:00:00','2026-03-19 14:00:00','2026-03-19 15:30:00',5,1,1,NULL),
(10,'M2026-010',1,1,1,4,1,'2026-03-12 15:00:00','2026-03-12 15:00:00','2026-03-12 16:30:00',2,3,1,NULL);

INSERT IGNORE INTO `d16_referee_assign` (`id`,`match_id`,`referee_id`,`role_type`,`assign_status`,`change_reason`,`assign_time`,`confirm_deadline`,`change_apply_time`) VALUES
(1,1,1,1,1,NULL,NULL,NULL,NULL),
(2,2,2,1,1,NULL,NULL,NULL,NULL),
(3,3,3,1,1,NULL,NULL,NULL,NULL),
(4,4,4,1,1,NULL,NULL,NULL,NULL),
(5,5,1,1,1,NULL,NULL,NULL,NULL),
(6,6,2,1,1,NULL,NULL,NULL,NULL),
(7,7,3,1,1,NULL,NULL,NULL,NULL),
(8,8,1,1,1,NULL,NULL,NULL,NULL),
(9,9,1,1,1,NULL,NULL,NULL,NULL),
(10,4,1,2,1,NULL,NULL,NULL,NULL);

INSERT IGNORE INTO `d17_match_record` (`id`,`match_id`,`home_score`,`away_score`,`record_status`,`confirm_by`,`confirm_time`,`match_end_time`,`referee_sign`,`home_captain_sign`,`away_captain_sign`) VALUES
(1,1,2,1,1,1,'2026-03-07 15:45:00','2026-03-07 15:50:00',1,1,1),
(2,2,1,1,1,1,'2026-03-07 18:45:00','2026-03-07 18:50:00',1,1,1),
(3,3,3,0,1,1,'2026-03-10 15:45:00','2026-03-10 15:50:00',1,1,1),
(4,4,0,2,1,1,'2026-03-10 18:45:00','2026-03-10 18:50:00',1,1,1);

INSERT IGNORE INTO `d21_score` (`id`,`match_id`,`season_id`,`event_id`,`home_score`,`away_score`,`score_status`,`publish_time`,`status_version`,`confirm_time`,`archive_time`) VALUES
(1,1,1,1,2,1,'已归档','2026-03-12 10:00:00',0,NOW(),NOW()),
(2,2,1,1,1,1,'已公示','2026-03-13 10:00:00',1,NOW(),NULL),
(3,3,1,1,3,0,'已确认',NULL,2,NOW(),NULL),
(4,4,1,1,0,2,'待确认',NULL,3,NULL,NULL),
(5,5,1,1,2,2,'进行中',NULL,4,NULL,NULL),
(6,6,1,1,0,0,'待开赛',NULL,5,NULL,NULL),
(7,7,1,1,0,0,'待开赛',NULL,6,NULL,NULL),
(8,8,1,1,0,0,'待开赛',NULL,7,NULL,NULL),
(9,9,1,1,0,0,'待开赛',NULL,8,NULL,NULL),
(10,10,1,1,1,1,'待确认',NULL,1,NULL,NULL);

INSERT IGNORE INTO `d18_match_event` (`id`,`match_id`,`event_minute`,`event_type`,`player_id`,`team_id`) VALUES
(1,1,37,1,1001,1),
(2,1,44,1,1002,1),
(3,1,51,1,1021,2),
(4,2,58,1,1041,3),
(5,2,65,1,1061,4),
(6,3,72,1,1081,5),
(7,3,79,1,1082,5),
(8,3,86,1,1083,5),
(9,4,93,1,1141,8),
(10,4,100,1,1142,8);

INSERT IGNORE INTO `d19_foul_record` (`id`,`match_id`,`player_id`,`event_id`,`card_type`,`foul_desc`,`referee_id`,`season_id`,`foul_minute`) VALUES
(1,1,1001,1,1,'黄牌：战术犯规',1,1,25),
(2,5,1001,1,1,'黄牌：拉人',1,1,30),
(3,3,1081,1,2,'红牌：严重犯规',1,1,35),
(4,2,1041,1,1,'黄牌：拖延时间',1,1,40),
(5,9,1001,2,1,'黄牌：五人制杯赛（另一赛事，不累计）',1,1,45);

INSERT IGNORE INTO `d20_suspension` (`id`,`player_id`,`event_id`,`season_id`,`match_id`,`suspend_rounds`,`source_card`,`exec_status`,`card_count`,`source_match_ids`,`waived`,`exec_match_id`) VALUES
(1,1001,1,1,5,1,'黄牌累计2张',0,2,'YELLOW-1-1',0,NULL),
(2,1081,1,1,3,1,'红牌',0,1,'RED-3',0,NULL);

INSERT IGNORE INTO `d22_publicity` (`id`,`publish_no`,`season_id`,`publish_scope`,`publish_time`,`operator_id`,`publicity_start_time`,`publicity_end_time`,`appeal_deadline_time`,`pause_flag`,`appeal_count`) VALUES (1,'PUB2026-001',1,'全校',NOW(),1,NOW(),DATE_ADD(NOW(), INTERVAL 48 HOUR),DATE_ADD(NOW(), INTERVAL 96 HOUR),0,1);

INSERT IGNORE INTO `d24_appeal` (`id`,`appeal_no`,`match_id`,`applicant_id`,`appeal_type`,`reason`,`appeal_status`,`submit_time`,`base_type`,`base_time`,`deadline_time`,`evidence_file_id`,`accept_time`) VALUES (1,'APP2026-001',1,5,1,'对第 60 分钟黄牌判罚有异议，申请复核',1,NOW(),'比赛结束','2026-03-07 15:50:00',DATE_ADD('2026-03-07 15:50:00', INTERVAL 48 HOUR),NULL,NOW());

INSERT IGNORE INTO `d27_attachment` (`id`,`file_no`,`biz_type`,`biz_id`,`file_name`,`file_url`,`upload_by`,`file_size`,`mime_type`) VALUES (1,'FILE2026-001',1,1,'比赛记录单.pdf','/upload/record_1.pdf',3,102400,'application/pdf'),(2,'FILE2026-002',2,1,'申诉证据.jpg','/upload/appeal_1.jpg',5,204800,'image/jpeg');

INSERT IGNORE INTO `d23_record_sheet` (`id`,`match_id`,`file_id`,`recorder_id`,`submit_time`,`check_status`,`home_captain_id`,`away_captain_id`,`locked`) VALUES (1,1,1,3,NOW(),1,1001,1021,1),(2,2,1,3,NOW(),0,1041,1061,0);

INSERT IGNORE INTO `d28_training_plan` (`id`,`team_id`,`coach_id`,`plan_week`,`plan_date`,`plan_content`,`publish_status`) VALUES (1,1,4,'2026-W11','2026-03-09','传接球与定位球专项训练',1),(2,1,4,'2026-W12','2026-03-16','对抗练习与体能恢复',1),(3,2,4,'2026-W11','2026-03-10','防守站位演练',0);

INSERT IGNORE INTO `d29_checkin` (`id`,`plan_id`,`user_id`,`checkin_time`,`location`,`checkin_status`) VALUES (1,1,1001,NOW(),'东区足球场',1),(2,1,1002,NOW(),'东区足球场',1),(3,2,1003,NOW(),'东区足球场',0);

INSERT IGNORE INTO `d30_leave` (`id`,`plan_id`,`user_id`,`leave_type`,`reason`,`approve_status`,`approver_id`) VALUES (1,1,1004,1,'感冒请假',1,4),(2,2,1005,2,'课程冲突',0,4);

INSERT IGNORE INTO `d31_attendance` (`id`,`team_id`,`user_id`,`month_no`,`attend_count`,`leave_count`,`attendance_rate`) VALUES (1,1,1001,'2026-03',10,1,90.91),(2,1,1002,'2026-03',11,0,100.00);

INSERT IGNORE INTO `d32_lineup` (`id`,`match_id`,`team_id`,`user_id`,`start_flag`,`position`,`lineup_status`) VALUES
(1,1,1,1001,1,'后卫',1),
(2,1,1,1002,1,'中场',1),
(3,1,1,1003,1,'前锋',1),
(4,1,1,1004,1,'守门员',1),
(5,1,1,1005,1,'后卫',1),
(6,1,1,1006,1,'中场',1),
(7,1,1,1007,1,'前锋',1),
(8,1,1,1008,1,'守门员',1),
(9,1,1,1009,1,'后卫',1),
(10,1,1,1010,1,'中场',1),
(11,1,1,1011,1,'前锋',1);

INSERT IGNORE INTO `d33_injury` (`id`,`user_id`,`team_id`,`injury_desc`,`occur_date`,`recover_status`) VALUES (1,1005,1,'踝关节轻度扭伤','2026-03-08',1),(2,1023,2,'肌肉拉伤','2026-03-12',0);

INSERT IGNORE INTO `d34_training_eval` (`id`,`user_id`,`coach_id`,`eval_period`,`tech_score`,`attitude_score`,`comment`) VALUES (1,1001,4,'2026-03',88,92,'进步明显'),(2,1002,4,'2026-03',85,90,'状态稳定');

INSERT IGNORE INTO `d35_review` (`id`,`match_id`,`team_id`,`coach_id`,`stat_data`,`review_text`) VALUES (1,1,1,4,'{"控球率":58,"射门":12}','中场控制较好，需加强定位球防守');

INSERT IGNORE INTO `d36_venue_apply` (`id`,`venue_id`,`team_id`,`applicant_id`,`apply_date`,`time_slot`,`approve_status`) VALUES (1,3,1,4,'2026-03-20','14:00-15:30',1),(2,4,2,4,'2026-03-21','16:00-17:30',0);

INSERT IGNORE INTO `d37_message` (`id`,`msg_no`,`sender_id`,`receiver_id`,`msg_type`,`title`,`content`,`read_status`,`send_time`) VALUES (1,'MSG2026-001',1,2,1,'名单报送提醒','请于本周五前完成参赛名单报送',0,NOW()),(2,'MSG2026-002',1,3,1,'执裁任务','您有新的执裁任务待确认',0,NOW()),(3,'MSG2026-003',4,5,2,'训练计划','本周训练计划已下发',1,NOW());

INSERT IGNORE INTO `d38_todo` (`id`,`todo_no`,`receiver_id`,`biz_type`,`biz_id`,`todo_status`,`due_time`) VALUES (1,'TODO2026-001',2,1,5,0,DATE_ADD(NOW(), INTERVAL 1 DAY)),(2,'TODO2026-002',1,2,6,0,DATE_ADD(NOW(), INTERVAL 2 DAY)),(3,'TODO2026-003',1,3,4,0,DATE_ADD(NOW(), INTERVAL 6 HOUR)),(4,'TODO2026-004',1,4,1,0,DATE_ADD(NOW(), INTERVAL 3 DAY)),(5,'TODO2026-005',3,5,1,0,DATE_ADD(NOW(), INTERVAL 1 DAY));

INSERT IGNORE INTO `d39_notice` (`id`,`notice_no`,`publisher_id`,`title`,`content`,`scope_type`,`publish_time`,`recall_flag`) VALUES (1,'NOT2026-001',1,'2026 春季联赛竞赛规程','本届联赛采用十一人制单循环赛制，胜3平1负0。',1,NOW(),0),(2,'NOT2026-002',1,'第一轮赛程公布','第一轮比赛将于 3 月 7 日开赛，请各队做好准备。',1,NOW(),0),(3,'NOT2026-003',1,'关于停赛规则的说明','黄牌累计2张停赛1场，按球员×赛事累计，不跨赛事。',1,NOW(),0);

INSERT IGNORE INTO `d26_discipline_report` (`id`,`report_no`,`reporter_id`,`team_id`,`incident_desc`,`handle_status`) VALUES (1,'DISC2026-001',2,1,'赛后核实对方球队存在冒名参赛嫌疑',0),(2,'DISC2026-002',4,2,'观众席出现不文明观赛行为',1);

INSERT IGNORE INTO `d40_statistics` (`id`,`stat_no`,`season_id`,`event_id`,`college_id`,`stat_dim`,`stat_value`,`stat_time`) VALUES (1,'STAT2026-001',1,1,1,1,12.00,NOW()),(2,'STAT2026-002',1,1,2,2,8.00,NOW()),(3,'STAT2026-003',1,1,3,3,75.00,NOW());

INSERT IGNORE INTO `d25_verdict` (`id`,`appeal_id`,`reviewer_id`,`verdict`,`verdict_type`,`changed`,`score_rollback_flag`,`suspension_waived_flag`) VALUES (1,1,1,'经调取记录单，原判罚依据充分，维持原判','维持',0,0,0);

-- 演示数据写入完成;

-- 第 4 场设为刚结束（1 小时前），用于演示 48 小时内的正常申诉
UPDATE d17_match_record SET match_end_time = DATE_SUB(NOW(), INTERVAL 1 HOUR) WHERE id = 4;
-- 已有申诉的申请人归到学生端测试账号（STU001），用于演示「同一事项只可申诉一次」
UPDATE d24_appeal SET applicant_id = 5 WHERE id = 1;

-- ============================================================
-- 菜单权限：严格按 32 张二层数据流图的五端父处理 P1—P28 分配
--   学校端 P1—P8 / 学院端 P9—P15 / 裁判端 P16—P18
--   教练端 P19—P22 / 学生端 P23—P28
-- 覆盖 schema.sql 的原始种子行，保证「不属于本端的菜单不出现」。
-- 公共菜单（待办首页 / 我的信息 / 赛事查询与榜单 / 数据看板 / 通知公告）
-- 由 AuthService.PUBLIC_MENUS 下发，不写进权限表。
-- ============================================================
DELETE FROM `d03_permission`;
INSERT IGNORE INTO `d03_permission` (`id`,`role_id`,`role_code`,`menu_code`,`api_path`,`perm_type`) VALUES
 (1, 1, 'SCHOOL',  'M01_AUTH',          '/api/m01/account',     1),
 (2, 1, 'SCHOOL',  'M02_BASE',          '/api/m02/base',        1),
 (3, 1, 'SCHOOL',  'M03_REGISTER',      '/api/m03/approve',     1),
 (4, 1, 'SCHOOL',  'M04_SCHEDULE',      '/api/m04/schedule',    1),
 (5, 1, 'SCHOOL',  'M06_SCORE',         '/api/m06/score',       1),
 (6, 1, 'SCHOOL',  'M07_DISCIPLINE',    '/api/m07/verdict',     1),
 (7, 1, 'SCHOOL',  'M13_VENUE_APPROVE', '/api/data/d36',        1),
 (8, 2, 'COLLEGE', 'M03_REGISTER',      '/api/m03/review',      1),
 (9, 2, 'COLLEGE', 'M14_COLLEGE_COORD', '/api/m09/college',     1),
 (10,3, 'REFEREE', 'M05_REFEREE',       '/api/m05/referee',     1),
 (11,4, 'COACH',   'M08_TRAINING',      '/api/m08/training',    1),
 (12,4, 'COACH',   'M03_REGISTER',      '/api/m03/apply',       1),
 (13,5, 'STUDENT', 'M07_DISCIPLINE',    '/api/m07/appeal',      1),
 (14,5, 'STUDENT', 'M15_STU_ATTEND',    '/api/m10/attend',      1),
 (16,2, 'COLLEGE', 'M06_SCORE',         '/api/m06/confirm',     1),
 (15,1, 'SCHOOL',  'M16_SYS_SUPPORT',   '/api/data/d27',        1),
 (17,1, 'SCHOOL',  'M18_REPORT',        '/api/query/report-data',1);
-- 学生端 P28 / 教练端 P22 各自的待办（待办首页按接收人隔离，避免别端事项出现在本端）
INSERT IGNORE INTO `d38_todo` (`id`,`todo_no`,`receiver_id`,`biz_type`,`biz_id`,`todo_status`,`due_time`) VALUES
 (6,'TODO2026-006',5,6,1,0,DATE_ADD(NOW(), INTERVAL 1 DAY)),
 (7,'TODO2026-007',4,7,1,0,DATE_ADD(NOW(), INTERVAL 2 DAY));
-- 学生端 P26：给测试账号 STU001(id=5) 补本人打卡 / 请假记录，避免「训练打卡与请假」页空表
-- CHECKIN-AUDIT
INSERT IGNORE INTO `d29_checkin` (`id`,`plan_id`,`user_id`,`checkin_time`,`location`,`checkin_status`) VALUES
 (4,1,5,NOW(),'东区足球场',1),
 (5,2,5,NOW(),'东区足球场',0);
INSERT IGNORE INTO `d30_leave` (`id`,`plan_id`,`user_id`,`leave_type`,`reason`,`approve_status`,`approver_id`) VALUES
 (3,1,5,1,'课程冲突，申请请假',0,4);

-- ====================================================================================
-- 演示账号补齐：10 个学院各 1 名「学院负责人」+ 学生球员账号补齐角色记录
-- 原因：原演示库只有一个学院端账号 COL000（org_id=1 信息学院），其余 9 个学院
--       没有管理员账号，无法验证「学院端只看本院」的数据隔离；另外 200 个 STU 学生账号
--       只在 d01_account 里落了账号，缺 d02_user_role，登录后 role_code 为空、菜单与权限全丢。
-- 密码统一 Football@2026（与 SCH001 同一个 BCrypt 哈希），全部用 INSERT IGNORE，可重复执行。
-- ====================================================================================
INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES
 (9101,'COL002','经管学院负责人','13800000011','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,2,1),
 (9102,'COL003','人文学院负责人','13800000012','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,3,1),
 (9103,'COL004','机电学院负责人','13800000013','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,4,1),
 (9104,'COL005','土建学院负责人','13800000014','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,5,1),
 (9105,'COL006','外语学院负责人','13800000015','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,6,1),
 (9106,'COL007','理学院负责人','13800000016','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,7,1),
 (9107,'COL008','法学院负责人','13800000017','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,8,1),
 (9108,'COL009','医学院负责人','13800000018','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,9,1),
 (9109,'COL010','工商学院负责人','13800000019','$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC',2,10,1);

INSERT IGNORE INTO `d02_user_role` (`id`,`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`) VALUES
 (9101,9101,2,'COLLEGE',2,2),
 (9102,9102,2,'COLLEGE',2,3),
 (9103,9103,2,'COLLEGE',2,4),
 (9104,9104,2,'COLLEGE',2,5),
 (9105,9105,2,'COLLEGE',2,6),
 (9106,9106,2,'COLLEGE',2,7),
 (9107,9107,2,'COLLEGE',2,8),
 (9108,9108,2,'COLLEGE',2,9),
 (9109,9109,2,'COLLEGE',2,10);

-- 给所有「学生球员」账号补本人维度的 STUDENT 角色；
-- 依赖唯一键 uk_d02_user_role(user_id,role_id,scope_type,scope_id)，已有角色行的账号会被 IGNORE 跳过
INSERT IGNORE INTO `d02_user_role` (`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`)
SELECT a.id, 5, 'STUDENT', 4, a.id FROM `d01_account` a WHERE a.default_role = 5;

-- ====================================================================================
-- 资格申请「所属学院」一致性修正（可重复执行，对已正确的记录无副作用）
-- 早期 8 条演示申请把 college_id 按 1..8 顺序写，但对应学生账号 org_id 全是 1（信息学院），
-- 于是「信息队球员02」被显示成「经济管理学院」，学院端按 college_id 过滤时还会串院。
-- 另把非法的 review_status=3 归一为 1（初审通过），否则列表会错误显示成「待审」。
-- 上面 8 行 INSERT 已直接写对；这段用于修正「已有库直接重跑本脚本」与历史残留数据。
-- ====================================================================================
UPDATE `d11_qualification` q JOIN `d01_account` a ON a.id = q.`user_id`
SET q.`college_id` = a.`org_id`
WHERE a.`org_id` IS NOT NULL AND (q.`college_id` IS NULL OR q.`college_id` <> a.`org_id`);

UPDATE `d11_qualification` SET `review_status` = 1 WHERE `review_status` = 3;

-- ====================================================================================
-- 两级赛事发布待办（可重复执行，幂等）
-- 学校发布赛事后：先给各学院管理员发「待转发」待办（biz_type=7）；
-- 学院管理员在首页点「转发给本院主教练」后才给主教练发报名待办（biz_type=8）。
-- 这里按「全体学院管理员」而非「赛季参赛队伍」下发，赛事 8/9 挂空赛季也能收到。
-- ====================================================================================
INSERT INTO `d38_todo` (`todo_no`, `receiver_id`, `biz_type`, `biz_id`, `todo_status`, `due_time`)
SELECT CONCAT('EVTD', e.id, '-', a.id), a.id, 7, e.id, 0, e.reg_deadline
FROM `d10_event` e
JOIN `d01_account` a ON a.default_role = 2 AND a.org_id > 0 AND a.account_status = 1
LEFT JOIN `d38_todo` t ON t.biz_type = 7 AND t.biz_id = e.id AND t.receiver_id = a.id
WHERE e.publish_status = 1 AND e.status = 1 AND t.id IS NULL;

INSERT INTO `d37_message` (`msg_no`, `sender_id`, `receiver_id`, `msg_type`, `biz_type`, `biz_id`, `title`, `content`, `read_status`, `send_time`)
SELECT CONCAT('EVTM', e.id, '-', a.id), 1, a.id, 1, 7, e.id,
       CONCAT('赛事待转发：', e.event_name),
       CONCAT('「', e.event_name, '」已由学校发布，请转发给本院主教练并组织报名。报名截止：',
              IFNULL(DATE_FORMAT(e.reg_deadline, '%Y-%m-%d %H:%i:%s'), '未设置')),
       0, NOW()
FROM `d10_event` e
JOIN `d01_account` a ON a.default_role = 2 AND a.org_id > 0 AND a.account_status = 1
LEFT JOIN `d37_message` m ON m.msg_no = CONCAT('EVTM', e.id, '-', a.id)
WHERE e.publish_status = 1 AND e.status = 1 AND m.id IS NULL;

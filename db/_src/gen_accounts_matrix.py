# -*- coding: utf-8 -*-
"""生成账号与权限矩阵重置脚本（幂等，可重复执行）。

目标矩阵：
  学校管理员 1
  学院管理员 11 = 1 名总学院管理员 + 10 名本院管理员
  裁判 15
  教练 20 = 10 个学院 × (主教练 + 副教练)
  学生 200 = 10 个学院 × 20
合计 247 个账号。

所有账号密码统一 Football@2026（BCrypt $2a$10$）。
本脚本只改账号/角色/裁判档案/教练归属，不动赛程、成绩、判罚等业务数据。
"""
from pathlib import Path

PWD = "$2a$10$GJAwT.NwGDhMivr498EBkemL4ujYDrsZyYAJIMG0Q0YwGGiWOU2yC"
OUT = Path(__file__).resolve().parent.parent / "migrations" / "V3__accounts_matrix_reset.sql"

COLLEGES = [
    (1, "信息学院", "王老师", "13800000101"),
    (2, "经济管理学院", "李老师", "13800000102"),
    (3, "人文与艺术学院", "张老师", "13800000103"),
    (4, "机电工程学院", "陈老师", "13800000104"),
    (5, "土木建筑工程学院", "刘老师", "13800000105"),
    (6, "外国语学院", "赵老师", "13800000106"),
    (7, "理学院", "周老师", "13800000107"),
    (8, "法学院", "吴老师", "13800000108"),
    (9, "医学院", "郑老师", "13800000109"),
    (10, "工商管理学院", "孙老师", "13800000110"),
]

# 每个学院的队伍：学院1 用 TEAM001(主) + TEAM010(副)；学院10 新建 TEAM011；其余用 TEAM00N
TEAM_OF = {1: (1, 10), 10: (33, 33)}
for c in range(2, 10):
    TEAM_OF[c] = (c, c)

# 现有本院管理员 20260011..20260019 对应学院 2..10；补 20260020 对应学院 1
ADMIN_NAMES = {
    1: "信息学院负责人", 2: "经管学院负责人", 3: "人文学院负责人",
    4: "机电学院负责人", 5: "土建学院负责人", 6: "外语学院负责人",
    7: "理学院负责人", 8: "法学院负责人", 9: "医学院负责人",
    10: "工商学院负责人",
}

lines = []
w = lines.append

w("-- ====================================================================================")
w("-- V3 账号与权限矩阵重置（幂等，可重复执行）")
w("-- 学校管理员 1 / 学院管理员 11（1 总管 + 10 本院）/ 裁判 15 / 教练 20（每院 2）/ 学生 200（每院 20）")
w("-- 合计 247 个账号，统一密码 Football@2026")
w("-- 生成脚本：db/_src/gen_accounts_matrix.py —— 改矩阵请改脚本后重跑，别手改本 SQL")
w("-- ====================================================================================")
w("SET NAMES utf8mb4;")
w(f"SET @PWD = '{PWD}';")
w("")

w("-- 0) 确保 10 个学院存在（学院名可按实际修改）")
w("INSERT IGNORE INTO `d04_college` (`id`,`college_no`,`college_name`,`contact_name`,`contact_phone`) VALUES")
for i, (cid, name, contact, phone) in enumerate(COLLEGES):
    suffix = ";" if i == len(COLLEGES) - 1 else ","
    w(f"({cid},'COL{cid:03d}','{name}','{contact}','{phone}'){suffix}")
w("")

w("-- 1) 学校管理员：保留 20260001")
w("UPDATE `d01_account` SET `user_name`='学校管理员', `org_id`=NULL, `account_status`=1 WHERE `account_no`='20260001';")
w("")

w("-- 2) 总学院管理员：20260002 的 org_id=0，前端不过滤学院，可查看全部 10 个学院")
w("UPDATE `d01_account` SET `user_name`='总学院管理员', `org_id`=0, `account_status`=1 WHERE `account_no`='20260002';")
w("UPDATE `d02_user_role` SET `scope_id`=0")
w(" WHERE `role_code`='COLLEGE' AND `user_id`=(SELECT id FROM (SELECT id FROM `d01_account` WHERE `account_no`='20260002') t);")
w("")

w("-- 3) 10 名本院管理员：20260011..20260019 已覆盖学院 2..10，补 20260020 覆盖学院 1")
w("INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES")
w(f"(9200,'20260020','{ADMIN_NAMES[1]}','13800000020',@PWD,2,1,1);")
w("INSERT IGNORE INTO `d02_user_role` (`id`,`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`) VALUES")
w("(9801,9200,2,'COLLEGE',2,1);")
w("-- 把本院管理员的数据范围强制对齐账号归属学院，避免串院")
w("UPDATE `d01_account` a JOIN `d02_user_role` r ON r.`user_id`=a.`id` AND r.`role_code`='COLLEGE'")
w("SET r.`scope_id`=a.`org_id`, r.`scope_type`=2")
w("WHERE a.`default_role`=2 AND a.`account_no`<>'20260002' AND a.`org_id` BETWEEN 1 AND 10;")
w("")

w("-- 4) 裁判 15 名：保留 20260003 + REF20260001..03，补 11 名")
w("INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES")
for i in range(11):
    n = i + 4
    aid = 9301 + i
    suffix = ";" if i == 10 else ","
    w(f"({aid},'REF2026{n:04d}','裁判员{n}','1370000{n:04d}',@PWD,3,NULL,1){suffix}")
w("INSERT IGNORE INTO `d07_referee` (`id`,`referee_no`,`user_id`,`referee_level`,`cert_no`) VALUES")
for i in range(11):
    n = i + 4
    aid = 9301 + i
    suffix = ";" if i == 10 else ","
    w(f"({n+1},'REF{n+1:03d}',{aid},'国家二级','CERT-2026-{n+1:03d}'){suffix}")
w("-- 关键：所有裁判账号都补 d02_user_role，否则登录后 role_code 为空，执裁任务页不可用")
w("INSERT IGNORE INTO `d02_user_role` (`id`,`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`)")
w("SELECT 9810 + `id`, `id`, 3, 'REFEREE', 4, `id` FROM `d01_account` WHERE `default_role`=3;")
w("")

w("-- 5) 教练 20 名：每院主教练 + 副教练；学院1 主教练沿用 20260004")
w("INSERT IGNORE INTO `d05_team` (`id`,`team_no`,`team_name`,`college_id`,`season_id`,`captain_id`,`coach_id`) VALUES")
w("(33,'TEAM011','工商学院足球队',10,1,NULL,NULL);")
w("")

coach_rows = []
coach_roles = []
rid = 9830
for c in range(1, 11):
    main_team, sub_team = TEAM_OF[c]
    short = ADMIN_NAMES[c].replace("负责人", "")
    for suffix, team in (("A", main_team), ("B", sub_team)):
        if c == 1 and suffix == "A":
            continue  # 学院1主教练沿用 20260004
        aid = 9401 + len(coach_rows)
        role = "主教练" if suffix == "A" else "副教练"
        coach_rows.append(
            f"({aid},'COA{c:02d}{suffix}','{short}{role}','1360000{c:02d}{suffix}',@PWD,4,{c},1)"
        )
        coach_roles.append(f"({rid},{aid},4,'COACH',3,{team})")
        rid += 1

w("INSERT IGNORE INTO `d01_account` (`id`,`account_no`,`user_name`,`phone`,`password_hash`,`default_role`,`org_id`,`account_status`) VALUES")
for i, row in enumerate(coach_rows):
    w(row + (";" if i == len(coach_rows) - 1 else ","))
w("INSERT IGNORE INTO `d02_user_role` (`id`,`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`) VALUES")
for i, row in enumerate(coach_roles):
    w(row + (";" if i == len(coach_roles) - 1 else ","))
w("-- 学院1主教练（账号 id=4）归属队伍保持 TEAM001")
w("UPDATE `d02_user_role` SET `role_code`='COACH', `scope_type`=3, `scope_id`=1")
w(" WHERE `user_id`=4 AND `role_code`='COACH';")
w("")

w("-- 6) 学生 200 名：每院 20 名")
w("-- 历史数据里 STU1181..STU1200（信息二队球员）归属学院1，导致学院1 有 40 人、学院10 只有 1 人。")
w("-- 把这 20 人整建制迁到学院10 并改名；多出来的 STU1020（无任何业务引用）删除，使总数精确为 200。")
w("UPDATE `d01_account` SET `org_id`=10 WHERE `account_no` BETWEEN 'STU1181' AND 'STU1200';")
for i in range(20):
    n = i + 1
    w(f"UPDATE `d01_account` SET `user_name`='工商队球员{n:02d}' WHERE `account_no`='STU{1180+n}';")
w("DELETE FROM `d02_user_role` WHERE `user_id`=1020;")
w("DELETE FROM `d01_account` WHERE `id`=1020 AND `account_no`='STU1020';")
w("-- 兜底：所有学生账号都必须有 STUDENT 角色行")
w("INSERT IGNORE INTO `d02_user_role` (`user_id`,`role_id`,`role_code`,`scope_type`,`scope_id`)")
w("SELECT a.`id`, 5, 'STUDENT', 4, a.`id` FROM `d01_account` a WHERE a.`default_role`=5;")
w("")

w("-- 6.5) 统一账号编号为「字母前缀 + 3 位序号」，看账号即可辨认角色与序号")
w("--   SCH001 学校管理员 / COL000 总学院管理员 / COL001-010 本院管理员（按学院）")
w("--   REF001-015 裁判 / COA001-020 教练（每院 2 名）/ STU001-200 学生（每院 20 名）")
renames = [(1, "SCH001"), (2, "COL000")]
for c in range(1, 11):
    renames.append((9200 if c == 1 else 9100 + (c - 1), f"COL{c:03d}"))
renames.append((3, "REF001"))
for i in range(3):
    renames.append((9001 + i, f"REF{i+2:03d}"))
for i in range(11):
    renames.append((9301 + i, f"REF{i+5:03d}"))
renames.append((4, "COA001"))
for i in range(19):
    renames.append((9401 + i, f"COA{i+2:03d}"))
renames.append((5, "STU001"))
for i in range(19):
    renames.append((1001 + i, f"STU{i+2:03d}"))
for i in range(180):
    renames.append((1021 + i, f"STU{i+21:03d}"))
for aid, no in renames:
    w(f"UPDATE `d01_account` SET `account_no`='{no}' WHERE `id`={aid};")
w("-- 裁判姓名统一为 裁判员01-15")
for n in range(1, 16):
    w(f"UPDATE `d01_account` SET `user_name`='裁判员{n:02d}' WHERE `account_no`='REF{n:03d}';")
w("")

w("-- 7) 权限表保持 17 行（含学校端报表中心 M18_REPORT），由 sample_data.sql 维护")
w("")

w("-- 8) 结果自检（正常应见：学校1 / 学院11 / 裁判15 / 教练20 / 学生200，合计247）")
w("SELECT `default_role`, COUNT(*) AS cnt FROM `d01_account` GROUP BY `default_role` ORDER BY `default_role`;")
w("SELECT COUNT(*) AS total_accounts FROM `d01_account`;")
w("SELECT COUNT(*) AS referees_with_profile FROM `d07_referee`;")

OUT.parent.mkdir(parents=True, exist_ok=True)
OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
print(f"generated: {OUT} ({len(lines)} lines)")

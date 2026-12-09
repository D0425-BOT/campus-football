# -*- coding: utf-8 -*-
"""
东大足球联赛管理系统 —— schema.sql 生成脚本

数据来源（唯一依据）：
  1. 《东大校园足球俱乐部联赛综合管理系统-概要设计》表 1-7 ~ 表 1-46（D1—D40 共 40 张表的字段定义）
  2. 《东大校园足球俱乐部联赛综合管理系统-业务规则基线说明（v2）》五条规则 + 三项边界确认

生成结果：../schema.sql
用法：python3 gen_schema.py
"""
import zipfile
import re
import io
import os
from xml.etree import ElementTree as ET

BASE = 'C:/Users/dongdawei/Desktop/专业实践最终版文档/最终文档（卢永江）/'
GY = BASE + '东大校园足球俱乐部联赛综合管理系统-概要设计.docx'
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'schema.sql')
OUT = os.path.normpath(OUT)

DB_NAME = 'campus_football'
W = 'http://schemas.openxmlformats.org/wordprocessingml/2006/main'


def q(t):
    return '{%s}%s' % (W, t)


def txt(el):
    return ''.join(t.text or '' for t in el.iter(q('t'))).strip()


# ---------------------------------------------------------------- 1. 解析概要设计
def parse_tables():
    src = zipfile.ZipFile(GY).read('word/document.xml').decode('utf-8')
    body = ET.fromstring(src.encode()).find(q('body'))
    seq = []
    for el in body:
        tag = el.tag.split('}')[-1]
        if tag == 'p':
            t = txt(el)
            if t:
                seq.append(('P', t))
        elif tag == 'tbl':
            rows = [[txt(tc) for tc in tr.findall(q('tc'))] for tr in el.findall(q('tr'))]
            seq.append(('T', rows))

    tables = {}
    for i, (k, v) in enumerate(seq):
        m = re.match(r'^表\s*1[-–]\s*(\d+)\s+(D\d+)\s+(.+)$', v) if k == 'P' else None
        if not m:
            continue
        num, d, cn = int(m.group(1)), m.group(2), m.group(3).strip()
        if not (7 <= num <= 46):
            continue
        for j in range(i + 1, min(i + 4, len(seq))):
            if seq[j][0] == 'T':
                rows = seq[j][1]
                cols = [r for r in rows[1:] if r and r[0] and r[0] != '字段名称']
                tables[int(re.search(r'\d+', d).group())] = {
                    'd': d, 'cn': cn, 'cols': cols, 'table_no': num,
                }
                break
    assert len(tables) == 40, '解析到 %d 张表，应为 40' % len(tables)
    return tables


TABLES = parse_tables()

# ---------------------------------------------------------------- 2. 表名映射
NAMES = {
    1: 'd01_account', 2: 'd02_user_role', 3: 'd03_permission', 4: 'd04_college',
    5: 'd05_team', 6: 'd06_venue', 7: 'd07_referee', 8: 'd08_season',
    9: 'd09_rule', 10: 'd10_event', 11: 'd11_qualification', 12: 'd12_registration',
    13: 'd13_roster', 14: 'd14_group', 15: 'd15_schedule', 16: 'd16_referee_assign',
    17: 'd17_match_record', 18: 'd18_match_event', 19: 'd19_foul_record',
    20: 'd20_suspension', 21: 'd21_score', 22: 'd22_publicity',
    23: 'd23_record_sheet', 24: 'd24_appeal', 25: 'd25_verdict',
    26: 'd26_discipline_report', 27: 'd27_attachment', 28: 'd28_training_plan',
    29: 'd29_checkin', 30: 'd30_leave', 31: 'd31_attendance', 32: 'd32_lineup',
    33: 'd33_injury', 34: 'd34_training_eval', 35: 'd35_review',
    36: 'd36_venue_apply', 37: 'd37_message', 38: 'd38_todo', 39: 'd39_notice',
    40: 'd40_statistics',
}

# ---------------------------------------------------------------- 3. 基线 v2 补充字段
# 说明：文档原有字段全部保留、不改名；下列字段为实现业务规则而追加。
EXTRA = {
    1: [
        "`account_status` TINYINT NOT NULL DEFAULT 1 COMMENT '【基线v2】账号状态 1正常 2注销 0冻结'",
        "`last_login_time` DATETIME NULL COMMENT '【补充】最后登录时间'",
        "`height_cm` DECIMAL(5,1) NULL COMMENT '【补充】身高(cm)，图1-4/1-42 个人档案'",
        "`weight_kg` DECIMAL(5,1) NULL COMMENT '【补充】体重(kg)，图1-4/1-42 个人档案'",
        "`play_position` VARCHAR(16) NULL COMMENT '【补充】场上位置，图1-4/1-42 个人档案'",
        "`sport_exp` VARCHAR(255) NULL COMMENT '【补充】运动经历，图1-4/1-42 个人档案'",
        "`emergency_contact` VARCHAR(64) NULL COMMENT '【补充】紧急联系人，图1-4 个人档案'",
        "`logout_time` DATETIME NULL COMMENT '【补充】注销时间（注销后历史数据保留，账号不可登录）'",
        "`logout_reason` VARCHAR(255) NULL COMMENT '【补充】注销原因'",
    ],
    2: [
        "`role_code` VARCHAR(32) NOT NULL DEFAULT '' COMMENT '【基线v2】角色编码 SCHOOL/COLLEGE/REFEREE/COACH/STUDENT'",
    ],
    3: [
        "`role_code` VARCHAR(32) NOT NULL DEFAULT '' COMMENT '【基线v2】角色编码，与 d02_user_role.role_code 对应'",
    ],
    6: [
        "`slot_minutes` INT NOT NULL DEFAULT 90 COMMENT '【补充】单个时段分钟数，编排约束按此时长计算'",
    ],
    10: [
        "`reg_deadline` DATETIME NULL COMMENT '【补充】报名截止时刻（含该时刻）；NULL=不限制，学校端在赛事配置中维护'",
    ],
    9: [
        "`red_suspend_rounds` TINYINT NOT NULL DEFAULT 1 COMMENT '【基线v2】红牌停赛场次，默认 1 场'",
        "`card_carry_scope` VARCHAR(16) NOT NULL DEFAULT 'EVENT' COMMENT '【基线v2】累计维度 EVENT=球员×赛事（不跨赛事，换赛事清零）'",
        "`roster_min` TINYINT NOT NULL DEFAULT 11 COMMENT '【基线v2】名单人数下限 11 人'",
        "`roster_max` TINYINT NOT NULL DEFAULT 20 COMMENT '【基线v2】名单人数上限 20 人'",
        "`appeal_hours` INT NOT NULL DEFAULT 48 COMMENT '【基线v2】申诉时限 48 小时'",
        "`publicity_hours` INT NOT NULL DEFAULT 48 COMMENT '【基线v2】公示期 48 小时'",
        "`min_match_interval_hours` INT NOT NULL DEFAULT 48 COMMENT '【基线v2】同队两场比赛最小间隔 48 小时'",
        "`referee_daily_limit` INT NULL DEFAULT NULL COMMENT '【基线v2】同日执裁场次上限；NULL=已取消上限，仅校验同日不连续执裁'",
        "`rule_version` VARCHAR(16) NOT NULL DEFAULT 'v2' COMMENT '【基线v2】规则版本号'",
        "`effective_from` DATETIME NULL COMMENT '【基线v2】规则生效时间；调整不追溯已公示比赛'",
    ],
    11: [
        "`school_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学校端复核 0待审 1通过 2退回（两级资格审核）'",
        "`school_review_by` BIGINT NULL COMMENT '【补充】复核人'",
        "`school_review_time` DATETIME NULL COMMENT '【补充】复核时间'",
        "`team_id` BIGINT NULL COMMENT '【补充】申报队伍，教练端按本队隔离'",
    ],
    12: [
        "`roster_count` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】名单人数，须落在 11–20 区间'",
        "`college_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学院初审状态 0待审 1通过 2退回'",
        "`school_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学校复核状态 0待审 1通过 2退回'",
        "`locked` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】名单锁定 1锁定（通过后不可改）'",
    ],
    13: [
        "`college_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学院初审状态'",
        "`school_review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】学校复核状态'",
        "`locked` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】名单锁定标记'",
        "`season_id` BIGINT NULL COMMENT '【补充】所属赛季，用于同一球员同赛季只代表一队校验'",
    ],
    15: [
        "`slot_start` DATETIME NULL COMMENT '【基线v2】时段开始，场地冲突唯一键依据'",
        "`slot_end` DATETIME NULL COMMENT '【基线v2】时段结束，场地区间重叠检查依据'",
        "`round_no` INT NULL COMMENT '【补充】轮次'",
        "`publish_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】发布状态 0未发布 1已发布；冲突未清零不允许置 1'",
        "`change_reason` VARCHAR(255) NULL COMMENT '【基线v2】发布后单场改期原因（留痕）'",
    ],
    16: [
        "`assign_time` DATETIME NULL COMMENT '【补充】指派时间'",
        "`confirm_deadline` DATETIME NULL COMMENT '【补充】确认截止（指派后 24 小时）'",
        "`change_apply_time` DATETIME NULL COMMENT '【补充】改派申请时间'",
    ],
    17: [
        "`match_end_time` DATETIME NULL COMMENT '【基线v2】比赛结束时刻；申诉 48 小时起算基准之一'",
        "`referee_sign` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】裁判签字确认'",
        "`home_captain_sign` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】主队队长签字确认'",
        "`away_captain_sign` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】客队队长签字确认'",
    ],
    19: [
        "`season_id` BIGINT NULL COMMENT '【基线v2】所属赛季；仅用于汇总展示，不参与累计与判定'",
        "`foul_minute` INT NULL COMMENT '【补充】判罚发生分钟'",
    ],
    20: [
        "`card_count` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】触发时累计牌数（判罚依据）'",
        "`source_match_ids` VARCHAR(255) NULL COMMENT '【基线v2】依据场次编号列表'",
        "`exec_match_id` BIGINT NULL COMMENT '【基线v2】实际执行的停赛场次'",
        "`waived` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】1=申诉改判后撤销停赛'",
    ],
    21: [
        "`status_version` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】乐观锁版本号；更新须带 status 与 version 条件'",
        "`confirm_time` DATETIME NULL COMMENT '【补充】成绩确认时间（双方学院均确认时写入）'",
        "`home_confirm_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】主队所属学院确认 0未确认 1已确认'",
        "`home_confirm_time` DATETIME NULL COMMENT '【补充】主队学院确认时间'",
        "`home_confirm_by` BIGINT NULL COMMENT '【补充】主队学院确认人账号id'",
        "`away_confirm_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】客队所属学院确认 0未确认 1已确认'",
        "`away_confirm_time` DATETIME NULL COMMENT '【补充】客队学院确认时间'",
        "`away_confirm_by` BIGINT NULL COMMENT '【补充】客队学院确认人账号id'",
        "`archive_time` DATETIME NULL COMMENT '【基线v2】归档冻结时间'",
    ],
    22: [
        "`publicity_start_time` DATETIME NULL COMMENT '【基线v2】公示开始时间'",
        "`publicity_end_time` DATETIME NULL COMMENT '【基线v2】公示结束时间（开始 +48 小时；裁定后重新计算）'",
        "`appeal_deadline_time` DATETIME NULL COMMENT '【基线v2】申诉截止：比赛结束或公示结束后 +48 小时'",
        "`pause_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】1=公示期内收到申诉，暂停公示'",
        "`appeal_count` INT NOT NULL DEFAULT 0 COMMENT '【基线v2】本批次申诉件数'",
        "`archive_time` DATETIME NULL COMMENT '【基线v2】期满无申诉自动归档时间'",
    ],
    23: [
        "`home_captain_id` BIGINT NULL COMMENT '【补充】主队队长'",
        "`away_captain_id` BIGINT NULL COMMENT '【补充】客队队长'",
        "`referee_sign_time` DATETIME NULL COMMENT '【补充】裁判签认时间'",
        "`home_sign_time` DATETIME NULL COMMENT '【补充】主队签认时间'",
        "`away_sign_time` DATETIME NULL COMMENT '【补充】客队签认时间'",
        "`locked` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】报送后锁定，不可再修改'",
    ],
    24: [
        "`submit_time` DATETIME NULL COMMENT '【基线v2】申诉提交时间'",
        "`base_type` VARCHAR(24) NULL COMMENT '【基线v2】起算基准 MATCH_END=比赛结束 / PUBLICITY_END=公示结束'",
        "`base_time` DATETIME NULL COMMENT '【基线v2】基准时刻；申诉须在基准时刻后 48 小时内提交'",
        "`deadline_time` DATETIME NULL COMMENT '【基线v2】申诉截止时刻 = base_time + 48 小时（应用层写入）'",
        "`evidence_file_id` BIGINT NULL COMMENT '【补充】证据附件'",
        "`accept_time` DATETIME NULL COMMENT '【补充】受理时间'",
    ],
    25: [
        "`verdict_type` VARCHAR(16) NULL COMMENT '【基线v2】裁定类型 维持 / 改判 / 撤销'",
        "`score_rollback_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】是否回写成绩'",
        "`suspension_waived_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【基线v2】改判后是否撤销停赛场次'",
    ],
    27: [
        "`file_size` BIGINT NULL COMMENT '【补充】文件字节数'",
        "`mime_type` VARCHAR(64) NULL COMMENT '【补充】文件类型'",
    ],
    37: [
        "`send_time` DATETIME NULL COMMENT '【补充】发送时间'",
        "`biz_type` TINYINT NULL COMMENT '【补充】业务类型：7待学院转发 8待教练报名'",
        "`biz_id` BIGINT NULL COMMENT '【补充】业务对象编号，赛事发布时为 event_id'",
    ],
    38: [
        "`finish_time` DATETIME NULL COMMENT '【补充】办结时间'",
    ],
    39: [
        "`recall_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】撤回标记'",
    ],
    26: [
        "`transfer_from_org` BIGINT NULL COMMENT '【补充】转出学院（跨院核查）'",
        "`transfer_to_org` BIGINT NULL COMMENT '【补充】接收学院（跨院核查）'",
        "`transfer_status` TINYINT NOT NULL DEFAULT 0 COMMENT '【补充】转交状态 0未转交 1待核查 2已核查'",
        "`transfer_time` DATETIME NULL COMMENT '【补充】转交时间'",
        "`transfer_reason` VARCHAR(255) NULL COMMENT '【补充】转交原因'",
        "`check_opinion` TEXT NULL COMMENT '【补充】接收学院核查意见'",
        "`check_time` DATETIME NULL COMMENT '【补充】核查完成时间'",
        "`handle_result` VARCHAR(255) NULL COMMENT '【补充】学校结案处理决定（警告/停赛/扣分/取消资格等）'",
        "`close_time` DATETIME NULL COMMENT '【补充】结案时间（handle_status=5）'",
        "`close_by` BIGINT NULL COMMENT '【补充】结案经办人账号'",
    ],
}

# ---------------------------------------------------------------- 4. 唯一约束
UNIQUE = {
    1: [('uk_d01_account_no', 'account_no')],
    2: [('uk_d02_user_role', 'user_id, role_id, scope_type, scope_id')],
    3: [('uk_d03_permission', 'role_id, menu_code, api_path')],
    4: [('uk_d04_college_no', 'college_no')],
    5: [('uk_d05_team_no', 'team_no')],
    6: [('uk_d06_venue_no', 'venue_no')],
    7: [('uk_d07_referee_no', 'referee_no'), ('uk_d07_referee_user', 'user_id')],
    8: [('uk_d08_season_no', 'season_no')],
    9: [('uk_d09_rule_no', 'season_id, rule_no, rule_version')],
    10: [('uk_d10_event_no', 'event_no')],
    11: [('uk_d11_apply_no', 'apply_no'), ('uk_d11_season_user', 'season_id, user_id')],
    12: [('uk_d12_reg_no', 'reg_no'), ('uk_d12_event_team', 'event_id, team_id')],
    13: [('uk_d13_roster_player', 'team_id, event_id, user_id'),
        ('uk_d13_roster_jersey', 'team_id, event_id, jersey_no')],
    14: [('uk_d14_event_team', 'event_id, team_id')],
    15: [('uk_d15_match_no', 'match_no'), ('uk_d15_venue_slot', 'venue_id, slot_start')],
    16: [('uk_d16_assign', 'match_id, referee_id, role_type')],
    17: [('uk_d17_match', 'match_id')],
    18: [],
    19: [],
    20: [('uk_d20_suspend', 'player_id, event_id, match_id, source_card')],
    21: [('uk_d21_match', 'match_id')],
    22: [('uk_d22_publish_no', 'publish_no')],
    23: [('uk_d23_match', 'match_id')],
    24: [('uk_d24_appeal_no', 'appeal_no'), ('uk_d24_once', 'match_id, applicant_id, appeal_type')],
    25: [('uk_d25_appeal', 'appeal_id')],
    26: [('uk_d26_report_no', 'report_no')],
    27: [('uk_d27_file_no', 'file_no')],
    28: [],
    29: [('uk_d29_checkin_once', 'plan_id, user_id')],
    30: [('uk_d30_leave_once', 'plan_id, user_id, leave_type')],
    31: [('uk_d31_attendance', 'team_id, user_id, month_no')],
    32: [('uk_d32_lineup', 'match_id, team_id, user_id')],
    33: [],
    34: [('uk_d34_eval', 'user_id, coach_id, eval_period')],
    35: [('uk_d35_review', 'match_id, team_id, coach_id')],
    36: [('uk_d36_apply', 'venue_id, apply_date, time_slot, team_id')],
    37: [('uk_d37_msg_no', 'msg_no')],
    38: [('uk_d38_todo_no', 'todo_no')],
    39: [('uk_d39_notice_no', 'notice_no')],
    40: [('uk_d40_stat_no', 'stat_no')],
}

# ---------------------------------------------------------------- 5. 普通索引
INDEX = {
    1: [('idx_d01_org', 'org_id'), ('idx_d01_role', 'default_role')],
    2: [('idx_d02_role_code', 'role_code')],
    3: [('idx_d03_role', 'role_id')],
    9: [('idx_d09_season', 'season_id')],
    15: [('idx_d15_time', 'match_time'), ('idx_d15_round', 'round_no')],
    18: [('idx_d18_match', 'match_id')],
    19: [('idx_d19_cumulate', 'player_id, event_id, card_type')],
    20: [('idx_d20_season', 'season_id, player_id')],
    21: [('idx_d21_status', 'score_status')],
    22: [('idx_d22_time', 'publicity_start_time')],
    24: [('idx_d24_deadline', 'deadline_time')],
    27: [('idx_d27_biz', 'biz_type, biz_id')],
    29: [('idx_d29_time', 'checkin_time')],
    37: [('idx_d37_receiver', 'receiver_id, read_status')],
    38: [('idx_d38_biz', 'biz_type, biz_id'), ('idx_d38_due', 'due_time')],
    39: [('idx_d39_time', 'publish_time')],
    40: [('idx_d40_dim', 'season_id, event_id, stat_dim')],
}

# ---------------------------------------------------------------- 6. 外键（列, 被引用的 D 编号）
FK = {
    2: [('user_id', 1)],
    5: [('college_id', 4), ('season_id', 8), ('captain_id', 1), ('coach_id', 1)],
    7: [('user_id', 1)],
    9: [('season_id', 8)],
    10: [('season_id', 8)],
    11: [('season_id', 8), ('user_id', 1), ('college_id', 4), ('school_review_by', 1)],
    12: [('season_id', 8), ('event_id', 10), ('team_id', 5)],
    13: [('team_id', 5), ('event_id', 10), ('user_id', 1), ('season_id', 8)],
    14: [('event_id', 10), ('team_id', 5)],
    15: [('season_id', 8), ('event_id', 10), ('home_team_id', 5),
        ('away_team_id', 5), ('venue_id', 6)],
    16: [('match_id', 15), ('referee_id', 7)],
    17: [('match_id', 15), ('confirm_by', 1)],
    18: [('match_id', 15), ('player_id', 1), ('team_id', 5)],
    19: [('match_id', 15), ('player_id', 1), ('event_id', 10),
        ('referee_id', 7), ('season_id', 8)],
    20: [('player_id', 1), ('event_id', 10), ('season_id', 8),
        ('match_id', 15), ('exec_match_id', 15)],
    21: [('match_id', 15), ('season_id', 8), ('event_id', 10)],
    22: [('season_id', 8), ('operator_id', 1)],
    23: [('match_id', 15), ('file_id', 27), ('recorder_id', 1),
        ('home_captain_id', 1), ('away_captain_id', 1)],
    24: [('match_id', 15), ('applicant_id', 1), ('evidence_file_id', 27)],
    25: [('appeal_id', 24), ('reviewer_id', 1)],
    26: [('reporter_id', 1), ('team_id', 5)],
    27: [('upload_by', 1)],
    28: [('team_id', 5), ('coach_id', 1)],
    29: [('plan_id', 28), ('user_id', 1)],
    30: [('plan_id', 28), ('user_id', 1), ('approver_id', 1)],
    31: [('team_id', 5), ('user_id', 1)],
    32: [('match_id', 15), ('team_id', 5), ('user_id', 1)],
    33: [('user_id', 1), ('team_id', 5)],
    34: [('user_id', 1), ('coach_id', 1)],
    35: [('match_id', 15), ('team_id', 5), ('coach_id', 1)],
    36: [('venue_id', 6), ('team_id', 5), ('applicant_id', 1)],
    37: [('sender_id', 1), ('receiver_id', 1)],
    38: [('receiver_id', 1)],
    39: [('publisher_id', 1)],
    40: [('season_id', 8), ('event_id', 10), ('college_id', 4)],
}

# ---------------------------------------------------------------- 7. CHECK 约束
CHECK = {
    9: [
        "CONSTRAINT chk_d09_card_limit CHECK (card_limit >= 1)",
        "CONSTRAINT chk_d09_roster_range CHECK (roster_min = 11 AND roster_max = 20)",
        "CONSTRAINT chk_d09_carry_scope CHECK (card_carry_scope = 'EVENT')",
        "CONSTRAINT chk_d09_referee_no_limit CHECK (referee_daily_limit IS NULL)",
        "CONSTRAINT chk_d09_hours CHECK (appeal_hours = 48 AND publicity_hours = 48 AND min_match_interval_hours = 48)",
    ],
    # 注意：MySQL 8.0 不允许 CHECK 引用带外键 referential action 的列（ERROR 3823），
    # 因此「主客队不得相同」改由 v_schedule_same_team 视图检查。
    21: ["CONSTRAINT chk_d21_score_status CHECK (score_status IN "
        "('待开赛','进行中','待确认','已确认','已公示','已归档'))"],
    24: ["CONSTRAINT chk_d24_deadline CHECK "
        "(deadline_time IS NULL OR base_time IS NULL OR deadline_time > base_time)"],
}

# ---------------------------------------------------------------- 8. 字段覆写
OVERRIDE = {
    ('21', 'score_status'): "`score_status` VARCHAR(32) NOT NULL DEFAULT '待开赛' "
        "COMMENT '【基线v2】成绩状态机：待开赛→进行中→待确认→已确认→已公示→已归档；"
        "逐级流转，更新须带 status 条件做乐观锁'",
    ('9', 'card_limit'): "`card_limit` TINYINT NOT NULL DEFAULT 2 COMMENT '黄牌累计停赛阈值，默认 2 张（基线v2）'",
    ('9', 'suspend_rounds'): "`suspend_rounds` TINYINT NOT NULL DEFAULT 1 COMMENT '黄牌累计触发后的停赛场次，默认 1 场（基线v2）'",
    ('2', 'scope_id'): "`scope_id` BIGINT NOT NULL DEFAULT 0 COMMENT '范围对象编号；0=不限范围（全校）'",
    ('19', 'event_id'): "`event_id` BIGINT NULL COMMENT '【基线v2】所属赛事：停赛累计判定的唯一维度（球员 × 赛事）'",
    ('20', 'event_id'): "`event_id` BIGINT NULL COMMENT '【基线v2】所属赛事：换赛事清零，不跨赛事累计'",
    ('20', 'season_id'): "`season_id` BIGINT NULL COMMENT '【基线v2】所属赛季：仅用于汇总展示，不参与累计与判定'",
}


def esc(s):
    return s.replace("'", "''").replace('\n', ' ').strip()


def render_col(row, d):
    name, typ, length, pk, desc = (list(row) + ['', '', '', '', ''])[:5]
    key = (str(d), name)
    if key in OVERRIDE:
        return OVERRIDE[key]
    if name == 'id':
        return "`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，自增'"
    if name == 'create_time':
        return "`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'"
    if name == 'update_time':
        return "`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP " \
               "ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动刷新）'"
    if typ == 'VARCHAR':
        t = 'VARCHAR(%s)' % (length or '32')
    elif typ == 'DECIMAL':
        t = 'DECIMAL%s' % (length if length.startswith('(') else '(12,2)')
    else:
        t = typ
    return "`%s` %s NULL COMMENT '%s'" % (name, t, esc(desc or name))


# ---------------------------------------------------------------- 9. 生成 DDL
def build_ddl():
    parts = []
    for d in range(1, 41):
        t = TABLES[d]
        # 列定义全部在前，索引/约束全部在后
        cols = [render_col(r, d) for r in t['cols']] + EXTRA.get(d, [])
        keys = ['PRIMARY KEY (`id`)']
        for cname, ccols in UNIQUE.get(d, []):
            keys.append('UNIQUE KEY `%s` (%s)' % (cname, ccols))
        for iname, icols in INDEX.get(d, []):
            keys.append('KEY `%s` (%s)' % (iname, icols))
        for c in CHECK.get(d, []):
            keys.append(c)
        for col, ref in FK.get(d, []):
            cname = 'fk_%s_%s' % (NAMES[d], col)
            keys.append('CONSTRAINT `%s` FOREIGN KEY (`%s`) REFERENCES `%s` (`id`) '
                        'ON DELETE RESTRICT ON UPDATE CASCADE' % (cname, col, NAMES[ref]))
        sql = ('-- %s %s（对应概要设计表 1-%d）\n'
               'CREATE TABLE IF NOT EXISTS `%s` (\n  %s\n) ENGINE=InnoDB '
               'DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT=\'%s %s\';'
               % (t['d'], t['cn'], t['table_no'], NAMES[d],
                  ',\n  '.join(cols + keys), t['d'], esc(t['cn'])))
        parts.append(sql)
    return parts


# ---------------------------------------------------------------- 10. 头部说明
HEADER = """-- =====================================================================================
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

CREATE DATABASE IF NOT EXISTS `%s` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `%s`;
""" % (DB_NAME, DB_NAME)


# ---------------------------------------------------------------- 11. 规则视图
VIEWS = r"""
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
"""


# ---------------------------------------------------------------- 12. 种子数据
SEED = r"""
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
INSERT IGNORE INTO `d10_event` (`id`, `event_no`, `season_id`, `event_name`, `event_type`, `status`, `reg_deadline`) VALUES
 (1, 'EVT2026A', 1, '2026 春季十一人制联赛', 1, 1, DATE_ADD(NOW(), INTERVAL 30 DAY)),
 (2, 'EVT2026B', 1, '2026 春季五人制杯赛', 2, 1, DATE_ADD(NOW(), INTERVAL 30 DAY));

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
"""


def main():
    ddl = build_ddl()
    groups = [
        ('一、五端账号与权限底座（D1—D3）', 1, 3),
        ('二、赛季与基础数据（D4—D10）', 4, 10),
        ('三、报名与名单（D11—D13）', 11, 13),
        ('四、赛程编排与执裁（D14—D18）', 14, 18),
        ('五、判罚、成绩、公示与申诉（D19—D27）', 19, 27),
        ('六、训练、阵容与评价（D28—D36）', 28, 36),
        ('七、消息、待办、公告与统计（D37—D40）', 37, 40),
    ]
    chunks = [HEADER]
    for title, a, b in groups:
        chunks.append('\n-- =====================================================================================\n'
                      '-- %s\n'
                      '-- =====================================================================================\n' % title)
        chunks.extend('\n' + ddl[d - 1] + '\n' for d in range(a, b + 1))
    chunks.append(VIEWS)
    chunks.append(SEED)
    sql = '\n'.join(chunks)
    with io.open(OUT, 'w', encoding='utf-8', newline='\n') as f:
        f.write(sql)
    print('OK ->', OUT)
    print('tables:', len(ddl), '| bytes:', os.path.getsize(OUT),
          '| lines:', sql.count('\n') + 1)


if __name__ == '__main__':
    main()

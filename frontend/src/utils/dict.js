/**
 * 码值字典与关联字段翻译。
 * CODE：按「表名.字段名」组织，码值 → 中文，用于表格显示与表单下拉。
 * REF：外键字段 → [目标表, 显示列]，用于把 season_id=1 显示成「2026 春季联赛」。
 * 与数据库、后端 Dict.java 的码值保持一致；新增码值只改这里。
 */

export const LABEL_COL = {
  d01_account: 'user_name',
  d04_college: 'college_name',
  d05_team: 'team_name',
  d06_venue: 'venue_name',
  d07_referee: 'referee_no',
  d08_season: 'season_name',
  d10_event: 'event_name',
  d15_schedule: 'match_no',
  d28_training_plan: 'plan_week'
}

/** 外键字段 → 目标表（role 表示只取该角色的账号，避免教练下拉里出现球员） */
export const REF = {
  user_id: 'd01_account',
  player_id: 'd01_account',
  coach_id: 'd01_account',
  captain_id: 'd01_account',
  sender_id: 'd01_account',
  receiver_id: 'd01_account',
  approver_id: 'd01_account',
  applicant_id: 'd01_account',
  org_id: 'd04_college',
  college_id: 'd04_college',
  team_id: 'd05_team',
  home_team_id: 'd05_team',
  away_team_id: 'd05_team',
  venue_id: 'd06_venue',
  referee_id: 'd07_referee',
  season_id: 'd08_season',
  event_id: 'd10_event',
  match_id: 'd15_schedule',
  plan_id: 'd28_training_plan'
}

/** 账号表按角色过滤：1 学校 2 学院 3 裁判 4 教练 5 学生 */
const ACCOUNT_ROLE = {
  coach_id: 4,
  player_id: 5,
  captain_id: 5,
  student_id: 5,
  applicant_id: 5
}

/** 精确到「表.字段」的账号角色映射，避免同一字段在不同表被一刀切过滤 */
const ACCOUNT_ROLE_BY_FIELD = {
  'd07_referee.user_id': 3,       // 裁判档案 → 只选裁判账号
  'd28_training_plan.coach_id': 4,
  'd13_roster.player_id': 5,
  'd13_roster.captain_id': 5,
  'd32_lineup.user_id': 5,       // 出场阵容只能选学生球员，不能出现管理员 / 裁判 / 教练
  'd11_qualification.user_id': 5,
  'd24_appeal.applicant_id': 5,
  'd02_user_role.user_id': null   // 角色授权表要能看到全部账号
}

/** 取某个外键字段该查哪张表、要不要按角色过滤 */
export function refOf(table, prop) {
  const target = REF[prop]
  if (!target) return null
  let role = null
  if (target === 'd01_account') {
    const key = table + '.' + prop
    if (Object.prototype.hasOwnProperty.call(ACCOUNT_ROLE_BY_FIELD, key))
      role = ACCOUNT_ROLE_BY_FIELD[key]
    else
      role = ACCOUNT_ROLE[prop] ?? null
  }
  return { table: target, role }
}

export const CODE = {
  // 账号与权限
  'd01_account.default_role': { 1: '学校端', 2: '学院端', 3: '裁判端', 4: '教练端', 5: '学生端' },
  'd01_account.account_status': { 1: '正常', 0: '冻结', 2: '已注销' },
  'd02_user_role.scope_type': { 1: '全校', 2: '本院', 3: '本队', 4: '本人' },
  'd03_permission.perm_type': { 1: '菜单', 2: '按钮', 3: '接口' },

  // 赛季与赛事
  'd06_venue.venue_type': { 1: '足球场', 2: '训练场' },
  'd06_venue.status': { 1: '可用', 0: '停用' },
  'd08_season.status': { 1: '进行中', 2: '已结束', 3: '已归档' },
  'd10_event.event_type': { 1: '十一人制', 2: '五人制' },
  'd10_event.status': { 1: '正常', 0: '停用' },

  // 资格与报名
  'd11_qualification.physical_ok': { 1: '合格', 0: '不合格' },
  'd11_qualification.insurance_ok': { 1: '有效', 0: '过期' },
  'd11_qualification.review_status': { 0: '待初审', 1: '初审通过', 2: '初审退回', 3: '待复核' },
  'd11_qualification.school_review_status': { 0: '待复核', 1: '复核通过', 2: '复核退回' },
  'd12_registration.college_review_status': { 0: '待审', 1: '通过', 2: '退回' },
  'd12_registration.school_review_status': { 0: '待审', 1: '通过', 2: '退回' },
  'd12_registration.approve_status': { 0: '待审', 1: '通过', 2: '退回' },
  'd13_roster.list_status': { 0: '草稿', 1: '已报送', 2: '已审批' },
  'd13_roster.college_review_status': { 0: '待审', 1: '通过', 2: '退回' },
  'd13_roster.school_review_status': { 0: '待审', 1: '通过', 2: '退回' },

  // 赛程与比赛
  'd15_schedule.match_status': { 1: '待开赛', 2: '进行中', 3: '待确认', 4: '已确认', 5: '已公示', 6: '已归档' },
  'd15_schedule.publish_status': { 1: '已发布', 0: '未发布' },
  // 与后端 ScheduleService.statusText / 裁判端 RefTask 对齐：0 待确认、1 已确认、2 申请变更
  'd16_referee_assign.assign_status': { 0: '待确认', 1: '已确认', 2: '申请变更' },
  'd16_referee_assign.role_type': { 1: '主裁', 2: '助理裁判', 3: '第四官员' },
  'd17_match_record.record_status': { 1: '草稿', 2: '已报送', 3: '已签认' },
  'd18_match_event.event_type': { 1: '进球', 2: '点球', 3: '乌龙球', 4: '助攻', 5: '换人', 6: '补时', 7: '异常' },
  'd19_foul_record.card_type': { 1: '黄牌', 2: '红牌' },
  'd20_suspension.exec_status': { 0: '未执行', 1: '已执行', 2: '执行中', 3: '已豁免' },
  'd22_publicity.pause_flag': { 0: '正常', 1: '因申诉暂停' },
  'd23_record_sheet.check_status': { 0: '待核对', 1: '已核对' },

  // 纪律与申诉
  'd24_appeal.appeal_type': { 1: '判罚申诉', 2: '成绩申诉', 3: '资格申诉' },
  'd24_appeal.appeal_status': { 0: '待受理', 1: '已受理', 2: '已裁定', 3: '已驳回' },
  'd26_discipline_report.handle_status': { 0: '待处理', 1: '已处理' },
  'd27_attachment.biz_type': { 1: '资格材料', 2: '申诉证据', 3: '判罚凭证', 4: '训练资料', 5: '赛况', 6: '成绩单', 7: '其他' },

  // 训练与阵容
  'd28_training_plan.publish_status': { 0: '草稿', 1: '已下发' },
  'd29_checkin.checkin_status': { 0: '未打卡', 1: '正常打卡' },
  'd30_leave.leave_type': { 1: '事假', 2: '病假' },
  'd30_leave.approve_status': { 0: '待审', 1: '通过', 2: '驳回' },
  'd32_lineup.lineup_status': { 1: '已提交', 2: '已确认' },
  'd32_lineup.start_flag': { 1: '首发', 0: '替补' },
  'd33_injury.recover_status': { 0: '康复中', 1: '已康复' },
  'd36_venue_apply.approve_status': { 0: '待审', 1: '通过', 2: '驳回' },

  // 消息与统计
  'd37_message.msg_type': { 1: '系统通知', 2: '训练通知', 3: '成绩回退', 4: '异常上报', 5: '审核结果' },
  'd37_message.read_status': { 0: '未读', 1: '已读' },
  // 成绩六态（d21_score.score_status 存中文，这里做兜底映射以便表格显示一致）
  'd21_score.score_status': { 待开赛: '待开赛', 进行中: '进行中', 待确认: '待确认', 已确认: '已确认', 已公示: '已公示', 已归档: '已归档' },
  'd38_todo.todo_status': { 0: '待办', 1: '已办结' },
  'd38_todo.biz_type': { 1: '资格初审', 2: '学校复核', 3: '名单审批', 4: '申诉裁定', 5: '成绩确认', 6: '场地审批', 7: '赛事待转发', 8: '赛事报名' },
  'd39_notice.scope_type': { 1: '全校', 2: '本院', 3: '本队' },
  'd40_statistics.stat_dim': { 1: '积分', 2: '进球', 3: '黄牌', 4: '红牌', 5: '出勤' }
}

/** 0/1 标志位：没有单独配置时按「是/否」显示 */
export const FLAGS = [
  'locked', 'waived', 'changed', 'home_captain_sign', 'away_captain_sign', 'referee_sign',
  'recall_flag', 'score_rollback_flag', 'suspension_waived_flag'
]

export function dictOf(table, prop) {
  return CODE[table + '.' + prop]
}

/** 关联数据缓存的键：同一张表不同角色要分开缓存（教练和学生都来自账号表） */
export function refKey(table, prop) {
  const r = refOf(table, prop)
  return r ? r.table + '|' + (r.role ?? '') : null
}

/** 列显示文案：码值 → 中文；关联字段 → 名称；标志位 → 是/否 */
export function display(table, prop, value, refNames) {
  if (value === null || value === undefined || value === '') return ''
  const d = dictOf(table, prop)
  if (d) return d[value] ?? value
  if (REF[prop]) {
    const m = (refNames && refNames[refKey(table, prop)]) || {}
    return m[value] ?? ('#' + value)
  }
  if (FLAGS.includes(prop)) return Number(value) === 1 ? '是' : '否'
  return value
}

/** 生成下拉选项：码值字段与关联字段都可以选，避免用户手填数字 */
export function optionsOf(table, prop, refNames) {
  const d = dictOf(table, prop)
  if (d) return Object.entries(d).map(([k, label]) => ({ value: Number(k), label }))
  if (REF[prop]) {
    const m = (refNames && refNames[refKey(table, prop)]) || {}
    return Object.keys(m).map(k => ({ value: Number(k), label: m[k] }))
  }
  return null
}

/**
 * 五端职责权限矩阵（与后端 com.campus.football.util.Perm 保持同一套语义）。
 *
 * 前端只负责「不显示不属于本端的操作」，后端才是最终兜底；
 * 藏了按钮不代表接口能调，两端矩阵必须一致。
 */
const ROLE_NAMES = {
  SCHOOL: '学校端', COLLEGE: '学院端', REFEREE: '裁判端',
  COACH: '教练端', STUDENT: '学生端'
}

/** 操作 -> [操作名称, 归属端] */
export const ACTIONS = {
  'qual.apply':         ['主教练代球员提交资格申请', 'COACH'],
  'qual.collegeReview': ['学院资格初审',     'COLLEGE'],
  'qual.schoolReview':  ['学校资格复核',     'SCHOOL'],
  'roster.add':         ['主教练添加名单球员', 'COACH'],
  'reg.submit':         ['主教练报送参赛名单', 'COACH'],
  'reg.approve':        ['参赛名单审批',     'SCHOOL'],
  'event.publish':      ['发布赛事开放报名', 'SCHOOL'],
  'event.forward':      ['学院转发赛事报名给本院主教练', 'COLLEGE'],
  'sch.validate':       ['编排三约束校验',   'SCHOOL'],
  'sch.draw':           ['抽签编排',         'SCHOOL'],
  'sch.publish':        ['发布赛程',         'SCHOOL'],
  'sch.assign':         ['裁判指派',         'SCHOOL'],
  'score.record':       ['赛况比分录入',     'REFEREE'],
  'score.confirm':      ['学院成绩核对确认', 'COLLEGE'],
  'score.transition':   ['成绩状态流转',     'SCHOOL'],
  'score.publicity':    ['成绩公示发布',     'SCHOOL'],
  'score.rollback':     ['成绩回退撤销公示', 'SCHOOL'],
  'disc.card':          ['红黄牌判罚录入',   'REFEREE'],
  'disc.appeal':        ['提交申诉',         'STUDENT'],
  'disc.verdict':       ['申诉受理裁定',     'SCHOOL'],
  'ref.task':           ['执裁任务确认与变更', 'REFEREE'],
  'ref.precheck':       ['赛前名单与停赛核对', 'REFEREE'],
  'ref.event':          ['比赛事件录入',     'REFEREE'],
  'ref.abnormal':       ['异常事件上报',     'REFEREE'],
  'ref.recordsheet':    ['记录单生成签报送', 'REFEREE'],
  'leave.approve':      ['学生请假审批',     'COACH'],
  'att.recalc':         ['训练出勤汇总',     'COACH'],
  'lineup.submit':      ['出场阵容提交与撤回', 'COACH'],
  'abnormal.verdict':   ['异常中止比赛裁定', 'SCHOOL'],
  'account.logout':     ['账号注销（保留历史数据）', 'SCHOOL'],
  'disc.transfer':      ['违纪案件跨院转交', 'SCHOOL'],
  'disc.check':         ['违纪案件跨院核查', 'COLLEGE'],
  'score.modify':       ['比分修改',         'REFEREE']
}

/** 直接读 localStorage，路由守卫里也能用（不依赖 Pinia 初始化顺序） */
export function role() {
  try {
    return JSON.parse(localStorage.getItem('cf_user') || 'null')?.role_code || ''
  } catch (e) {
    return ''
  }
}

export function roleName(r = role()) {
  return ROLE_NAMES[r] || '未知角色'
}

export function is(...roles) {
  return roles.includes(role())
}

/** 本端能否执行某操作 */
export function can(action) {
  const rule = ACTIONS[action]
  return !!rule && rule[1] === role()
}

/** 某操作归属哪个端（用于只读提示文案） */
export function ownerOf(action) {
  const rule = ACTIONS[action]
  return rule ? roleName(rule[1]) : '对应业务端'
}

// ---------- 通用增删改查的表级权限（与后端 Perm.TABLE_ROLES 完全一致） ----------
// 依据 32 张二层 DFD 的五端父处理：P2 学校基础数据、P6 学校场地审批、
// P9 学院队伍建档、P13 学院场地申请/出勤汇总、P14 学院违纪上报、
// P19/P21 教练阵容与训练、P26 学生打卡请假。
export const TABLE_ROLES = {
  d01_account: ['SCHOOL'], d02_user_role: ['SCHOOL'], d03_permission: ['SCHOOL'],
  d04_college: ['SCHOOL'], d06_venue: ['SCHOOL'], d07_referee: ['SCHOOL'],
  d08_season: ['SCHOOL'], d09_rule: ['SCHOOL'], d10_event: ['SCHOOL'],
  d27_attachment: ['SCHOOL'], d37_message: ['SCHOOL'], d38_todo: ['SCHOOL'],
  d39_notice: ['SCHOOL'], d40_statistics: ['SCHOOL'],
  d05_team: ['SCHOOL', 'COLLEGE'],
  d26_discipline_report: ['COLLEGE', 'SCHOOL'],
  d36_venue_apply: ['COLLEGE', 'SCHOOL'],
  d29_checkin: ['STUDENT'],
  d31_attendance: ['COLLEGE'],
  d28_training_plan: ['COACH'], d32_lineup: ['COACH'], d33_injury: ['COACH'],
  d34_training_eval: ['COACH'], d35_review: ['COACH']
}

export function canWriteTable(table) {
  return (TABLE_ROLES[table] || []).includes(role())
}

/** 仅学校端可读的敏感表，与后端 Perm.SCHOOL_ONLY_READ 一致 */
/** d37_message / d38_todo 含 receiver_id，各端走消息中心与待办首页按接收人隔离查看，通用表格只给学校端 */
const SCHOOL_ONLY_READ = ['d01_account','d02_user_role','d03_permission','d09_rule','d40_statistics','d24_appeal','d25_verdict','d37_message','d38_todo']
export function canReadTable(table) {
  return !(SCHOOL_ONLY_READ.includes(table)) || role() === 'SCHOOL'
}

export function tableOwner(table) {
  const r = TABLE_ROLES[table]
  return r && r.length ? r.map(roleName).join(' / ') : '业务流程接口'
}

/** 本端职责清单：与「业务流程与系统功能对照表.html」同源（二层 DFD 父处理 + 业务流程图号） */
export const ROLE_DUTIES = {
  SCHOOL: [
    ['P1 / P2', '1-1~1-11', '账号权限、赛季规程与基础数据维护', '账号与权限 / 赛季与基础数据'],
    ['P3', '1-12', '学校资格复核、参赛名单审批与锁定', '报名与资格审核'],
    ['P4', '1-13、1-14', '三约束校验、抽签编排、发布赛程、裁判指派', '编排与赛程发布'],
    ['P5', '1-15、1-20', '成绩六态逐级流转、公示发布与归档', '成绩审核与公示'],
    ['P6', '1-24', '训练场地申请审批', '训练场地审批'],
    ['P7', '1-16、1-17', '纪律案件复核与申诉裁定', '纪律停赛与申诉'],
    ['P8', '1-18、1-53', '公告发布、数据看板与报表导出', '通知公告 / 数据看板']
  ],
  COLLEGE: [
    ['P9', '1-22', '本院队伍建档与备案', '学院协同办理'],
    ['P10', '1-23、1-25', '参赛资格初审、名单汇总报送与添加球员', '报名与资格审核'],
    ['P11 / P12', '1-44、1-26', '赛程查询、赛况材料与成绩核对（不改数据）', '赛事查询 / 学院协同办理'],
    ['P13', '1-24、1-37', '训练场地申请与出勤汇总', '学院协同办理'],
    ['P14', '1-27、1-28', '违纪上报与申诉预审', '学院协同办理'],
    ['P15', '1-48、1-49', '本端消息待办与查询回执', '待办首页']
  ],
  REFEREE: [
    ['P16', '1-29', '执裁任务接收与赛前信息核对', '执裁与赛况录入'],
    ['P17', '1-30~1-35', '赛况比分录入、红黄牌判罚报送', '执裁与赛况录入'],
    ['P18', '1-34', '执裁档案与统计查看', '赛事查询与榜单']
  ],
  COACH: [
    ['P19', '1-38', '出场阵容提交与赛程查看', '训练与阵容'],
    ['P20', '1-39、1-40', '本队成绩与停赛信息查询', '赛事查询与榜单'],
    ['P21', '1-36、1-37、1-41', '训练计划、出勤、伤病、评价与复盘', '训练与阵容'],
    ['P22', '1-47', '本端待办与赛程停赛提醒', '待办首页']
  ],
  STUDENT: [
    ['P23', '1-42', '参赛资格申请', '报名与资格审核'],
    ['P24 / P25', '1-44、1-45', '赛程、成绩公示与个人数据查询', '赛事查询与榜单'],
    ['P26', '1-43、1-61', '训练打卡与请假申请', '训练打卡与请假'],
    ['P27', '1-46、1-60', '申诉提交与证据（48 小时、同一事项一次）', '纪律停赛与申诉'],
    ['P28', '1-47~1-49', '本人待办与通知提醒', '待办首页']
  ]
}
export function myDuties() {
  return (ROLE_DUTIES[role()] || []).map(([p, fig, name, menu]) => ({ p, fig, name, menu }))
}

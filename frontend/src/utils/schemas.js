export const TABLE_SCHEMAS = {
  d01_account: {
    title: '账号与权限管理', desc: '统一开通五端账号、分配角色与数据范围，越权访问会被拒绝。',
    columns: [
      { prop:'id', label:'ID', width:80 }, { prop:'account_no', label:'账号', width:130 },
      { prop:'user_name', label:'姓名', width:130 }, { prop:'phone', label:'手机号', width:140 },
      { prop:'default_role', label:'角色', width:100, map: v => ({1:'学校',2:'学院',3:'裁判',4:'教练',5:'学生'})[v] || v, tag: () => 'info' },
      { prop:'account_status', label:'状态', width:100, map: v => ({1:'正常',0:'冻结',2:'已注销'})[v] ?? v, tag: v => v === 1 ? 'success' : v === 2 ? 'info' : 'danger' },
      { prop:'logout_time', label:'注销时间', width:160 }
    ],
    fields: [
      { prop:'account_no', label:'账号', required:true }, { prop:'user_name', label:'姓名', required:true },
      { prop:'phone', label:'手机号' }, { prop:'password', label:'密码', type:'password', required:'create', placeholder:'新增必填，8-32 位且含字母和数字；编辑留空表示不修改' },
      { prop:'default_role', label:'角色', type:'number', default:5 }, { prop:'org_id', label:'所属学院', type:'number' },
      { prop:'account_status', label:'状态', type:'number', default:1 }
    ]
  },
  d04_college: {
    title: '学院维护', desc: '一个学院在同一组别下只允许一支队伍。',
    columns: [ {prop:'id',label:'ID',width:80},{prop:'college_no',label:'学院编号',width:130},
      {prop:'college_name',label:'学院名称'},{prop:'contact_name',label:'联系人',width:120},{prop:'contact_phone',label:'联系电话',width:150} ],
    fields: [ {prop:'college_no',label:'学院编号',required:true},{prop:'college_name',label:'学院名称',required:true},
      {prop:'contact_name',label:'联系人'},{prop:'contact_phone',label:'联系电话'} ]
  },
  d05_team: {
    title: '队伍建档', desc: '维护队伍名称、组别、教练与主场场地。',
    columns: [ {prop:'id',label:'ID',width:80},{prop:'team_no',label:'队伍编号',width:130},{prop:'team_name',label:'队伍名称'},
      {prop:'college_id',label:'所属学院',width:100},{prop:'season_id',label:'赛季',width:100},{prop:'coach_id',label:'主教练',width:100} ],
    fields: [ {prop:'team_no',label:'队伍编号',required:true},{prop:'team_name',label:'队伍名称',required:true},
      {prop:'college_id',label:'所属学院',type:'number',default:1},{prop:'season_id',label:'赛季',type:'number',default:1},
      {prop:'coach_id',label:'主教练',type:'number'} ]
  },
  d06_venue: {
    title: '场地维护', desc: '同一场地同一时段只排一场比赛。',
    columns: [ {prop:'id',label:'ID',width:80},{prop:'venue_no',label:'场地编号',width:130},{prop:'venue_name',label:'场地名称'},
      {prop:'venue_type',label:'类型',width:100},{prop:'open_slots',label:'开放时段'},{prop:'slot_minutes',label:'时段(分)',width:100},
      {prop:'status',label:'状态',width:100,map:v=>v===1?'可用':'停用',tag:v=>v===1?'success':'info'} ],
    fields: [ {prop:'venue_no',label:'场地编号',required:true},{prop:'venue_name',label:'场地名称',required:true},
      {prop:'venue_type',label:'类型',type:'number',default:1},{prop:'open_slots',label:'开放时段',default:'08:00-12:00,14:00-18:00'},
      {prop:'slot_minutes',label:'时段(分)',type:'number',default:90},{prop:'status',label:'状态',type:'number',default:1} ]
  },
  d07_referee: {
    title: '裁判档案', desc: '校验等级、可用时段与回避关系；同日不连续执裁两场（不设场次上限）。',
    columns: [ {prop:'id',label:'ID',width:80},{prop:'referee_no',label:'裁判编号',width:130},{prop:'user_id',label:'关联账号',width:100},
      {prop:'referee_level',label:'等级',width:120},{prop:'cert_no',label:'证书编号',width:160} ],
    fields: [ {prop:'referee_no',label:'裁判编号',required:true},{prop:'user_id',label:'关联账号',type:'number',default:3},
      {prop:'referee_level',label:'等级',default:'国家二级'},{prop:'cert_no',label:'证书编号'} ]
  },
  d08_season: {
    title: '赛季管理', desc: '创建赛季并推进筹备、报名、编排、比赛、公示、归档六个阶段。',
    columns: [ {prop:'id',label:'ID',width:80},{prop:'season_no',label:'赛季编号',width:130},{prop:'season_name',label:'赛季名称'},
      {prop:'start_date',label:'开始日期',width:130},{prop:'end_date',label:'结束日期',width:130},
      {prop:'phase',label:'阶段',width:100},{prop:'status',label:'状态',width:90} ],
    fields: [ {prop:'season_no',label:'赛季编号',required:true},{prop:'season_name',label:'赛季名称',required:true},
      {prop:'start_date',label:'开始日期',type:'date'},{prop:'end_date',label:'结束日期',type:'date'},
      {prop:'phase',label:'阶段',default:'筹备'},{prop:'status',label:'状态',type:'number',default:1} ]
  },
  d10_event: {
    title: '赛事与赛制配置', desc: '十一人制 / 五人制，单循环或分组循环加淘汰，积分规则胜3平1负0。报名截止留空表示不限制。',
    columns: [ {prop:'id',label:'ID',width:80},{prop:'event_no',label:'赛事编号',width:140},{prop:'event_name',label:'赛事名称'},
      {prop:'season_id',label:'赛季',width:100},      {prop:'event_type',label:'赛制',width:100,map:v=>v===1?'十一人制':'五人制'},
      {prop:'status',label:'状态',width:90},
      {prop:'publish_status',label:'报名发布',width:100,map:v=>v===1?'已发布':'草稿',tag:v=>v===1?'success':'info'},
      {prop:'reg_deadline',label:'报名截止',width:180} ],
    fields: [ {prop:'event_no',label:'赛事编号',required:true},{prop:'event_name',label:'赛事名称',required:true},
      {prop:'season_id',label:'赛季',type:'number',default:1},{prop:'event_type',label:'赛制',type:'number',default:1},
      {prop:'status',label:'状态',type:'number',default:1},
      {prop:'reg_deadline',label:'报名截止',type:'datetime'} ]
  },
  d09_rule: {
    title: '业务规则', desc: '这里集中维护比赛与名单的各项规则参数。',
    columns: [ {prop:'id',label:'ID',width:70},{prop:'rule_no',label:'规则编号',width:140},{prop:'card_limit',label:'黄牌上限',width:100},
      {prop:'suspend_rounds',label:'停赛场次',width:100},{prop:'card_carry_scope',label:'累计维度',width:100},
      {prop:'roster_min',label:'名单下限',width:100},{prop:'roster_max',label:'名单上限',width:100},
      {prop:'appeal_hours',label:'申诉(h)',width:100},{prop:'publicity_hours',label:'公示(h)',width:100},
      {prop:'min_match_interval_hours',label:'间隔(h)',width:100},{prop:'rule_version',label:'版本',width:80} ],
    fields: [ {prop:'season_id',label:'赛季',type:'number',default:1},{prop:'rule_no',label:'规则编号',required:true},
      {prop:'rule_text',label:'规则说明',type:'textarea'},{prop:'card_limit',label:'黄牌上限',type:'number',default:2},
      {prop:'suspend_rounds',label:'停赛场次',type:'number',default:1},{prop:'red_suspend_rounds',label:'红牌停赛',type:'number',default:1},
      {prop:'card_carry_scope',label:'累计维度',default:'EVENT'},{prop:'roster_min',label:'名单下限',type:'number',default:11},
      {prop:'roster_max',label:'名单上限',type:'number',default:20},{prop:'appeal_hours',label:'申诉(h)',type:'number',default:48},
      {prop:'publicity_hours',label:'公示(h)',type:'number',default:48},{prop:'min_match_interval_hours',label:'间隔(h)',type:'number',default:48},
      {prop:'rule_version',label:'版本',default:'v2'} ]
  },
  d28_training_plan: {
    title: '训练计划', desc: '按周设定日期、时段、场地、训练主题与负荷等级，关联已审批的场地申请后下发全队。',
    columns: [ {prop:'id',label:'ID',width:70},{prop:'team_id',label:'队伍',width:100},{prop:'coach_id',label:'主教练',width:100},
      {prop:'plan_week',label:'周次',width:120},{prop:'plan_date',label:'日期',width:130},{prop:'plan_content',label:'训练内容'},
      {prop:'publish_status',label:'下发',width:90,map:v=>v===1?'已下发':'草稿',tag:v=>v===1?'success':'info'} ],
    fields: [ {prop:'team_id',label:'队伍',type:'number',default:1},{prop:'coach_id',label:'主教练',type:'number',default:4},
      {prop:'plan_week',label:'周次',default:'2026-W11'},{prop:'plan_date',label:'日期',type:'date'},
      {prop:'plan_content',label:'训练内容',type:'textarea'},{prop:'publish_status',label:'下发',type:'number',default:0} ]
  },
  d39_notice: {
    title: '通知公告', desc: '推送竞赛规程、赛程变更、成绩公示与纪律公告，支持按角色定向发布。',
    columns: [ {prop:'id',label:'ID',width:70},{prop:'notice_no',label:'公告编号',width:150},{prop:'title',label:'标题'},
      {prop:'content',label:'内容'},{prop:'scope_type',label:'范围',width:90},{prop:'publish_time',label:'发布时间',width:180} ],
    fields: [ {prop:'notice_no',label:'公告编号',required:true},{prop:'publisher_id',label:'发布人',type:'number',default:1},
      {prop:'title',label:'标题',required:true},{prop:'content',label:'内容',type:'textarea'},
      {prop:'scope_type',label:'范围',type:'number',default:1},{prop:'recall_flag',label:'撤回',type:'number',default:0} ]
  },
  d38_todo: {
    title: '待办中心', desc: '办结后自动关闭，超时标红提醒。',
    columns: [ {prop:'id',label:'ID',width:70},{prop:'todo_no',label:'待办编号',width:160},{prop:'receiver_id',label:'接收人',width:100},
      {prop:'biz_type',label:'业务类型',width:110},{prop:'biz_id',label:'关联业务',width:100},
      {prop:'todo_status',label:'状态',width:90,map:v=>v===1?'已办结':'待办',tag:v=>v===1?'success':'warning'},
      {prop:'due_time',label:'截止',width:180} ],
    fields: [ {prop:'todo_no',label:'待办编号',required:true},{prop:'receiver_id',label:'接收人',type:'number',default:1},
      {prop:'biz_type',label:'业务类型',type:'number',default:1},{prop:'biz_id',label:'关联业务',type:'number',default:1},
      {prop:'todo_status',label:'状态',type:'number',default:0} ]
  }
}

// ===== 按二层 DFD 补齐的表配置（P6 / P9 / P12 / P13 / P14 / P19 / P21 / P26）=====
Object.assign(TABLE_SCHEMAS, {
  d36_venue_apply: {
    title: '训练场地申请与审批', desc: '提前提交训练场地申请，学校审核通过后即可使用。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'venue_id', label:'场地', width:100 },
      { prop:'team_id', label:'队伍', width:100 }, { prop:'apply_date', label:'申请日期', width:130 },
      { prop:'time_slot', label:'时段', width:160 },
      { prop:'approve_status', label:'审批状态', width:110,
        map: v => ({0:'待审批',1:'已通过',2:'已退回'})[v] || '待审批',
        tag: v => v === 1 ? 'success' : (v === 2 ? 'danger' : 'warning') }
    ],
    fields: [
      { prop:'venue_id', label:'场地', type:'number', default:3, required:true },
      { prop:'team_id', label:'队伍', type:'number', default:1, required:true },
      { prop:'applicant_id', label:'申请人', type:'number' },
      { prop:'apply_date', label:'申请日期', type:'date', required:true },
      { prop:'time_slot', label:'时段', default:'14:00-15:30', required:true },
      { prop:'approve_status', label:'审批状态', type:'number', default:0 }
    ]
  },
  d26_discipline_report: {
    title: '违纪上报', desc: '学院在规定时间内登记违纪情况并上传证据，学校负责复核。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'report_no', label:'上报编号', width:150 },
      { prop:'team_id', label:'队伍', width:100 }, { prop:'incident_desc', label:'事件说明' },
      { prop:'handle_status', label:'处理状态', width:110,
        map: v => v === 1 ? '已受理' : '待受理', tag: v => v === 1 ? 'success' : 'warning' }
    ],
    fields: [
      { prop:'report_no', label:'上报编号', required:true },
      { prop:'reporter_id', label:'上报人', type:'number' },
      { prop:'team_id', label:'队伍', type:'number', default:1, required:true },
      { prop:'incident_desc', label:'事件说明', type:'textarea', required:true },
      { prop:'handle_status', label:'处理状态', type:'number', default:0 }
    ]
  },
  d21_score: {
    title: '赛况材料与成绩核对', desc: '学院核对本院比赛的成绩与判罚，有异议可填写说明；成绩状态由学校统一推进。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'match_id', label:'场次ID', width:100 },
      { prop:'home_score', label:'主队比分', width:110 }, { prop:'away_score', label:'客队比分', width:110 },
      { prop:'score_status', label:'成绩状态', width:120 }, { prop:'status_version', label:'版本', width:90 },
      { prop:'publish_time', label:'公示时间', width:180 }
    ],
    fields: [ { prop:'match_id', label:'场次ID', type:'number' } ]
  },
  d29_checkin: {
    title: '训练打卡', desc: '学生对已下发的训练计划打卡，教练汇总出勤情况。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'plan_id', label:'计划ID', width:100 },
      { prop:'user_id', label:'学生ID', width:100 }, { prop:'checkin_time', label:'打卡时间', width:180 },
      { prop:'location', label:'地点', width:160 },
      { prop:'checkin_status', label:'状态', width:100,
        map: v => v === 1 ? '已签到' : '未签到', tag: v => v === 1 ? 'success' : 'info' }
    ],
    fields: [
      { prop:'plan_id', label:'计划ID', type:'number', default:1, required:true },
      { prop:'user_id', label:'学生ID', type:'number', required:true },
      { prop:'location', label:'地点', default:'东区足球场' },
      { prop:'checkin_status', label:'状态', type:'number', default:1 }
    ]
  },
  d30_leave: {
    title: '训练请假', desc: '学生提交请假申请，教练审批。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'plan_id', label:'计划ID', width:100 },
      { prop:'user_id', label:'学生ID', width:100 }, { prop:'leave_type', label:'类型', width:100 },
      { prop:'reason', label:'事由' },
      { prop:'approve_status', label:'审批', width:100,
        map: v => v === 1 ? '已批准' : '待审批', tag: v => v === 1 ? 'success' : 'warning' }
    ],
    fields: [
      { prop:'plan_id', label:'计划ID', type:'number', default:1, required:true },
      { prop:'user_id', label:'学生ID', type:'number', required:true },
      { prop:'leave_type', label:'类型', type:'number', default:1 },
      { prop:'reason', label:'事由', required:true },
      { prop:'approve_status', label:'审批', type:'number', default:0 },
      { prop:'approver_id', label:'审批人ID', type:'number' }
    ]
  },
  d31_attendance: {
    title: '出勤汇总', desc: '按月汇总队员出勤率。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'team_id', label:'队伍', width:100 },
      { prop:'user_id', label:'队员ID', width:100 }, { prop:'month_no', label:'月份', width:120 },
      { prop:'attend_count', label:'出勤', width:90 }, { prop:'leave_count', label:'请假', width:90 },
      { prop:'attendance_rate', label:'出勤率', width:100 }
    ],
    fields: [
      { prop:'team_id', label:'队伍', type:'number', default:1, required:true },
      { prop:'user_id', label:'队员ID', type:'number', required:true },
      { prop:'month_no', label:'月份', default:'2026-03', required:true },
      { prop:'attend_count', label:'出勤', type:'number', default:0 },
      { prop:'leave_count', label:'请假', type:'number', default:0 },
      { prop:'attendance_rate', label:'出勤率', type:'number', default:0 }
    ]
  },
  d32_lineup: {
    title: '出场阵容提交', desc: '赛前提交首发名单与位置，锁定后不可更改。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'match_id', label:'场次ID', width:100 },
      { prop:'team_id', label:'队伍', width:100 }, { prop:'user_id', label:'球员ID', width:100 },
      { prop:'position', label:'位置', width:120 },
      { prop:'start_flag', label:'首发', width:90, map: v => v === 1 ? '是' : '否',
        tag: v => v === 1 ? 'success' : 'info' }
    ],
    fields: [
      { prop:'match_id', label:'场次ID', type:'number', default:1, required:true },
      { prop:'team_id', label:'队伍', type:'number', default:1, required:true },
      { prop:'user_id', label:'球员ID', type:'number', required:true },
      { prop:'start_flag', label:'首发', type:'number', default:1 },
      { prop:'position', label:'位置', default:'中场' },
      { prop:'lineup_status', label:'状态', type:'number', default:1 }
    ]
  },
  d33_injury: {
    title: '伤病跟踪', desc: '登记队员伤病与恢复情况。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'user_id', label:'队员ID', width:100 },
      { prop:'team_id', label:'队伍', width:100 }, { prop:'injury_desc', label:'伤情' },
      { prop:'occur_date', label:'发生日期', width:130 },
      { prop:'recover_status', label:'恢复', width:100,
        map: v => v === 1 ? '已恢复' : '恢复中', tag: v => v === 1 ? 'success' : 'warning' }
    ],
    fields: [
      { prop:'user_id', label:'队员ID', type:'number', required:true },
      { prop:'team_id', label:'队伍', type:'number', default:1, required:true },
      { prop:'injury_desc', label:'伤情', required:true },
      { prop:'occur_date', label:'发生日期', type:'date' },
      { prop:'recover_status', label:'恢复', type:'number', default:0 }
    ]
  },
  d34_training_eval: {
    title: '训练评价', desc: '按周期给队员的技术与态度打分。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'user_id', label:'队员ID', width:100 },
      { prop:'coach_id', label:'主教练', width:100 }, { prop:'eval_period', label:'周期', width:120 },
      { prop:'tech_score', label:'技术分', width:100 }, { prop:'attitude_score', label:'态度分', width:100 },
      { prop:'comment', label:'评语' }
    ],
    fields: [
      { prop:'user_id', label:'队员ID', type:'number', required:true },
      { prop:'coach_id', label:'主教练', type:'number', default:4 },
      { prop:'eval_period', label:'周期', default:'2026-03', required:true },
      { prop:'tech_score', label:'技术分', type:'number', default:80 },
      { prop:'attitude_score', label:'态度分', type:'number', default:80 },
      { prop:'comment', label:'评语' }
    ]
  },
  d35_review: {
    title: '战术复盘', desc: '录入比赛统计数据与复盘结论。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'match_id', label:'场次ID', width:100 },
      { prop:'team_id', label:'队伍', width:100 }, { prop:'stat_data', label:'统计数据' },
      { prop:'review_text', label:'复盘结论' }
    ],
    fields: [
      { prop:'match_id', label:'场次ID', type:'number', default:1, required:true },
      { prop:'team_id', label:'队伍', type:'number', default:1, required:true },
      { prop:'coach_id', label:'主教练', type:'number', default:4 },
      { prop:'stat_data', label:'统计数据', type:'textarea' },
      { prop:'review_text', label:'复盘结论', type:'textarea', required:true }
    ]
  },
  d27_attachment: {
    title: '附件与文件管理', desc: '资格材料、申诉证据、判罚凭证统一在这里登记与查看。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'file_no', label:'文件编号', width:150 },
      { prop:'biz_type', label:'业务类型', width:110, map:v=>({1:'资格材料',2:'申诉证据',3:'判罚凭证',4:'训练资料',5:'赛况',6:'成绩单',7:'其他'})[v]||'其它' },
      { prop:'biz_id', label:'关联业务', width:100 }, { prop:'file_name', label:'文件名', width:200 },
      { prop:'file_size', label:'大小(B)', width:110 }, { prop:'mime_type', label:'类型', width:120 },
      { prop:'upload_by', label:'上传人', width:100 }, { prop:'create_time', label:'上传时间', width:180 }
    ],
    fields: [
      { prop:'file_no', label:'文件编号', required:true },
      { prop:'biz_type', label:'业务类型', type:'number', default:1 },
      { prop:'biz_id', label:'关联业务', type:'number' },
      { prop:'file_name', label:'文件名', required:true },
      { prop:'file_url', label:'文件地址' },
      { prop:'file_size', label:'大小(B)', type:'number' },
      { prop:'mime_type', label:'MIME类型' },
      { prop:'upload_by', label:'上传人ID', type:'number' }
    ]
  },
  d37_message: {
    title: '消息中心', desc: '按角色、学院、队伍定向推送，接收人只看到发给自己的消息。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'msg_no', label:'消息编号', width:140 },
      { prop:'title', label:'标题', width:180 }, { prop:'msg_type', label:'类型', width:100,
        map:v=>({1:'系统通知',2:'训练通知',3:'成绩回退',4:'异常上报',5:'审核结果'})[v]||v },
      { prop:'sender_id', label:'发送人', width:100 }, { prop:'receiver_id', label:'接收人', width:100 },
      { prop:'read_status', label:'状态', width:100, map:v=>v===1?'已读':'未读', tag:v=>v===1?'success':'warning' },
      { prop:'send_time', label:'发送时间', width:180 }
    ],
    fields: [
      { prop:'msg_no', label:'消息编号', required:true }, { prop:'title', label:'标题', required:true },
      { prop:'content', label:'内容', type:'textarea' },
      { prop:'msg_type', label:'类型', type:'number', default:2 },
      { prop:'sender_id', label:'发送人ID', type:'number' },
      { prop:'receiver_id', label:'接收人ID', type:'number' },
      { prop:'read_status', label:'已读(1/0)', type:'number', default:0 }
    ]
  },
  d40_statistics: {
    title: '数据画像与统计', desc: '按赛季、赛事、学院维度汇总统计数据，供看板与报表使用。',
    columns: [
      { prop:'id', label:'ID', width:70 }, { prop:'stat_no', label:'统计编号', width:140 },
      { prop:'season_id', label:'赛季', width:100 }, { prop:'event_id', label:'赛事ID', width:100 },
      { prop:'college_id', label:'所属学院', width:100 },
      { prop:'stat_dim', label:'维度', width:110, map:v=>({1:'积分',2:'进球',3:'黄牌',4:'红牌',5:'出勤'})[v]||v },
      { prop:'stat_value', label:'统计值', width:110 }, { prop:'stat_time', label:'统计时间', width:180 }
    ],
    fields: [
      { prop:'stat_no', label:'统计编号', required:true },
      { prop:'season_id', label:'赛季', type:'number', default:1 },
      { prop:'event_id', label:'赛事ID', type:'number' },
      { prop:'college_id', label:'所属学院', type:'number' },
      { prop:'stat_dim', label:'维度', type:'number', default:1 },
      { prop:'stat_value', label:'统计值', type:'number' }
    ]
  }
})

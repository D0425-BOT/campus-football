import { reactive } from 'vue'

/**
 * 错误提示人话化：把后端带内部口径的文案，拆成「短主句 + 引导 + 下一步」。
 * 只改怎么说，不改拦不拦——所有文案都对应后端既有的同一条校验。
 */

// 五级分类 → 提示颜色与图标语义
// 黄 warning：还差一步 / 填得不对 / 规则限制
// 橙 warning：权限 / 状态过期（用 warning 色，但引导条左侧标记更重）
// 红 error：系统异常
export const KIND = {
  NEED_STEP: 'need-step',
  NEED_FILL: 'need-fill',
  RULE: 'rule',
  BLOCKED: 'blocked',
  SYSTEM: 'system'
}

// 按出现顺序匹配，命中第一条即返回。message 是主句（短），hint 是引导（长），action 是跳转。
const RULES = [
  // —— 编排 / 赛程：用户截图那条 ——
  {
    test: /抽签失败.*?只有\s*(\d+)\s*支队伍/,
    kind: KIND.NEED_STEP,
    message: m => `还差 ${Math.max(0, 2 - Number(m[1]))} 支参赛队，才能排赛程`,
    hint: '先让至少 2 支队伍通过报名审核，再把它们加进这次比赛。',
    action: { label: '去报名审核', path: '/reg/apply' }
  },
  {
    test: /编排被拦下|约束\s*\d\s*冲突/,
    kind: KIND.RULE,
    message: '排赛程时发现问题，看下面的冲突清单',
    hint: '同一时间同一场地只能排一场；同一裁判当天不能连着执裁；同一支队伍两场之间至少隔 48 小时。'
  },
  {
    test: /发布被拦下.*?冲突未清零/,
    kind: KIND.RULE,
    message: '还有冲突没解决，先处理完再发布',
    hint: '把鼠标移到赛程表里的冲突标记上，按提示调整时间或场地。'
  },
  {
    test: /已有发布的赛程，不能再调整参赛队伍/,
    kind: KIND.BLOCKED,
    message: '赛程已经发布了，参赛队不能再改',
    hint: '确实要调整的话，请学校端先撤回赛程。'
  },
  {
    test: /尚未通过本赛事的报名审核，不能加入分组/,
    kind: KIND.NEED_STEP,
    message: '这支队伍还没通过报名审核',
    hint: '审核通过后才能加入参赛队。',
    action: { label: '去报名审核', path: '/reg/apply' }
  },

  // —— 填写格式 ——
  {
    test: /格式应为\s*yyyy-MM-dd HH:mm:ss/,
    kind: KIND.NEED_FILL,
    message: '请按 2026-04-01 14:30:00 这样的格式填日期时间',
    hint: ''
  },
  {
    test: /格式应为\s*yyyy-MM-dd/,
    kind: KIND.NEED_FILL,
    message: '请按 2026-04-01 这样的格式填日期',
    hint: ''
  },
  {
    test: /月份格式应为/,
    kind: KIND.NEED_FILL,
    message: '请按 2026-03 这样的格式填月份',
    hint: ''
  },

  // —— 报名 / 名单 ——
  {
    test: /名单须\s*11[–-]20\s*人，当前\s*(\d+)\s*人|名单还差/,
    kind: KIND.NEED_STEP,
    message: m => `名单还差 ${Math.max(0, 11 - Number(m[1] || 0))} 人（至少 11 人）`,
    hint: '一支队伍至少要 11 人才能报送。',
    action: { label: '去加人', path: '/reg/apply' }
  },
  {
    test: /名单已达上限|已达上限.*?人/,
    kind: KIND.RULE,
    message: '名单已经满 20 人了',
    hint: '要先移出一名队员，才能再加人。'
  },
  // 后端两种真实文案：当前 N 人，规则要求 11–20 人 / 名单人数 N 人，不满足 11–20 人
  {
    test: /(?:当前|名单人数)\s*(\d+)\s*人[，,]?\s*(?:规则要求|不满足)\s*11[–-]20/,
    kind: KIND.NEED_STEP,
    message: m => (Number(m[1]) < 11
      ? `名单还差 ${11 - Number(m[1])} 人（至少 11 人）`
      : '名单已经满 20 人了'),
    hint: m => (Number(m[1]) < 11
      ? '一支队伍至少要 11 人才能报送。'
      : '要先移出一名队员，才能报送。'),
    action: m => (Number(m[1]) < 11 ? { label: '去加人', path: '/reg/apply' } : null)
  },
  {
    test: /未通过本赛季资格审核|学院初审.*?学校复核/,
    kind: KIND.NEED_STEP,
    message: '这名队员还没通过资格审核',
    hint: '要学院先审、学校再确认，两步都通过了才能进名单。',
    action: { label: '去审核', path: '/reg/apply' }
  },
  {
    test: /只能添加本院学生|属于其他学院/,
    kind: KIND.BLOCKED,
    message: '只能加本院的队员',
    hint: '跨学院的队伍不能混着加人。'
  },
  {
    test: /已在名单中|已在分组中/,
    kind: KIND.RULE,
    message: '这位已经在里面了，不用重复加',
    hint: '到名单里看看，已经在的队员不用再加一次。'
  },
  {
    test: /本赛季申请已提交|不可重复报送/,
    kind: KIND.RULE,
    message: '这条已经提交过了，不用重复提交',
    hint: '到列表里看看当前进度；被退回的话可以直接改了再交。'
  },

  // —— 赛季 / 成绩 ——
  {
    test: /还有\s*(\d+)\s*场比赛未录入分数/,
    kind: KIND.NEED_STEP,
    message: m => `还有 ${m[1]} 场比分没录，录完才能结束赛季`,
    hint: '把没录分的比赛补录完，赛季才能结束。',
    action: { label: '去看未录分的比赛', path: '/score/flow' }
  },
  // 申诉场景的「成绩尚未公示」要单独识别，否则会被下面的公示规则抢走、答非所问
  {
    test: /成绩尚未公示.*?申诉|申诉.*?成绩尚未公示/,
    kind: KIND.RULE,
    message: '成绩还没公示，暂时申诉不了',
    hint: '要等成绩公示出来之后，才能在 48 小时内提出申诉。'
  },
  {
    test: /成绩必须先到「已确认」状态|成绩尚未公示/,
    kind: KIND.NEED_STEP,
    message: '成绩要先确认，才能挂出来公示',
    hint: '流程是：录入 → 学院确认 → 学校公示 → 归档。'
  },
  {
    test: /公示期.*?小时.*?才能归档|归档被拦下/,
    kind: KIND.RULE,
    message: '公示满 48 小时才能归档',
    hint: '这是留给申诉的时间，还没到就先等等。'
  },
  {
    test: /已超过\s*\d+\s*小时时限|比赛尚未结束，无法起算/,
    kind: KIND.RULE,
    message: '已经过了申诉时限',
    hint: '成绩申诉从公示结束算 48 小时，判罚申诉从比赛结束算 48 小时。'
  },
  {
    test: /目标状态不合法|成绩必须逐级流转|该状态当前不可流转/,
    kind: KIND.RULE,
    message: '要按流程一步一步来，不能直接跳到这一步',
    hint: '成绩顺序是：待开赛 → 进行中 → 待确认 → 已确认 → 已公示 → 已归档。'
  },
  {
    test: /修改原因|退回原因|裁定理由|不少于\s*\d+\s*个字/,
    kind: KIND.NEED_FILL,
    message: m => (m[0].includes('裁定') ? '请写清楚裁定理由' : '请写清楚原因'),
    hint: '写清楚为什么改，方便以后查。'
  },

  // —— 判罚 / 比赛 ——
  {
    test: /有\s*(\d+)\s*名停赛球员仍在名单中/,
    kind: KIND.NEED_STEP,
    message: m => `有 ${m[1]} 名队员还在停赛期，换人后才能开赛`,
    hint: '累计两张黄牌或一张红牌的队员，这场不能上。',
    action: { label: '去看名单', path: '/reg/apply' }
  },
  {
    test: /阵容提交被拦下：当前\s*(2[1-9]|[3-9]\d)\s*人/,
    kind: KIND.RULE,
    message: '出场名单最多 20 人',
    hint: '先移出几名队员，再重新提交。'
  },
  {
    test: /阵容提交被拦下：当前\s*(\d+)\s*人[，,]\s*出场名单须/,
    kind: KIND.NEED_STEP,
    message: m => `出场名单还差 ${Math.max(0, 11 - Number(m[1]))} 人（至少 11 人）`,
    hint: '先把队员保存到阵容里，满 11 人才能提交。'
  },
  {
    test: /首发\s*\d+\s*人|最多\s*11\s*人/,
    kind: KIND.NEED_FILL,
    message: '首发最多 11 人',
    hint: '把多出来的队员改成替补再提交。'
  },
  {
    test: /不在本场双方出场名单中|球员不在本场名单/,
    kind: KIND.NEED_FILL,
    message: '这名队员不在本场的出场名单里',
    hint: '先确认一下换人记录，再从名单里选人。'
  },
  {
    test: /三方签字齐全后才能报送/,
    kind: KIND.NEED_STEP,
    message: '三方签字齐了才能报送',
    hint: '裁判、主队队长、客队队长，三个签字都要有。'
  },
  {
    test: /请先上传双方队长签字的纸质记录单照片|上传签字凭证/,
    kind: KIND.NEED_STEP,
    message: '先上传队长签字照片，再代录签字',
    hint: '把签好字的纸质记录单拍张照传上来留个凭证。'
  },
  {
    test: /只有进行中的比赛才能中止|当前比赛状态不是「待开赛」|只有「进行中」的比赛才能录入事件/,
    kind: KIND.RULE,
    message: '这场比赛现在还不能有这个操作',
    hint: '比赛要先开赛、处于进行中，才能录入事件或中止。'
  },
  {
    test: /异常说明不少于|请描述现场情况/,
    kind: KIND.NEED_FILL,
    message: '请把现场情况写清楚一点',
    hint: '写清时间、位置和发生了什么，至少 5 个字。'
  },

  // —— 账号 / 权限 / 状态过期 ——
  {
    test: /尚未登记裁判档案|没有绑定教练队伍|没有绑定学院|还没绑定执业|账号尚未登记/,
    kind: KIND.BLOCKED,
    message: '你的账号还没开通这个身份',
    hint: '请联系学校管理员开通后再办理。',
    action: { label: '返回首页', path: '/home' }
  },
  {
    test: /越权操作被拦截|越权读取被拦截|未登记的操作|只能由\s*\S+\s*端|不属于当前裁判|属于其他队伍|本人执教的队伍/,
    kind: KIND.BLOCKED,
    message: '这件事不由你这个端办理',
    hint: '可以正常查看；要办理的话，请到对应端口操作。'
  },
  {
    test: /乐观锁冲突|数据已被他人修改|状态已被他人更新/,
    kind: KIND.BLOCKED,
    message: '刚才有人改过这条，刷新一下再试',
    hint: '你看到的是旧内容，刷新后就是最新的了。'
  },
  {
    test: /账号因连续登录失败已被锁定/,
    kind: KIND.BLOCKED,
    message: '账号暂时锁定了，请稍后再试',
    hint: '连续输错太多次会临时锁定，过一会儿再登录就行。'
  },
  {
    test: /已连续失败\s*\d+\s*次.*?账号锁定\s*(\d+)\s*分钟/,
    kind: KIND.BLOCKED,
    message: m => `密码错了太多次，请 ${m[1]} 分钟后再试`,
    hint: ''
  },
  {
    test: /账号或密码错误，还可尝试\s*(\d+)\s*次/,
    kind: KIND.BLOCKED,
    message: m => `账号或密码不对，还能再试 ${m[1]} 次`,
    hint: ''
  },
  {
    test: /账号或密码错误/,
    kind: KIND.BLOCKED,
    message: '账号或密码不对，请再试一次',
    hint: ''
  },
  {
    test: /系统繁忙|NullPointer|Exception|系统异常/,
    kind: KIND.SYSTEM,
    message: '系统开小差了，稍后再试',
    hint: '如果一直这样，请告诉学校管理员。'
  }
]

// 通用降级：没命中上面的规则时，把事故口吻改成中性说法，再压短。
function fallback(raw) {
  let s = String(raw || '操作没成功').trim()
  s = s.replace(/^[^\u4e00-\u9fa5]*/, '')
  s = s.replace(/^(资格申请|名单报送|报送|添加|审核|复核|审批|开赛|事件录入|录入|判罚录入|异常上报|签字|裁定|归档|公示|流转|回退|更正|修改|比分修改|注册|重置|建档|审批|任务确认|变更申请|编排|发布|加入|抽取|请假提交|上传)[被拦下失败]{1,4}[:：]?\s*/, '')
  s = s.replace(/^(操作|新增|修改|删除|读取)[被拦下失败]{1,4}[:：]?\s*/, '')
  s = s.replace(/^(被拦下|失败|越权操作被拦截)[:：]?\s*/, '')
  s = s.replace(/\b\d{2}\s*分钟后再试/g, '分钟后再试')
  s = s.replace(/\s+/g, ' ')
  if (s.length > 30) {
    const cut = s.indexOf('。', 18)
    s = (cut > 0 ? s.slice(0, cut) : s.slice(0, 28)) + '…'
  }
  return s || '操作没成功，请稍后再试'
}

/** 按文案关键词判断分类（映射未命中时使用） */
function guessKind(raw) {
  const s = String(raw || '')
  if (/系统繁忙|Exception|系统异常/.test(s)) return KIND.SYSTEM
  if (/越权|只能由|不是你的|不属于当前|没有绑定|尚未登记|账号锁定|账号或密码/.test(s)) return KIND.BLOCKED
  if (/乐观锁|已被他人修改|刷新后重试/.test(s)) return KIND.BLOCKED
  if (/不能为空|请填写|请选择|格式|不少于|须为|无效|须在/.test(s)) return KIND.NEED_FILL
  if (/48\s*小时|11[–-]20|24\s*小时|至少隔|公示期|间隔/.test(s)) return KIND.RULE
  if (/请先|尚未|未通过|已完成|已达上限|不能重复|不存在/.test(s)) return KIND.NEED_STEP
  return KIND.NEED_STEP
}

/**
 * 解析错误：返回 { kind, message, hint, action }
 * message 给 toast（短），hint/action 给页面内引导条（长）。
 */
export function parseError(raw, code = 400) {
  const text = String(raw || '').trim()
  if (code === 500 || /系统繁忙|NullPointer|Exception|系统异常/.test(text)) {
    return { kind: KIND.SYSTEM, message: '系统开小差了，稍后再试', hint: '如果一直这样，请告诉学校管理员。', action: null }
  }
  for (const r of RULES) {
    const m = text.match(r.test)
    if (!m) continue
    const message = typeof r.message === 'function' ? r.message(m) : r.message
    const hint = typeof r.hint === 'function' ? r.hint(m) : (r.hint || '')
    const action = typeof r.action === 'function' ? r.action(m) : (r.action || null)
    return { kind: r.kind, message, hint, action }
  }
  return { kind: guessKind(text), message: fallback(text), hint: '', action: null }
}

// 全局引导状态：任何页面触发的错误都能把"下一步"带到页面顶部。
export const errorState = reactive({ guide: null })

export function showGuide(info) {
  errorState.guide = info && (info.hint || info.action) ? info : null
}

export function clearGuide() {
  errorState.guide = null
}

<template>
<div class="landing">
  <!-- 顶部导航 -->
  <header class="nav" :class="{ solid: scrolled }">
    <div class="nav-inner">
      <a class="brand" href="#" @click.prevent="go('top')">
        <span class="ball">⚽</span>
        <span>东大足球联赛<em>综合管理系统</em></span>
      </a>
      <nav class="links">
        <a v-for="n in navs" :key="n.id" :href="'#' + n.id" @click.prevent="go(n.id)">{{ n.text }}</a>
      </nav>
      <div class="nav-actions">
        <template v-if="auth.logged">
          <el-button type="primary" size="small" @click="$router.push('/home')">进入控制台</el-button>
        </template>
        <template v-else>
          <el-button text size="small" @click="$router.push('/register')">注册</el-button>
          <el-button type="primary" size="small" @click="$router.push('/login')">
            登录系统 <el-icon class="el-icon--right"><ArrowRight /></el-icon>
          </el-button>
        </template>
      </div>
    </div>
  </header>

  <!-- 首屏 -->
  <section id="top" class="hero">
    <svg class="pitch" viewBox="0 0 1440 620" preserveAspectRatio="none" aria-hidden="true">
      <rect x="1" y="1" width="1438" height="618" rx="0" fill="none" stroke="rgba(255,255,255,.10)" stroke-width="2" />
      <line x1="720" y1="1" x2="720" y2="619" stroke="rgba(255,255,255,.10)" stroke-width="2" />
      <circle cx="720" cy="310" r="112" fill="none" stroke="rgba(255,255,255,.10)" stroke-width="2" />
      <circle cx="720" cy="310" r="5" fill="rgba(255,255,255,.16)" />
      <rect x="1" y="135" width="180" height="350" fill="none" stroke="rgba(255,255,255,.10)" stroke-width="2" />
      <rect x="1259" y="135" width="180" height="350" fill="none" stroke="rgba(255,255,255,.10)" stroke-width="2" />
      <rect x="1" y="230" width="64" height="160" fill="none" stroke="rgba(255,255,255,.10)" stroke-width="2" />
      <rect x="1375" y="230" width="64" height="160" fill="none" stroke="rgba(255,255,255,.10)" stroke-width="2" />
    </svg>
    <div class="hero-inner">
      <div class="hero-copy">
        <div class="eyebrow"><span class="pulse"></span> 校园足球联赛 · 一站式综合管理平台</div>
        <h1>从报名到归档，<br /><span>一场校园联赛全程有据可查</span></h1>
        <p class="lead">
          面向学校、学院、裁判、教练、学生五类角色的足球联赛综合管理系统。
          资格审核、赛程编排、赛况执裁、成绩公示、纪律申诉，一条链路全部打通。
        </p>
        <div class="hero-btns">
          <el-button type="primary" size="large" @click="auth.logged ? $router.push('/home') : $router.push('/login')">
            {{ auth.logged ? '进入控制台' : '登录系统' }}
            <el-icon class="el-icon--right"><ArrowRight /></el-icon>
          </el-button>
          <el-button size="large" plain class="ghost" @click="go('features')">看看系统能做什么</el-button>
        </div>
        <div class="hero-meta">
          <span>报名即申请</span><i></i>
          <span>赛程有依据</span><i></i>
          <span>成绩可追溯</span>
        </div>
      </div>

      <div class="hero-visual">
        <div class="float-card f1">
          <span class="fc-label">赛前核对</span>
          <b><el-icon><SuccessFilled /></el-icon> 冲突已清零</b>
          <small>停赛球员 0 人 · 可以开赛</small>
        </div>
        <div class="board">
          <div class="board-head">
            <span><i class="live"></i> 赛况看板 · 信息学院 vs 机电学院</span>
            <el-tag size="small" type="warning" effect="dark">待确认</el-tag>
          </div>
          <div class="score">
            <div class="team"><span class="badge b-blue">信</span><b>信息学院</b><small>主队</small></div>
            <div class="digits"><span>1</span><em>:</em><span>1</span></div>
            <div class="team"><span class="badge b-red">机</span><b>机电学院</b><small>客队</small></div>
          </div>
          <div class="board-sub">第 68 分钟 · 进球 1 / 黄牌 2 · 记录单待三方签字</div>
          <div class="states">
            <div v-for="(s, i) in states" :key="s" class="state" :class="{ done: i < 3, now: i === 3 }">
              <span class="node">{{ i < 3 ? '✓' : i + 1 }}</span><small>{{ s }}</small>
            </div>
          </div>
          <div class="board-foot">
            <span><el-icon><Clock /></el-icon> 公示 48h</span>
            <span><el-icon><WarningFilled /></el-icon> 黄 2 停 1</span>
            <span><el-icon><Connection /></el-icon> 不跨赛事</span>
          </div>
        </div>
        <div class="float-card f2">
          <span class="fc-label">角色分工</span>
          <b>各端各司其职</b>
          <small>学校、学院、裁判、教练、学生分工明确</small>
        </div>
      </div>
    </div>
  </section>

  <!-- 平台能力 -->
  <section id="overview" class="stats">
    <div class="stats-inner">
      <div class="stat-item" v-for="s in stats" :key="s.title">
        <b>{{ s.title }}</b>
        <span>{{ s.desc }}</span>
      </div>
    </div>
    <p class="stats-note">从报名到归档，每一步都有据可查</p>
  </section>

  <!-- 五端协同 -->
  <section id="roles" class="section">
    <div class="sec-head">
      <span class="kicker">五端协同</span>
      <h2>每个角色，只做自己该做的事</h2>
      <p>学生只看自己的信息，学院管本院队伍，裁判负责比赛现场，学校负责复核、编排与公示——谁该做什么，一目了然。</p>
    </div>
    <div class="role-grid">
      <article class="role-card" v-for="r in roles" :key="r.code" :style="{ '--accent': r.color }">
        <div class="role-top">
          <div class="role-icon"><el-icon><component :is="r.icon" /></el-icon></div>
          <span class="role-no">{{ r.short }}</span>
        </div>
        <h3>{{ r.name }}</h3>
        <p>{{ r.desc }}</p>
        <ul><li v-for="(d, i) in r.duties" :key="i">{{ d }}</li></ul>
        <el-button text type="primary" class="role-btn" @click="demo(r.no)">以该端体验 →</el-button>
      </article>
    </div>
  </section>

  <!-- 核心功能 -->
  <section id="features" class="section alt">
    <div class="sec-head">
      <span class="kicker">核心功能</span>
      <h2>不只是把数据录进去，而是让规则真正跑起来</h2>
      <p>从报名到归档的每个关键环节，系统都按事先约好的规则办理；不符合规则的操作会被当场挡下并说明原因。</p>
    </div>
    <div class="feat-grid">
      <article class="feat" v-for="f in features" :key="f.title" :style="{ '--accent': f.color }">
        <div class="feat-icon"><el-icon><component :is="f.icon" /></el-icon></div>
        <h3>{{ f.title }}</h3>
        <p>{{ f.desc }}</p>
        <div class="feat-rule"><span>办理规则</span>{{ f.rule }}</div>
      </article>
    </div>
  </section>

  <!-- 业务闭环 -->
  <section id="flow" class="section">
    <div class="sec-head">
      <span class="kicker">业务闭环</span>
      <h2>一条链走完，成绩才叫“归档”</h2>
      <p>每个环节都有明确的产出与责任人，成绩状态逐级流转，不能跳级、不能回退已归档数据。</p>
    </div>
    <div class="flow">
      <div class="flow-step" v-for="(s, i) in steps" :key="i">
        <div class="flow-num">{{ String(i + 1).padStart(2, '0') }}</div>
        <h4>{{ s.title }}</h4>
        <p>{{ s.desc }}</p>
        <span class="owner">{{ s.owner }}</span>
      </div>
    </div>
    <div class="flow-line">
      <span>报名</span><i>→</i><span>审核</span><i>→</i><span>编排</span><i>→</i><span>执裁</span><i>→</i><span>成绩</span><i>→</i><span>公示</span><i>→</i><span>归档</span>
    </div>
  </section>

  <!-- 公开透明 -->
  <section class="rule-band">
    <div class="rule-band-inner">
      <div>
        <span class="kicker light">公开 · 公平 · 可追溯</span>
        <h2>让每一场比赛，<br />都经得起查</h2>
        <p>从名单、赛程到判罚与成绩，每一步都有记录、有时限、有责任人，参赛各方看到的口径一致。</p>
      </div>
      <div class="chips">
        <span v-for="r in ruleChips" :key="r">{{ r }}</span>
      </div>
    </div>
  </section>

  <!-- 演示入口 -->
  <section id="demo" class="section cta">
    <span class="kicker">演示入口</span>
    <h2>想直接体验？五个端的账号都准备好了</h2>
    <p>点击任一账号会自动带入登录页，密码统一 <code>Football@2026</code></p>
    <div class="acc-row">
      <button class="acc" v-for="a in accounts" :key="a.no" @click="demo(a.no)">
        <b>{{ a.name }}</b><code>{{ a.no }}</code>
      </button>
    </div>
    <div class="cta-btns">
      <el-button type="primary" size="large" @click="auth.logged ? $router.push('/home') : $router.push('/login')">
        {{ auth.logged ? '进入控制台' : '立即登录' }}
      </el-button>
      <el-button size="large" plain @click="$router.push('/register')">注册学生账号</el-button>
    </div>
    <p class="cta-foot">注册默认只授予「学生球员」角色，教练 / 裁判 / 管理员由学校端开通</p>
  </section>

  <!-- 页脚 -->
  <footer class="footer">
    <div>
      <b>⚽ 东大校园足球俱乐部联赛综合管理系统</b>
      <span>面向学校、学院、裁判、教练、学生的校园足球联赛管理平台</span>
    </div>
    <span>从报名到归档 · 全流程覆盖</span>
  </footer>
</div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../store/auth'

const router = useRouter(), auth = useAuthStore()
const scrolled = ref(false)
const onScroll = () => { scrolled.value = window.scrollY > 24 }
onMounted(() => window.addEventListener('scroll', onScroll, { passive: true }))
onUnmounted(() => window.removeEventListener('scroll', onScroll))

const navs = [
  { id: 'overview', text: '平台能力' },
  { id: 'roles', text: '五端协同' },
  { id: 'features', text: '核心功能' },
  { id: 'flow', text: '业务闭环' },
  { id: 'demo', text: '演示入口' }
]
function go(id) {
  if (id === 'top') return window.scrollTo({ top: 0, behavior: 'smooth' })
  document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}
function demo(no) { router.push('/login?account=' + no) }

const states = ['待开赛', '进行中', '待确认', '已确认', '已公示', '已归档']
const stats = [
  { title: '报名审核', desc: '参赛资格在线办理' },
  { title: '赛程编排', desc: '无冲突才发布' },
  { title: '赛况记录', desc: '比分与事件留痕' },
  { title: '成绩公示', desc: '48 小时内可申诉' },
  { title: '纪律判罚', desc: '按规定结算停赛' },
  { title: '数据画像', desc: '个人表现一目了然' }
]
const accounts = [
  { name: '学校端', no: '20260001' }, { name: '学院端', no: '20260002' },
  { name: '裁判端', no: '20260003' }, { name: '教练端', no: '20260004' },
  { name: '学生端', no: '20260005' }
]
const roles = [
  { code: 'SCHOOL', short: '学校', name: '学校端', icon: 'School', color: '#2563eb', desc: '整个联赛的组织者与最终裁定者。',
    duties: ['复核参赛名单', '发布赛程', '管理成绩公示与归档', '处理停赛与申诉'],
    no: '20260001' },
  { code: 'COLLEGE', short: '学院', name: '学院端', icon: 'OfficeBuilding', color: '#7c3aed', desc: '本院队伍的第一责任人。',
    duties: ['参赛资格初审', '维护本院名单', '核对赛况、确认成绩', '协同办理训练与场地'],
    no: '20260002' },
  { code: 'REFEREE', short: '裁判', name: '裁判端', icon: 'Stamp', color: '#dc2626', desc: '比赛现场的执行与记录者。',
    duties: ['接收执裁任务', '赛前名单与停赛核对', '比分、事件、红黄牌录入', '异常上报与记录单签字'],
    no: '20260003' },
  { code: 'COACH', short: '教练', name: '教练端', icon: 'Basketball', color: '#ea580c', desc: '围绕训练与阵容做文章。',
    duties: ['制定训练计划', '训练打卡与请假', '查看阵容与球员数据', '上传训练资料'],
    no: '20260004' },
  { code: 'STUDENT', short: '学生', name: '学生端', icon: 'User', color: '#059669', desc: '球员本人，从报名到画像一站式。',
    duties: ['申请参赛资格', '查看审核进度与赛程', '训练打卡与请假', '查看个人数据与消息'],
    no: '20260005' }
]
const features = [
  { title: '报名与两级资格审核', icon: 'EditPen', color: '#2563eb',
    desc: '学生提交资格申请，学院初审、学校复核，两级都通过才进入正式名单。',
    rule: '名单 11—20 人 · 学院初审、学校复核' },
  { title: '赛程智能编排发布', icon: 'Calendar', color: '#7c3aed',
    desc: '编排时自动检查场地、裁判与队伍间隔，确认没有冲突才发布。',
    rule: '同场地不撞场 · 裁判不连执 · 同队间隔≥48 小时' },
  { title: '赛况与判罚记录单', icon: 'Trophy', color: '#dc2626',
    desc: '比分、进球事件、红黄牌、异常上报统一记录，记录单由裁判与双方队长签字确认。',
    rule: '三方签字齐全才可报送 · 报送后锁定' },
  { title: '成绩六态与公示', icon: 'DataLine', color: '#0891b2',
    desc: '待开赛、进行中、待确认、已确认、已公示、已归档，逐级推进，不会跳级。',
    rule: '逐级流转 · 公示 48 小时 · 可回退留痕' },
  { title: '纪律停赛与申诉', icon: 'WarningFilled', color: '#ea580c',
    desc: '黄牌累计两张停一场、红牌停一场；每个赛事单独结算，不会串到一起。',
    rule: '按赛事结算 · 换赛事重新计算' },
  { title: '个人档案与数据画像', icon: 'UserFilled', color: '#059669',
    desc: '球员维护身高体重、位置与运动经历，系统汇总进球、助攻、牌面与出勤率。',
    rule: '本人信息仅本人可见 · 数据只读' },
  { title: '消息待办与附件', icon: 'ChatDotRound', color: '#4f46e5',
    desc: '待办和消息只发给相关的人，附件按业务归类上传下载。',
    rule: '消息按接收人送达 · 附件按业务归类' },
  { title: '数据看板与赛事榜单', icon: 'Grid', color: '#0f766e',
    desc: '积分榜、射手榜与赛况统计一屏掌握，成绩公示后进入榜单。',
    rule: '以公示后的成绩为准' }
]
const steps = [
  { title: '注册报名', desc: '学生注册并申请参赛资格，绑定手机号。', owner: '学生端' },
  { title: '资格审核', desc: '学院初审后报学校复核，名单锁定。', owner: '学院 / 学校' },
  { title: '赛程编排', desc: '三项冲突校验通过后才发布。', owner: '学校端' },
  { title: '执裁录赛况', desc: '赛前核对、比分事件、判罚与记录单。', owner: '裁判端' },
  { title: '成绩核对', desc: '学院核对确认，学校审核流转。', owner: '学院 / 学校' },
  { title: '公示申诉', desc: '公示 48h，申诉须在时限内提交。', owner: '学校 / 学生' },
  { title: '归档统计', desc: '公示期满归档，进入榜单与画像。', owner: '学校端' }
]
const ruleChips = [
  '参赛名单两级审核', '赛程发布前查冲突', '赛前核对停赛名单',
  '赛况与判罚留痕', '成绩公示 48 小时', '申诉期内可提交', '结果归档可追溯'
]
</script>

<style scoped>
.landing{background:#f6f8fc;color:#1f2937;min-height:100vh;overflow:hidden}
/* 导航 */
.nav{position:fixed;top:0;left:0;right:0;z-index:50;height:64px;transition:background .25s,box-shadow .25s}
.nav.solid{background:rgba(255,255,255,.96);box-shadow:0 2px 16px rgba(15,23,42,.08);backdrop-filter:blur(10px)}
.nav-inner{max-width:1200px;height:64px;margin:0 auto;padding:0 24px;display:flex;align-items:center;gap:28px}
.brand{display:flex;align-items:center;gap:9px;color:#fff;font-weight:800;font-size:15px;text-decoration:none;white-space:nowrap}
.nav.solid .brand{color:#0f172a}
.ball{font-size:24px}
.brand em{font-style:normal;font-weight:400;opacity:.7;font-size:12px;margin-left:4px}
.links{display:flex;gap:22px;flex:1;margin-left:18px}
.links a{color:rgba(255,255,255,.82);text-decoration:none;font-size:13px;transition:color .2s}
.nav.solid .links a{color:#475569}
.links a:hover{color:#fff}
.nav.solid .links a:hover{color:#2563eb}
.nav-actions{display:flex;align-items:center;gap:4px}
.nav-actions :deep(.el-button--text){color:rgba(255,255,255,.9)}
.nav.solid :deep(.el-button--text){color:#475569}
/* 首屏 */
.hero{position:relative;min-height:620px;background:linear-gradient(122deg,#0f172a 0%,#16306b 48%,#1d4ed8 100%);overflow:hidden}
.pitch{position:absolute;inset:0;width:100%;height:100%}
.hero::after{content:"";position:absolute;right:-140px;top:-180px;width:520px;height:520px;border-radius:50%;background:radial-gradient(circle,rgba(56,189,248,.24),transparent 68%)}
.hero-inner{position:relative;z-index:2;max-width:1200px;margin:0 auto;padding:136px 24px 76px;display:grid;grid-template-columns:1.05fr .95fr;gap:56px;align-items:center}
.eyebrow{display:inline-flex;align-items:center;gap:8px;padding:6px 13px;border:1px solid rgba(255,255,255,.25);border-radius:999px;color:#bfdbfe;font-size:12px;letter-spacing:.4px}
.pulse{width:7px;height:7px;border-radius:50%;background:#4ade80;box-shadow:0 0 0 4px rgba(74,222,128,.18)}
.hero h1{font-size:44px;line-height:1.28;color:#fff;margin:22px 0 16px;letter-spacing:-.5px}
.hero h1 span{color:#93c5fd}
.lead{color:#cbd5e1;font-size:14px;line-height:2;max-width:520px;margin:0 0 26px}
.hero-btns{display:flex;gap:12px;flex-wrap:wrap}
.hero-btns :deep(.el-button--primary){background:#2563eb;border-color:#2563eb;padding:13px 24px;font-weight:700}
.hero-btns :deep(.el-button--primary:hover){background:#1d4ed8}
.ghost{background:rgba(255,255,255,.08);border-color:rgba(255,255,255,.35);color:#fff}
.ghost:hover{background:rgba(255,255,255,.16);border-color:#fff;color:#fff}
.hero-meta{display:flex;align-items:center;gap:14px;margin-top:30px;color:#94a3b8;font-size:12px}
.hero-meta b{color:#fff;font-size:16px}
.hero-meta i{width:1px;height:14px;background:rgba(255,255,255,.2)}
/* 看板 */
.hero-visual{position:relative;padding:34px 10px}
.board{position:relative;z-index:2;background:rgba(255,255,255,.97);border-radius:16px;padding:20px 22px 18px;box-shadow:0 24px 60px rgba(2,6,23,.4)}
.board-head{display:flex;justify-content:space-between;align-items:center;font-size:12px;color:#475569;font-weight:700}
.live{display:inline-block;width:7px;height:7px;border-radius:50%;background:#ef4444;margin-right:6px;box-shadow:0 0 0 3px rgba(239,68,68,.15)}
.score{display:flex;align-items:center;justify-content:space-between;margin:24px 0 10px}
.team{display:flex;flex-direction:column;align-items:center;gap:5px;min-width:88px}
.team b{font-size:14px}
.team small{color:#94a3b8;font-size:11px}
.badge{width:32px;height:32px;border-radius:9px;display:grid;place-items:center;color:#fff;font-size:14px;font-weight:700}
.b-blue{background:#2563eb}.b-red{background:#dc2626}
.digits{display:flex;align-items:center;gap:10px;font-size:40px;font-weight:800;color:#0f172a;letter-spacing:1px}
.digits em{font-style:normal;color:#cbd5e1;font-size:28px}
.board-sub{text-align:center;color:#94a3b8;font-size:11px;padding-bottom:16px;border-bottom:1px dashed #e2e8f0}
.states{display:flex;justify-content:space-between;margin:16px 0}
.state{display:flex;flex-direction:column;align-items:center;gap:5px;flex:1;position:relative}
.state::before{content:"";position:absolute;top:9px;left:-50%;width:100%;height:2px;background:#e2e8f0}
.state:first-child::before{display:none}
.state.done::before,.state.now::before{background:#2563eb}
.node{position:relative;z-index:1;width:19px;height:19px;border-radius:50%;background:#e2e8f0;color:#94a3b8;font-size:10px;display:grid;place-items:center}
.state.done .node{background:#2563eb;color:#fff}
.state.now .node{background:#fff;border:2px solid #2563eb;color:#2563eb;box-shadow:0 0 0 4px #dbeafe}
.state small{font-size:10px;color:#94a3b8;white-space:nowrap}
.state.now small{color:#2563eb;font-weight:700}
.board-foot{display:flex;gap:16px;justify-content:center;border-top:1px solid #f1f5f9;padding-top:14px}
.board-foot span{display:flex;align-items:center;gap:4px;color:#64748b;font-size:11px}
.float-card{position:absolute;z-index:3;background:#fff;border-radius:11px;padding:11px 15px;box-shadow:0 12px 30px rgba(2,6,23,.26);display:flex;flex-direction:column;gap:3px}
.float-card .fc-label{font-size:10px;color:#94a3b8}
.float-card b{font-size:13px;display:flex;align-items:center;gap:5px}
.float-card small{font-size:10px;color:#94a3b8}
.f1{top:4px;right:-10px;transform:rotate(2deg)}
.f1 b{color:#059669}
.f2{bottom:0;left:-16px;transform:rotate(-2deg)}
.f2 b{color:#2563eb}
/* 数字条 */
.stats{background:#fff;border-bottom:1px solid #e8edf5}
.stats-inner{max-width:1200px;margin:0 auto;padding:30px 24px;display:grid;grid-template-columns:repeat(6,1fr)}
.stat-item{text-align:center;border-right:1px solid #eef2f7}
.stat-item:last-child{border-right:0}
.stat-item b{display:block;font-size:16px;color:#1f2937;line-height:1.4}
.stat-item em{font-style:normal;font-size:13px;margin-left:3px;color:#64748b}
.stat-item span{display:block;font-size:11px;color:#64748b;margin-top:7px}
.stats-note{text-align:center;color:#94a3b8;font-size:11px;margin:-14px 0 18px}
/* 通用区块 */
.section{max-width:1200px;margin:0 auto;padding:82px 24px}
.section.alt{max-width:none;background:#f1f5fb;border-top:1px solid #e8edf5;border-bottom:1px solid #e8edf5}
.section.alt>.sec-head,.section.alt>.feat-grid{max-width:1200px;margin-left:auto;margin-right:auto}
.sec-head{text-align:center;max-width:760px;margin:0 auto 42px}
.kicker{display:inline-block;color:#2563eb;background:#dbeafe;border-radius:999px;padding:5px 14px;font-size:11px;font-weight:700;letter-spacing:1px}
.kicker.light{color:#bfdbfe;background:rgba(255,255,255,.1)}
.sec-head h2{font-size:29px;margin:16px 0 12px;letter-spacing:-.4px}
.sec-head p{color:#64748b;font-size:13px;line-height:1.9;margin:0}
/* 五端卡片 */
.role-grid{display:grid;grid-template-columns:repeat(5,1fr);gap:14px}
.role-card{background:#fff;border:1px solid #e5eaf2;border-radius:13px;padding:20px 17px;transition:transform .22s,box-shadow .22s,border-color .22s;position:relative;overflow:hidden}
.role-card::before{content:"";position:absolute;top:0;left:0;right:0;height:3px;background:var(--accent)}
.role-card:hover{transform:translateY(-5px);box-shadow:0 16px 34px rgba(15,23,42,.1);border-color:var(--accent)}
.role-top{display:flex;align-items:center;justify-content:space-between}
.role-icon{width:40px;height:40px;border-radius:11px;background:var(--accent);color:#fff;display:grid;place-items:center;font-size:20px}
.role-no{font-size:9px;color:#94a3b8;letter-spacing:.6px}
.role-card h3{font-size:16px;margin:15px 0 7px}
.role-card p{font-size:11.5px;color:#64748b;line-height:1.7;margin:0 0 10px;min-height:39px}
.role-card ul{margin:0 0 8px;padding-left:15px;color:#475569;font-size:11.5px;line-height:1.9}
.role-btn{padding:0!important;height:auto!important;font-size:12px!important}
/* 功能卡 */
.feat-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:16px}
.feat{background:#fff;border:1px solid #e5eaf2;border-radius:13px;padding:22px 20px;transition:transform .22s,box-shadow .22s}
.feat:hover{transform:translateY(-4px);box-shadow:0 14px 30px rgba(15,23,42,.09)}
.feat-icon{width:42px;height:42px;border-radius:11px;background:var(--accent);color:#fff;display:grid;place-items:center;font-size:20px;margin-bottom:15px}
.feat h3{font-size:15px;margin:0 0 9px}
.feat p{font-size:12px;color:#64748b;line-height:1.85;margin:0 0 14px;min-height:66px}
.feat-rule{font-size:11px;color:#475569;background:#f8fafc;border:1px solid #eef2f7;border-radius:7px;padding:8px 10px;line-height:1.6}
.feat-rule span{color:var(--accent);font-weight:700;margin-right:7px}
/* 流程 */
.flow{display:grid;grid-template-columns:repeat(7,1fr);gap:9px;margin-top:8px}
.flow-step{background:#fff;border:1px solid #e5eaf2;border-radius:11px;padding:16px 12px;text-align:center;transition:border-color .2s}
.flow-step:hover{border-color:#2563eb}
.flow-num{width:31px;height:31px;border-radius:9px;background:#eff6ff;color:#2563eb;font-size:12px;font-weight:800;display:grid;place-items:center;margin:0 auto 11px}
.flow-step h4{font-size:13px;margin:0 0 7px}
.flow-step p{font-size:10.5px;color:#64748b;line-height:1.7;margin:0 0 9px;min-height:53px}
.owner{font-size:10px;color:#2563eb;background:#eff6ff;border-radius:999px;padding:3px 8px}
.flow-line{display:flex;justify-content:center;align-items:center;gap:12px;margin-top:26px;color:#94a3b8;font-size:11px}
.flow-line i{font-style:normal;color:#2563eb}
/* 规则带 */
.rule-band{background:linear-gradient(115deg,#0f172a,#1e3a8a);color:#fff;padding:64px 24px}
.rule-band-inner{max-width:1200px;margin:0 auto;display:grid;grid-template-columns:.9fr 1.1fr;gap:60px;align-items:center}
.rule-band h2{font-size:26px;line-height:1.5;margin:15px 0 12px}
.rule-band p{color:#bfdbfe;font-size:12px;line-height:1.9;margin:0}
.chips{display:flex;flex-wrap:wrap;gap:10px}
.chips span{background:rgba(255,255,255,.09);border:1px solid rgba(255,255,255,.18);border-radius:999px;padding:9px 16px;font-size:12px;color:#e2e8f0}
/* 演示入口 */
.cta{text-align:center}
.cta h2{font-size:27px;margin:16px 0 10px}
.cta>p{color:#64748b;font-size:13px}
.cta code{background:#e8edf5;border-radius:4px;padding:2px 6px;color:#2563eb;font-size:12px}
.acc-row{display:flex;justify-content:center;gap:10px;flex-wrap:wrap;margin:28px 0}
.acc{background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:12px 18px;min-width:120px;cursor:pointer;text-align:left;transition:all .2s;font-family:inherit}
.acc:hover{border-color:#2563eb;box-shadow:0 8px 20px rgba(37,99,235,.12);transform:translateY(-2px)}
.acc b{display:block;font-size:13px;color:#1f2937}
.acc code{background:none;padding:0;color:#94a3b8;font-size:11px;margin-top:4px;display:block}
.cta-btns{display:flex;justify-content:center;gap:10px}
.cta-foot{color:#94a3b8;font-size:11px;margin-top:18px}
/* 页脚 */
.footer{background:#0f172a;color:#94a3b8;padding:28px 24px;display:flex;justify-content:space-between;gap:16px;flex-wrap:wrap;max-width:none}
.footer>div{max-width:760px}
.footer b{display:block;color:#e2e8f0;font-size:13px;margin-bottom:7px}
.footer span{font-size:11px;line-height:1.8}
/* 响应式 */
@media(max-width:1100px){
  .role-grid{grid-template-columns:repeat(3,1fr)}
  .feat-grid{grid-template-columns:repeat(2,1fr)}
  .flow{grid-template-columns:repeat(4,1fr)}
  .stats-inner{grid-template-columns:repeat(3,1fr);row-gap:22px}
  .stat-item:nth-child(3){border-right:0}
}
@media(max-width:860px){
  .links{display:none}
  .hero-inner{grid-template-columns:1fr;padding-top:118px;gap:10px}
  .hero h1{font-size:34px}
  .hero-visual{padding:20px 0 10px}
  .rule-band-inner{grid-template-columns:1fr;gap:28px}
}
@media(max-width:600px){
  .section{padding:56px 18px}
  .role-grid,.feat-grid,.flow{grid-template-columns:1fr}
  .stats-inner{grid-template-columns:repeat(2,1fr)}
  .stat-item:nth-child(3){border-right:1px solid #eef2f7}
  .stat-item:nth-child(2n){border-right:0}
  .hero h1{font-size:28px}
  .lead{font-size:13px}
  .float-card{display:none}
  .flow-step p{min-height:0}
  .brand em{display:none}
}
</style>

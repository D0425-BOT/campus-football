<template>
<div class="page">
  <div class="card">
    <h3>报名 → 资格审核 → 名单报送审批</h3>
    <PageTip text="由主教练为本队球员代办资格申请与名单报送。名单须 11–20 人，经学院初审、学校复核后锁定；报名截止前可调整，学校退回后可修改并重新报送。" />
    <el-alert v-if="registrationClosed" type="warning" :closable="false" show-icon style="margin-bottom:12px">
      <template #title>该赛事报名已于 {{ regDeadlineText }} 截止，名单不能调整或报送</template>
    </el-alert>
    <div class="toolbar">
      <el-button v-if="can('qual.apply')" type="primary" @click="openApply">
        代球员提交资格申请
      </el-button>
      <el-button @click="loadAll">刷新</el-button>
      <span v-if="is('STUDENT') && qualStatus" class="muted">当前赛季 {{ qualStatus.season_name }}</span>
    </div>
  </div>

  <!-- 学院端：把学校发布的赛事转发给本院主教练（严格两级，学院不转发教练看不到） -->
  <div class="card" v-if="can('event.forward')">
    <h3>赛事报名转发</h3>
    <PageTip text="学校发布的赛事会先到这里。请确认后转发给本院主教练，主教练收到后才能为球员报名。转发只需一次。" />
    <el-table :data="forwardRows" border stripe size="small" empty-text="暂无待转发的赛事">
      <el-table-column prop="event_name" label="赛事" />
      <el-table-column prop="season_name" label="赛季" width="150" />
      <el-table-column prop="reg_deadline" label="报名截止" width="190" />
      <el-table-column label="状态" width="100">
        <template #default="{row}"><el-tag size="small" :type="row.forwarded ? 'success' : 'warning'">{{ row.forwarded ? '已转发' : '待转发' }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{row}">
          <el-button size="small" type="primary" :disabled="row.forwarded" @click="doForward(row)">
            {{ row.forwarded ? '已转发' : '转发给本院主教练' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <!-- 我的参赛资格：审核状态与报名资格按同一个赛季口径展示 -->
  <div class="card" v-if="is('STUDENT') && qualStatus">
    <h3>我的参赛资格</h3>
    <el-alert :type="qualAlertType" :closable="false" show-icon>
      <template #title>{{ qualStatus.season_name }} ｜ {{ qualStatus.status_text }}</template>
      <div style="line-height:1.7">
        {{ qualStatus.hint }}
        <span v-if="qualStatus.latest" class="muted">｜最近一次申请 {{ qualStatus.latest.apply_no }}（{{ qualStatus.latest.season_id }}）</span>
      </div>
    </el-alert>
  </div>

  <div class="card">
    <h3>资格审核（两级）</h3>
    <div class="toolbar">
      <el-select v-model="qualFilter.seasonId" style="width:180px" placeholder="全部赛季" @change="loadQuals">
        <el-option label="全部赛季" :value="0" />
        <el-option v-for="s in seasons" :key="s.id" :label="s.season_name" :value="Number(s.id)" />
      </el-select>
      <el-select v-model="qualFilter.collegeId" style="width:180px" placeholder="全部学院" @change="loadQuals">
        <el-option label="全部学院" :value="0" />
        <el-option v-for="c in colleges" :key="c.id" :label="c.college_name" :value="Number(c.id)" />
      </el-select>
      <template v-if="can('qual.schoolReview')">
        <el-button type="success" :disabled="!qualSelected.length" @click="batchReview(1)">批量通过</el-button>
        <el-button type="warning" :disabled="!qualSelected.length" @click="batchReview(2)">批量退回</el-button>
        <span class="muted">已选 {{ qualSelected.length }} 条</span>
      </template>
    </div>
    <el-table :data="quals" border stripe size="small" max-height="330" ref="qualTableRef"
              @selection-change="v => qualSelected = v">
      <el-table-column v-if="can('qual.schoolReview')" type="selection" width="45" />
      <el-table-column prop="apply_no" label="申请编号" width="150" />
      <el-table-column prop="student_name" label="学生" width="140" />
      <el-table-column prop="season_name" label="赛季" width="150" />
      <el-table-column prop="college_name" label="学院" width="160" />
      <el-table-column prop="review_status" label="学院初审" width="120">
        <template #default="{row}"><el-tag size="small" :type="stTag(row.review_status)">{{ stTxt(row.review_status) }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="school_review_status" label="学校复核" width="120">
        <template #default="{row}"><el-tag size="small" :type="stTag(row.school_review_status)">{{ stTxt(row.school_review_status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="250" v-if="can('qual.collegeReview') || can('qual.schoolReview')">
        <template #default="{row}">
          <template v-if="can('qual.collegeReview')">
            <template v-if="row.review_status === 0">
              <el-button size="small" text type="primary" @click="review(row, 'college', 1)">初审通过</el-button>
              <el-button size="small" text type="warning" @click="review(row, 'college', 2)">初审退回</el-button>
            </template>
            <span v-else class="muted">已初审</span>
          </template>
          <template v-if="can('qual.schoolReview')">
            <el-button v-if="row.review_status === 1 && row.school_review_status === 0"
                       size="small" text type="success" @click="review(row, 'school', 1)">学校复核</el-button>
            <span v-else class="muted">{{ row.review_status === 0 ? '待初审' : (row.review_status === 2 ? '初审退回' : '已复核') }}</span>
          </template>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <div class="card">
    <h3>名单报送与审批</h3>
    <div class="toolbar">
      <el-select v-model="teamId" style="width:220px" placeholder="选择队伍" :disabled="is('COACH')">
        <el-option v-for="t in teams" :key="t.id" :label="t.team_name" :value="t.id" />
      </el-select>
      <el-select v-model="eventId" style="width:200px" placeholder="选择赛事" @change="onEventChange">
        <el-option v-for="e in events" :key="e.id" :label="e.event_name" :value="e.id" />
      </el-select>
      <el-button @click="loadRoster">查看名单</el-button>
      <el-button v-if="can('reg.submit')" type="primary"
                 :disabled="!teamId || rosterLocked || registrationClosed" @click="submitReg">
        {{ registrationClosed ? '报名已截止' : (rosterLocked ? '名单已锁定' : '报送名单') }}
      </el-button>
      <span v-if="regDeadlineText" class="muted">报名截止 {{ regDeadlineText }}</span>
      <span class="muted">当前名单 {{ roster.length }} 人</span>
    </div>
    <el-table :data="roster" border stripe size="small" max-height="280">
      <el-table-column prop="jersey_no" label="球衣号" width="90" />
      <el-table-column prop="player_name" label="球员" width="160" />
      <el-table-column prop="account_no" label="学号" width="140" />
      <el-table-column prop="position" label="位置" width="110" />
      <el-table-column prop="locked" label="锁定" width="90">
        <template #default="{row}"><el-tag size="small" :type="row.locked ? 'info' : 'success'">{{ row.locked ? '已锁定' : '可编辑' }}</el-tag></template>
      </el-table-column>
    </el-table>
    <el-button v-if="can('roster.add')" style="margin-top:10px" size="small" @click="openAdd"
               :disabled="!teamId || rosterLocked || registrationClosed">
      {{ registrationClosed ? '报名已截止' : (rosterLocked ? '名单已锁定' : '添加球员') }}
    </el-button>
  </div>

  <div class="card">
    <h3>报送记录</h3>
    <el-table :data="regs" border stripe size="small">
      <el-table-column prop="reg_no" label="报送编号" width="160" />
      <el-table-column prop="team_name" label="队伍" />
      <el-table-column prop="event_name" label="赛事" width="230" />
      <el-table-column prop="roster_count" label="人数" width="90" />
      <el-table-column prop="school_review_status" label="学校审批" width="110">
        <template #default="{row}"><el-tag size="small" :type="stTag(row.school_review_status)">{{ stTxt(row.school_review_status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="180" v-if="can('reg.approve')">
        <template #default="{row}">
          <template v-if="row.school_review_status === 0">
            <el-button size="small" text type="success" @click="approve(row, 1)">通过</el-button>
            <el-button size="small" text type="danger" @click="approve(row, 2)">退回</el-button>
          </template>
          <span v-else class="muted">已审批</span>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <el-dialog v-if="can('qual.apply')" v-model="applyDlg" title="代球员提交参赛资格申请" width="560px">
    <div class="muted" style="margin-bottom:10px">勾选本队球员批量提交资格申请。已通过或待审的球员会自动跳过，被退回的可重新提交。</div>
    <el-table :data="applyCandidates" border stripe size="small" max-height="360" ref="applyTableRef"
              @selection-change="v => applySelected = v">
      <el-table-column type="selection" width="45" :selectable="row => !row.qual_passed" />
      <el-table-column prop="user_name" label="球员" width="140" />
      <el-table-column prop="account_no" label="学号" width="140" />
      <el-table-column prop="qual_status" label="资格状态" />
    </el-table>
    <template #footer>
      <el-button @click="applyDlg=false">取消</el-button>
      <el-button type="primary" :disabled="!applySelected.length" @click="doApply">
        提交（已选 {{ applySelected.length }} 人）
      </el-button>
    </template>
  </el-dialog>

  <el-dialog v-if="can('roster.add')" v-model="addDlg" title="添加球员到名单" width="560px">
    <el-form :model="addForm" label-width="110px">
      <el-form-item label="选择球员">
        <el-select v-model="addForm.user_ids" multiple filterable collapse-tags collapse-tags-tooltip
                   style="width:100%" placeholder="按姓名或学号搜索，可一次多选">
          <el-option v-for="p in players" :key="p.id" :value="p.id"
                     :label="p.user_name + '（' + p.account_no + '）· ' + p.qual_status"
                     :disabled="p.used">
            <span>{{ p.user_name }}（{{ p.account_no }}）</span>
            <span style="float:right;color:#909399;font-size:12px">{{ p.used ? '已在本赛事名单' : p.qual_status }}</span>
          </el-option>
        </el-select>
        <div class="muted" style="line-height:1.6">仅显示可添加的球员；已在本赛事名单中的球员不可再选。</div>
      </el-form-item>
      <el-form-item label="起始球衣号">
        <el-input v-model="addForm.jersey_no" placeholder="留空则从 1 起自动分配未占用的号码" />
      </el-form-item>
      <el-form-item label="位置"><el-input v-model="addForm.position" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="addDlg=false">取消</el-button><el-button type="primary" @click="doAdd">添加</el-button></template>
  </el-dialog>
</div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'
import { can, is, roleName } from '../utils/perm'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const quals = ref([]), regs = ref([]), roster = ref([]), teams = ref([])
const seasons = ref([]), colleges = ref([]), events = ref([]), players = ref([])
const qualFilter = reactive({ seasonId: 0, collegeId: 0 })
const qualSelected = ref([]), qualTableRef = ref()
const forwardRows = ref([])
const qualStatus = ref(null)
const qualAlertType = computed(() => {
  const st = qualStatus.value?.status
  return st === 'passed' ? 'success' : st === 'returned' ? 'error' : st === 'pending' ? 'warning' : 'info'
})
const teamId = ref(1), eventId = ref(null), seasonId = ref(null)
const applyDlg = ref(false), addDlg = ref(false), applyRef = ref()
// 教练代报名：候选球员来自本队学院的学生列表，批量勾选提交资格申请
const applyCandidates = ref([]), applySelected = ref([]), applyTableRef = ref()
const addForm = reactive({ user_ids: [], jersey_no: '', position: '中场' })
const stTxt = v => ({0:'待审',1:'通过',2:'退回'})[v] || '待审'
const stTag = v => ({0:'warning',1:'success',2:'danger'})[v] || 'warning'

// 报名截止：以赛事配置为准，留空表示不限制；前端只做提示，真正的拦截在后端。
const currentEvent = computed(() => events.value.find(e => Number(e.id) === Number(eventId.value)))
const regDeadlineText = computed(() => currentEvent.value?.reg_deadline || '')
const registrationClosed = computed(() => {
  const v = regDeadlineText.value
  if (!v) return false
  const t = new Date(String(v).replace(' ', 'T')).getTime()
  return Number.isFinite(t) && t < Date.now()
})
// 名单锁定只看报送记录：学校通过=锁定；学校退回后 approve_status=2，可继续调整并重新报送。
const rosterReg = computed(() => regs.value.find(r =>
  Number(r.team_id) === Number(teamId.value) && Number(r.event_id) === Number(eventId.value)))
const rosterLocked = computed(() => {
  const r = rosterReg.value
  return !!r && (Number(r.locked) === 1 || Number(r.school_review_status) === 1)
})

async function loadMeta() {
  // 赛季动态加载；赛事只取「已发布」的（学校端配置页才看得到草稿）
  const [sd, ed, cd] = await Promise.all([
    request.get('/data/d08_season', { params: { size: 200 } }),
    request.get('/m03/published-events'),
    request.get('/data/d04_college', { params: { size: 100 }, silent: true }).catch(() => ({ rows: [] }))
  ])
  seasons.value = (sd?.rows || []).filter(s => Number(s.status) === 1)
  if (!seasons.value.length) seasons.value = sd?.rows || []
  colleges.value = cd?.rows || []
  events.value = Array.isArray(ed) ? ed : (ed?.rows || [])
  // 教练端队伍锁定为本队（scope_id），不显示其它队伍下拉
  if (is('COACH') && auth.user?.scope_id) teamId.value = Number(auth.user.scope_id)
  if (!eventId.value && events.value.length) {
    eventId.value = events.value[0].id
    seasonId.value = events.value[0].season_id
  } else if (eventId.value) {
    const cur = events.value.find(e => e.id === eventId.value)
    seasonId.value = cur?.season_id ?? seasonId.value
  }
}
async function loadForwardable() {
  if (!can('event.forward')) return
  try { forwardRows.value = await request.get('/m03/forwardable-events') || [] }
  catch (e) { forwardRows.value = [] }
}
async function doForward(row) {
  const r = await request.post('/m03/event/forward', { event_id: row.id })
  ElMessage.success(r?.tip || '已转发给本院主教练')
  await loadForwardable()
}
async function loadQualStatus() {
  try {
    qualStatus.value = await request.get('/m03/qualification-status', { params: { eventId: eventId.value } }) || null
  } catch (e) { qualStatus.value = null }
}
async function loadPlayers() {
  try {
    players.value = await request.get('/m03/eligible-players', { params: { eventId: eventId.value } }) || []
  } catch (e) { players.value = [] }
}
async function onEventChange() {
  const cur = events.value.find(e => e.id === eventId.value)
  seasonId.value = cur?.season_id ?? null
  if (is('STUDENT')) await loadQualStatus()
  await loadRoster()
}
async function loadQuals() {
  const q = await request.get('/m03/qualifications', {
    params: { seasonId: qualFilter.seasonId || 0, collegeId: qualFilter.collegeId || 0 }
  })
  quals.value = q || []
  qualSelected.value = []
  qualTableRef.value?.clearSelection?.()
}
async function loadAll() {
  await loadMeta()
  await loadForwardable()
  const [r, t] = await Promise.all([
    request.get('/m03/registrations'),
    request.get('/data/d05_team', { params: { size: 100 } })
  ])
  regs.value = r || []; teams.value = t?.rows || []
  await loadQuals()
  if (is('STUDENT')) await loadQualStatus()
  await loadRoster()
}
async function loadRoster() {
  const [r] = await Promise.allSettled([
    request.get('/m03/roster', { params: { teamId: teamId.value, eventId: eventId.value } }),
    can('roster.add') ? loadPlayers() : Promise.resolve()
  ])
  roster.value = r.status === 'fulfilled' ? (r.value || []) : []
}
function openAdd() {
  if (registrationClosed.value) { ElMessage.warning('报名已截止，不能再添加球员'); return }
  if (rosterLocked.value) { ElMessage.warning('名单已锁定，如需调整请联系学校退回名单'); return }
  addForm.user_ids = []; addForm.jersey_no = ''; addForm.position = '中场'
  loadPlayers()
  addDlg.value = true
}
async function review(row, stage, status) {
  await request.post('/m03/qualification/' + (stage === 'college' ? 'college-review' : 'school-review'),
                     { id: row.id, status })
  ElMessage.success('审核完成'); loadAll()
}
async function batchReview(status) {
  const rows = qualSelected.value || []
  if (!rows.length) { ElMessage.warning('请先勾选要复核的申请'); return }
  const skipped = rows.filter(r => Number(r.review_status) !== 1 || Number(r.school_review_status) !== 0).length
  const action = status === 1 ? '通过' : '退回'
  try {
    await ElMessageBox.confirm(
      `将对选中的 ${rows.length} 条资格申请批量${action}。`
      + (skipped ? `其中 ${skipped} 条因未初审或已复核会被自动跳过。` : '')
      + '确认继续？',
      `批量${action}资格申请`,
      { type: 'warning', confirmButtonText: `确认${action}`, cancelButtonText: '取消' }
    )
  } catch (e) { return }
  try {
    const r = await request.post('/m03/qualification/school-review-batch', {
      ids: rows.map(x => x.id), status
    })
    if (Number(r?.skipped || 0) + Number(r?.failed || 0) > 0)
      ElMessage.warning(r?.msg || '批量复核完成，部分记录已跳过')
    else
      ElMessage.success(r?.msg || `批量${action}完成`)
    await loadAll()
  } catch (e) { /* 接口异常已由请求层统一提示 */ }
}
async function submitReg() {
  if (registrationClosed.value) { ElMessage.warning('报名已截止，不能再报送名单'); return }
  if (rosterLocked.value) { ElMessage.warning('名单已锁定，如需调整请联系学校退回名单'); return }
  if (roster.value.length < 11 || roster.value.length > 20) {
    ElMessage.warning(`名单须 11–20 人才能报送，当前 ${roster.value.length} 人`)
    return
  }
  await request.post('/m03/registration/submit', { team_id: teamId.value, event_id: eventId.value, season_id: seasonId.value })
  ElMessage.success('名单报送成功'); loadAll()
}
async function approve(row, status) {
  await request.post('/m03/registration/approve', { id: row.id, status })
  ElMessage.success('审批完成'); loadAll()
}
async function openApply() {
  if (!eventId.value) { ElMessage.warning('请先选择已发布的赛事'); return }
  applySelected.value = []
  await loadPlayers()
  // 已通过/待审、以及已被别的队伍申报的球员都不可勾选，避免教练看到别队审核细节或重复申报
  applyCandidates.value = (players.value || []).map(p => ({
    ...p,
    qual_passed: /资格已通过|资格待审|已被其他队伍申报/.test(p.qual_status || '')
  }))
  applyDlg.value = true
}
async function doApply() {
  if (!applySelected.value.length) { ElMessage.warning('请至少勾选一名球员'); return }
  let ok = 0
  const failed = []
  for (const p of applySelected.value) {
    try {
      await request.post('/m03/qualification/apply', {
        user_id: p.id, team_id: teamId.value, event_id: eventId.value,
        physical_ok: 1, insurance_ok: 1
      })
      ok++
    } catch (e) {
      failed.push(`${p.user_name || ('#' + p.id)}：${e?.msg || e?.message || '提交失败'}`)
    }
  }
  applyDlg.value = false
  if (!failed.length) ElMessage.success(`已为 ${ok} 名球员提交资格申请`)
  else ElMessage.warning(`成功 ${ok} 名，失败 ${failed.length} 名：${failed.slice(0, 2).join('；')}`)
  await loadAll()
}
async function doAdd() {
  if (registrationClosed.value) { ElMessage.warning('报名已截止，不能再添加球员'); return }
  if (rosterLocked.value) { ElMessage.warning('名单已锁定，不能再添加球员'); return }
  const ids = Array.isArray(addForm.user_ids) ? addForm.user_ids : []
  if (!ids.length) { ElMessage.warning('请至少选择一名球员'); return }
  if (!teamId.value) { ElMessage.warning('请先选择本院队伍'); return }
  if (roster.value.length + ids.length > 20) {
    ElMessage.warning(`名单上限 20 人，当前 ${roster.value.length} 人，本次最多再添加 ${20 - roster.value.length} 人`)
    return
  }
  let start = 0
  if (addForm.jersey_no !== '' && addForm.jersey_no != null) {
    start = Number(addForm.jersey_no)
    if (!Number.isInteger(start) || start < 1 || start > 99) {
      ElMessage.warning('起始球衣号须为 1–99 的整数，或留空自动分配')
      return
    }
  }
  const used = new Set(roster.value.map(r => String(r.jersey_no)))
  let cursor = start > 0 ? start : 1
  const allocJersey = () => {
    while (cursor <= 99 && used.has(String(cursor))) cursor++
    if (cursor > 99) return null
    const v = cursor++
    used.add(String(v))
    return v
  }
  let ok = 0
  const failed = []
  for (const uid of ids) {
    const jersey = allocJersey()
    if (jersey == null) { failed.push('球衣号 1–99 已用尽'); break }
    try {
      await request.post('/m03/roster/add', {
        user_id: uid, jersey_no: jersey, position: addForm.position || '中场',
        team_id: teamId.value, event_id: eventId.value, season_id: seasonId.value
      })
      ok++
    } catch (e) {
      failed.push(`球员 #${uid}：${e?.msg || e?.message || '添加失败'}`)
    }
  }
  addDlg.value = false
  addForm.user_ids = []
  await loadRoster()
  if (!failed.length) ElMessage.success(`已添加 ${ok} 名球员`)
  else ElMessage.warning(`成功 ${ok} 名，失败 ${failed.length} 名：${failed.slice(0, 2).join('；')}`)
}
onMounted(loadAll)
</script>

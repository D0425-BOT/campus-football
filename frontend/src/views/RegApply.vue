<template>
<div class="page">
  <div class="card">
    <h3>报名 → 资格审核 → 名单报送审批</h3>
    <PageTip text="名单须 11–20 人，经学院初审、学校复核后锁定。报名截止前可调整名单；学校退回后可修改并重新报送。" />
    <el-alert v-if="registrationClosed" type="warning" :closable="false" show-icon style="margin-bottom:12px">
      <template #title>该赛事报名已于 {{ regDeadlineText }} 截止，名单不能调整或报送</template>
    </el-alert>
    <div class="toolbar">
      <el-button v-if="can('qual.apply')" type="primary"
                 :disabled="qualStatus && qualStatus.can_apply === false"
                 @click="applyDlg = true">
        {{ qualStatus && qualStatus.can_apply === false ? '资格申请已提交（不可重复）' : (canResubmit ? '重新提交参赛资格申请' : '提交参赛资格申请') }}
      </el-button>
      <el-button @click="loadAll">刷新</el-button>
      <span v-if="is('STUDENT') && qualStatus" class="muted">当前赛季 {{ qualStatus.season_name }}</span>
    </div>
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
    <el-table :data="quals" border stripe size="small" max-height="330">
      <el-table-column prop="apply_no" label="申请编号" width="150" />
      <el-table-column prop="student_name" label="学生" width="140" />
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
      <el-select v-model="teamId" style="width:220px" placeholder="选择队伍">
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

  <el-dialog v-if="can('qual.apply')" v-model="applyDlg" title="提交参赛资格申请" width="480px">
    <el-form :model="applyForm" ref="applyRef" label-width="110px" :rules="applyRules">
      <el-form-item label="赛季" prop="season_id">
        <el-select v-model="applyForm.season_id" style="width:100%" placeholder="选择赛季">
          <el-option v-for="s in seasons" :key="s.id" :label="s.season_name" :value="s.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="体检合格" prop="physical_ok">
        <el-select v-model="applyForm.physical_ok"><el-option label="合格" :value="1"/><el-option label="不合格" :value="0"/></el-select>
      </el-form-item>
      <el-form-item label="保险有效" prop="insurance_ok">
        <el-select v-model="applyForm.insurance_ok"><el-option label="有效" :value="1"/><el-option label="过期" :value="0"/></el-select>
      </el-form-item>
    </el-form>
    <template #footer><el-button @click="applyDlg=false">取消</el-button><el-button type="primary" @click="doApply">提交</el-button></template>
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
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { can, is, roleName } from '../utils/perm'

const quals = ref([]), regs = ref([]), roster = ref([]), teams = ref([])
const seasons = ref([]), events = ref([]), players = ref([])
const qualStatus = ref(null)
const qualAlertType = computed(() => {
  const st = qualStatus.value?.status
  return st === 'passed' ? 'success' : st === 'returned' ? 'error' : st === 'pending' ? 'warning' : 'info'
})
const teamId = ref(1), eventId = ref(null), seasonId = ref(null)
const applyDlg = ref(false), addDlg = ref(false), applyRef = ref()
const applyForm = reactive({ season_id: null, physical_ok: 1, insurance_ok: 1 })
const applyRules = {
  season_id:[{required:true,message:'请选择赛季',trigger:'change'}],
  physical_ok:[{required:true,message:'请选择',trigger:'change'}],
  insurance_ok:[{required:true,message:'请选择',trigger:'change'}]
}
const addForm = reactive({ user_ids: [], jersey_no: '', position: '中场' })
// 初审或复核退回后，允许复用原申请重新提交（后端有则更新、无则新增）
const canResubmit = computed(() => quals.value.some(q =>
  Number(q.review_status) === 2 || Number(q.school_review_status) === 2))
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
  // 赛季与赛事动态加载：只显示进行中赛季、正常状态赛事
  const [sd, ed] = await Promise.all([
    request.get('/data/d08_season', { params: { size: 200 } }),
    request.get('/data/d10_event', { params: { size: 200 } })
  ])
  seasons.value = (sd?.rows || []).filter(s => Number(s.status) === 1)
  if (!seasons.value.length) seasons.value = sd?.rows || []
  events.value = (ed?.rows || []).filter(e => Number(e.status) === 1)
  if (!events.value.length) events.value = ed?.rows || []
  if (!applyForm.season_id && seasons.value.length) applyForm.season_id = seasons.value[0].id
  if (!eventId.value && events.value.length) {
    eventId.value = events.value[0].id
    seasonId.value = events.value[0].season_id
  } else if (eventId.value) {
    const cur = events.value.find(e => e.id === eventId.value)
    seasonId.value = cur?.season_id ?? seasonId.value
  }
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
async function loadAll() {
  await loadMeta()
  const [q, r, t] = await Promise.all([
    request.get('/m03/qualifications'), request.get('/m03/registrations'),
    request.get('/data/d05_team', { params: { size: 100 } })
  ])
  quals.value = q || []; regs.value = r || []; teams.value = t?.rows || []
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
async function doApply() {
  await applyRef.value.validate(async ok => {
    if (!ok) return
    const r = await request.post('/m03/qualification/apply', {
      ...applyForm, event_id: eventId.value,
      physical_ok: applyForm.physical_ok,
      insurance_ok: applyForm.insurance_ok
    })
    ElMessage.success(r?.tip || '申请已提交'); applyDlg.value = false; loadAll()
  })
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

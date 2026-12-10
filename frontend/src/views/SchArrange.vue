<template>
<div class="page">
  <div class="card">
    <h3>抽签编排 → 赛程发布 → 裁判指派</h3>
    <div class="toolbar">
      <el-select v-model="eventId" style="width:290px" placeholder="选择赛事" @change="onEventChange">
        <el-option v-for="e in events" :key="e.id"
                   :label="e.event_name + (Number(e.publish_status) !== 1 ? '（草稿·未发布）' : '')" :value="e.id" />
      </el-select>
      <el-button v-if="can('event.publish')" type="warning" :disabled="!eventDraft" @click="publishEvent">
        {{ eventDraft ? '发布赛事（开放报名）' : '赛事已开放报名' }}
      </el-button>
      <el-button v-if="can('event.publish') && !eventDraft" type="danger" plain @click="cancelPublishEvent">
        撤销发布
      </el-button>
      <el-date-picker v-model="startDate" type="date" value-format="YYYY-MM-DD" placeholder="起始日期" style="width:170px"/>
      <el-button v-if="can('sch.draw')" type="primary" @click="draw">一键抽签编排</el-button>
      <el-button v-if="can('sch.publish')" type="success" :disabled="!draftCount" @click="publish">发布赛程（校验冲突）</el-button>
      <span v-if="can('sch.publish') && !draftCount && rows.length" class="muted">已全部发布</span>
      <el-button @click="refreshAll">刷新</el-button>
    </div>
    <p class="muted" style="margin:6px 0 0">抽签会跳过已经排过的对阵，只给新加入的队伍补排；新生成的场次是草稿，确认无误后再点「发布赛程」。</p>
  </div>

  <div class="card" v-if="can('sch.draw')">
    <h3>参赛队伍</h3>
    <div class="toolbar">
      <el-select v-model="groupNo" style="width:150px" placeholder="小组">
        <el-option v-for="g in ['A','B','C','D']" :key="g" :label="g + ' 组'" :value="g" />
      </el-select>
      <span class="muted">已入组 {{ inGroupCount }} 支，共 {{ groupRows.length }} 支已通过审核</span>
      <el-button @click="loadGroups">刷新队伍</el-button>
    </div>
    <el-table :data="groupRows" border stripe size="small" max-height="260">
      <el-table-column prop="team_name" label="队伍" />
      <el-table-column prop="college_name" label="学院" width="150" />
      <el-table-column label="当前分组" width="120">
        <template #default="{row}">
          <el-tag v-if="row.group_id" size="small" type="success">{{ row.group_no }} 组</el-tag>
          <el-tag v-else size="small" type="info">未加入</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{row}">
          <el-button v-if="!row.group_id" size="small" text type="primary" @click="doGroupAdd(row)">加入</el-button>
          <el-button v-else size="small" text type="danger" @click="doGroupRemove(row)">移出</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div v-if="!groupRows.length" class="empty-guide">
      这次比赛还没有参赛队。先让队伍通过报名审核，再把它们加进来。
      <el-button link type="primary" size="small" @click="$router.push('/reg/apply')">去报名审核 →</el-button>
    </div>
  </div>

  <div class="card" v-if="can('sch.validate')">
    <h3>冲突校验</h3>
    <el-form :inline="true" :model="check">
      <el-form-item label="场地"><el-select v-model="check.venue_id" style="width:130px">
        <el-option v-for="v in venues" :key="v.id" :label="v.venue_name" :value="v.id" /></el-select></el-form-item>
      <el-form-item label="主队"><el-select v-model="check.home_team_id" style="width:150px">
        <el-option v-for="t in teams" :key="t.id" :label="t.team_name" :value="t.id" /></el-select></el-form-item>
      <el-form-item label="客队"><el-select v-model="check.away_team_id" style="width:150px">
        <el-option v-for="t in teams" :key="t.id" :label="t.team_name" :value="t.id" /></el-select></el-form-item>
      <el-form-item label="开赛时间"><el-input v-model="check.match_time" style="width:200px" placeholder="2026-03-07 14:00:00" /></el-form-item>
      <el-form-item><el-button @click="doCheck">校验</el-button></el-form-item>
    </el-form>
    <p class="muted" style="margin:2px 0 8px">选好场地和对阵后：已在赛程表里的场次会直接带入该场时间；新对阵则填入从起始日期算起的最早可用时间。也可以手动修改。</p>
    <div v-if="checked" :class="errors.length ? 'rule-tip' : 'ok-tip'">
      <b v-if="!errors.length">✓ 检查通过，可以编排</b>
      <div v-else><b>✗ 发现 {{ errors.length }} 条冲突，编排会被拦下：</b>
        <div v-for="(e,i) in errors" :key="i">· {{ e }}</div></div>
    </div>
  </div>

  <div class="card">
    <h3>赛程表</h3>
    <el-table :data="rows" border stripe size="small" max-height="380">
      <el-table-column prop="match_no" label="场次编号" width="140" />
      <el-table-column prop="home_name" label="主队" />
      <el-table-column prop="away_name" label="客队" />
      <el-table-column prop="venue_name" label="场地" width="150" />
      <el-table-column prop="match_time" label="开赛时间" width="180" />
      <el-table-column prop="round_no" label="轮次" width="80" />
      <el-table-column prop="publish_status" label="发布" width="100">
        <template #default="{row}"><el-tag size="small" :type="row.publish_status ? 'success' : 'info'">{{ row.publish_status ? '已发布' : '草稿' }}</el-tag></template>
      </el-table-column>
    </el-table>
  </div>

  <div class="card" v-if="can('sch.assign')">
    <h3>裁判指派（一键自动分配）</h3>
    <div class="toolbar">
      <el-input v-model="assignKeyword" placeholder="筛选场次 / 队伍 / 场地" clearable style="width:230px" :prefix-icon="Search" />
      <el-select v-model="assignFilter" style="width:150px">
        <el-option label="仅看待指派" value="pending" />
        <el-option label="全部赛程" value="all" />
        <el-option label="仅看已指派" value="assigned" />
      </el-select>
      <el-button type="primary" :loading="assigning" :disabled="!pendingSelection.length" @click="openAutoAssign">
        一键指派<span v-if="selectedMatches.length">（{{ selectedMatches.length }}）</span>
      </el-button>
      <el-button @click="load" :loading="loading">刷新</el-button>
      <span class="muted">共 {{ pendingRows.length }} 场｜待指派 {{ pendingOnly.length }} 场｜已选 {{ selectedMatches.length }} 场</span>
    </div>
    <p class="muted" style="margin:4px 0 10px">
      按赛制配足裁判：十一人制每场 3 人（1 主裁 + 2 助理裁判），五人制每场 1 人（主裁）。当前赛事每场应派
      <b>{{ requiredRefs }}</b> 人；已有裁判的场次只补缺口，不在同场重复指派。同日两场间隔 ≥ 90 分钟，按负载优先选最空闲的裁判。
    </p>
    <el-table ref="pendingTable" :data="filteredPending" border stripe size="small" max-height="330"
              row-key="match_id" @selection-change="onSelectionChange" empty-text="当前筛选条件下没有赛程">
      <el-table-column type="selection" width="46" :selectable="row => row.pending" />
      <el-table-column prop="match_no" label="场次" width="170" />
      <el-table-column label="对阵" min-width="180">
        <template #default="{row}">{{ row.home_name || '—' }} vs {{ row.away_name || '—' }}</template>
      </el-table-column>
      <el-table-column prop="match_time" label="开赛时间" width="180" />
      <el-table-column prop="venue_name" label="场地" width="130" />
      <el-table-column label="裁判" width="90">
        <template #default="{row}">{{ row.assigned_count || 0 }}/{{ row.required_count || requiredRefs }}</template>
      </el-table-column>
      <el-table-column prop="round_no" label="轮次" width="70" />
      <el-table-column label="指派状态" width="160">
        <template #default="{row}">
          <el-tag v-if="row.assigned" size="small" :type="row.assign_status === 1 ? 'success' : row.assign_status === 2 ? 'warning' : 'info'">
            {{ row.status_text }} · {{ row.main_referee_no }}
          </el-tag>
          <el-tag v-else size="small" type="danger" plain>待指派</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="提示 / 来源" min-width="190">
        <template #default="{row}">
          <span v-if="row.blocked?.length" class="warn-text">{{ row.blocked.join('；') }}</span>
          <span v-else-if="row.batch_no" class="muted">批次 {{ row.batch_no }}</span>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
    </el-table>
    <p class="muted" style="margin-top:8px">
      勾选行 = 只指派勾选的场次；不勾选 = 指派当前筛选结果里的全部待指派场次。已指派行不可勾选，避免重复指派。
    </p>

    <h4 style="margin-top:18px">已指派记录</h4>
    <el-table :data="assigns" border stripe size="small" max-height="260" empty-text="暂无指派记录">
      <el-table-column prop="match_no" label="场次" width="170" />
      <el-table-column prop="referee_no" label="裁判" width="110" />
      <el-table-column prop="referee_name" label="姓名" width="120" />
      <el-table-column prop="role_text" label="角色" width="110" />
      <el-table-column prop="match_time" label="开赛时间" width="180" />
      <el-table-column prop="venue_name" label="场地" width="130" />
      <el-table-column label="状态" width="100">
        <template #default="{row}">
          <el-tag size="small" :type="row.assign_status === 1 ? 'success' : row.assign_status === 2 ? 'warning' : 'info'">{{ row.status_text }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="来源批次" min-width="150">
        <template #default="{row}"><span class="muted">{{ row.batch_no || '手动 / 历史指派' }}</span></template>
      </el-table-column>
    </el-table>

    <el-collapse style="margin-top:14px">
      <el-collapse-item title="单场手动补派 / 改派（可选）" name="manual">
        <div class="toolbar">
          <el-select v-model="assignForm.match_id" placeholder="选择比赛" style="width:300px">
            <el-option v-for="m in rows" :key="m.id" :label="m.match_no + ' ' + m.home_name + ' vs ' + m.away_name" :value="m.id" />
          </el-select>
          <el-select v-model="assignForm.referee_id" placeholder="选择裁判" style="width:140px">
            <el-option v-for="r in referees" :key="r.id" :label="r.referee_no" :value="r.id" />
          </el-select>
          <el-select v-model="assignForm.role_type" placeholder="执裁角色" style="width:130px">
            <el-option v-for="r in manualRoles" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
          <el-button type="primary" :loading="assigning" @click="doAssign">指派</el-button>
        </div>
        <p class="muted" style="margin-top:6px">
          本赛事每场应派 {{ requiredRefs }} 名裁判。仅用于个别场次补派；人数已满、同一裁判已在本场或同日连执时会被拦下，需先走改派流程。
        </p>
      </el-collapse-item>
    </el-collapse>
  </div>

  <!-- 一键指派结果反馈：逐条成功 / 跳过 / 失败明细 + 批次号 -->
  <el-dialog v-model="resultDialog" title="一键指派结果" width="760px">
    <div v-if="assignResult">
      <el-alert :type="assignResult.failed ? 'warning' : 'success'" :closable="false" show-icon>
        {{ assignResult.msg }}
      </el-alert>
      <div class="res-summary">
        <span>成功 <b class="ok">{{ assignResult.assigned }}</b></span>
        <span>跳过 <b>{{ assignResult.skipped }}</b></span>
        <span>失败 <b class="bad">{{ assignResult.failed }}</b></span>
        <span>批次 <code>{{ assignResult.batch }}</code></span>
      </div>
      <p class="muted" style="margin:6px 0 10px">
        赛事「{{ assignResult.event_name }}」｜{{ assignResult.rule?.role }}（每场 {{ assignResult.rule?.required }} 人）｜同日连执 ≥ {{ assignResult.rule?.gap_minutes }} 分钟
        ｜同日上限 {{ assignResult.rule?.daily_limit }}｜确认截止 {{ assignResult.rule?.confirm_hours }} 小时。
        批次号已写入每条指派记录，可按批次追溯。
      </p>
      <el-table :data="assignResult.items" border stripe size="small" max-height="300">
        <el-table-column prop="match_no" label="场次" width="170" />
        <el-table-column prop="match_time" label="开赛时间" width="175" />
        <el-table-column label="结果" width="90">
          <template #default="{row}">
            <el-tag size="small" :type="row.status === 'assigned' ? 'success' : row.status === 'skipped' ? 'info' : row.status === 'partial' ? 'warning' : 'danger'">
              {{ row.status === 'assigned' ? '已指派' : row.status === 'skipped' ? '跳过' : row.status === 'partial' ? '部分完成' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="裁判" min-width="140">
          <template #default="{row}">{{ row.referee_no || '—' }}</template>
        </el-table-column>
        <el-table-column label="说明" min-width="210">
          <template #default="{row}">
            <span :class="row.status === 'failed' ? 'bad' : ''">{{ row.reason || (row.status === 'assigned' ? '指派成功，状态待确认' : '—') }}</span>
          </template>
        </el-table-column>
      </el-table>
      <p v-if="assignResult.warnings?.length" class="muted" style="margin-top:8px">{{ assignResult.warnings.join('；') }}</p>
    </div>
    <template #footer><el-button type="primary" @click="resultDialog = false">知道了</el-button></template>
  </el-dialog>
</div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'
import { can, is } from '../utils/perm'
import { Search } from '@element-plus/icons-vue'

const eventId = ref(null), seasonId = ref(null), startDate = ref('2026-04-01')
const rows = ref([]), assigns = ref([]), teams = ref([]), venues = ref([]), referees = ref([]), events = ref([])
const groupRows = ref([]), groupNo = ref('A')
const inGroupCount = computed(() => groupRows.value.filter(r => r.group_id).length)
const checked = ref(false), errors = ref([])
function tomorrow() {
  const d = new Date(); d.setDate(d.getDate() + 1)
  const p = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} 14:00:00`
}
const check = reactive({ venue_id: 1, home_team_id: 1, away_team_id: 2, match_time: tomorrow(), slot_minutes: 90, referee_id: 0, self_id: 0 })
const assignForm = reactive({ match_id: null, referee_id: 1, role_type: 1 })
// 一键指派工作台
const pendingRows = ref([]), selectedMatches = ref([]), pendingTable = ref(null)
const assignKeyword = ref(''), assignFilter = ref('pending')
const assignResult = ref(null), resultDialog = ref(false), assigning = ref(false), loading = ref(false)
const filteredPending = computed(() => {
  const kw = assignKeyword.value.trim().toLowerCase()
  return pendingRows.value.filter(r => {
    if (assignFilter.value === 'pending' && !r.pending) return false
    if (assignFilter.value === 'assigned' && !r.assigned) return false
    if (!kw) return true
    return [r.match_no, r.home_name, r.away_name, r.venue_name, r.main_referee_no]
      .some(v => String(v ?? '').toLowerCase().includes(kw))
  })
})
const pendingOnly = computed(() => pendingRows.value.filter(r => r.pending))
const pendingSelection = computed(() => filteredPending.value.filter(r => r.pending))
function onSelectionChange(rows) { selectedMatches.value = rows || [] }
const draftCount = computed(() => rows.value.filter(r => !r.publish_status).length)
// 当前选中赛事是否仍是草稿（未开放报名）——草稿才能点「发布赛事」
const eventDraft = computed(() => {
  const cur = events.value.find(e => e.id === eventId.value)
  return cur ? Number(cur.publish_status) !== 1 : false
})
// 当前赛事赛制决定每场应派裁判人数与可选执裁角色
const currentEvent = computed(() => events.value.find(e => e.id === eventId.value) || null)
const eventType = computed(() => Number(currentEvent.value?.event_type || 0))
const requiredRefs = computed(() => eventType.value === 1 ? 3 : eventType.value === 2 ? 1 : '—')
const manualRoles = computed(() => eventType.value === 2
  ? [{ value: 1, label: '主裁' }]
  : [{ value: 1, label: '主裁' }, { value: 2, label: '助理裁判' }])

async function loadEvents() {
  const d = await request.get('/data/d10_event', { params: { size: 200 } })
  events.value = (d?.rows || []).filter(e => Number(e.status) === 1) // 只显示正常状态的赛事
  if (!events.value.length) return
  // 当前选中项若已停用/被删，自动切到第一个可用赛事
  if (!events.value.some(e => e.id === eventId.value)) {
    eventId.value = events.value[0].id
    seasonId.value = events.value[0].season_id
  } else {
    const cur = events.value.find(e => e.id === eventId.value)
    seasonId.value = cur?.season_id ?? seasonId.value
  }
}
function onEventChange() {
  const cur = events.value.find(e => e.id === eventId.value)
  seasonId.value = cur?.season_id ?? null
  selectedMatches.value = []; pendingTable.value?.clearSelection(); assignResult.value = null
  assignForm.role_type = 1
  load(); loadGroups()
}

async function loadGroups() {
  if (!eventId.value) { groupRows.value = []; return }
  groupRows.value = await request.get('/m04/group/teams', { params: { eventId: eventId.value } }) || []
}
async function doGroupAdd(row) {
  await request.post('/m04/group/add', { event_id: eventId.value, group_no: groupNo.value, team_id: row.team_id })
  ElMessage.success('已加入分组'); await loadGroups()
}
async function doGroupRemove(row) {
  await request.post('/m04/group/remove', { event_id: eventId.value, team_id: row.team_id })
  ElMessage.success('已移出分组'); await loadGroups()
}
async function load() {
  if (!eventId.value) await loadEvents()
  if (!eventId.value) { rows.value = []; return }
  loading.value = true
  try {
    const results = await Promise.allSettled([
      request.get('/m04/schedules', { params: { eventId: eventId.value } }),
      request.get('/m04/assigns', { params: { eventId: eventId.value } }),
      request.get('/data/d05_team', { params: { size: 100 } }),
      request.get('/data/d06_venue', { params: { size: 100 } }),
      request.get('/data/d07_referee', { params: { size: 100 } }),
      request.get('/m04/assign-pending', { params: { eventId: eventId.value } })
    ])
    const val = i => results[i].status === 'fulfilled' ? results[i].value : null
    const s = val(0), a = val(1), t = val(2), v = val(3), r = val(4), p = val(5)
    rows.value = s || []; assigns.value = a || []
    teams.value = t?.rows || []; venues.value = v?.rows || []; referees.value = r?.rows || []
    pendingRows.value = p || []
    selectedMatches.value = selectedMatches.value.filter(x =>
      pendingRows.value.some(p2 => p2.match_id === x.match_id && p2.pending))
  } finally { loading.value = false }
}
/** 选好场地/对阵后，按页面起始日期自动填入最早可用开赛时间 */
async function suggestMatchTime() {
  if (!check.venue_id || !check.home_team_id || !check.away_team_id) return
  if (check.home_team_id === check.away_team_id) return
  try {
    const r = await request.post('/m04/suggest-time', {
      event_id: eventId.value,
      venue_id: check.venue_id,
      home_team_id: check.home_team_id,
      away_team_id: check.away_team_id,
      start_date: startDate.value
    })
    if (r?.match_time) {
      check.match_time = r.match_time
      check.self_id = Number(r.match_id || 0)   // 已有场次：校验时排除自身，否则新场次传 0
      checked.value = false
    }
  } catch (e) { /* 推荐失败不覆盖用户手填时间 */ }
}
watch(() => [check.venue_id, check.home_team_id, check.away_team_id, startDate.value], suggestMatchTime)
async function doCheck() { errors.value = await request.post('/m04/validate', { ...check }) || []; checked.value = true }
async function draw() {
  const r = await request.post('/m04/draw', { event_id: eventId.value, season_id: seasonId.value, start_date: startDate.value })
  ElMessage.success(r.msg); load()
}
async function publish() {
  const r = await request.post('/m04/publish', { event_id: eventId.value })
  ElMessage.success(r.msg); load()
}
/** 发布赛事：草稿 → 开放报名，先通知各学院管理员，由学院转发给本院主教练 */
async function publishEvent() {
  const cur = events.value.find(e => e.id === eventId.value)
  try {
    await ElMessageBox.confirm(`确认发布「${cur?.event_name || '该赛事'}」？发布后将开放报名，先通知各学院管理员，再由学院转发给本院主教练。`, '发布赛事', { type: 'warning' })
  } catch { return }
  const r = await request.post('/m03/event/publish', { event_id: eventId.value })
  ElMessage.success(r?.tip || '赛事已发布，已通知各学院')
  await loadEvents() // 刷新下拉里的「草稿·未发布」标记与按钮状态
}
/** 撤销赛事发布：学院转发与教练报名待办会一并清除，赛事和历史业务数据保留 */
async function cancelPublishEvent() {
  const cur = events.value.find(e => e.id === eventId.value)
  try {
    await ElMessageBox.confirm(
      `确认撤销「${cur?.event_name || '该赛事'}」的发布？撤销后学院端转发待办和教练端报名待办会立即消失，赛事本身及已有报名/赛程数据保留。`,
      '撤销赛事发布',
      { type: 'warning' }
    )
  } catch { return }
  const r = await request.post('/m03/event/cancel-publish', { event_id: eventId.value })
  ElMessage.success(r?.tip || '赛事已撤销发布')
  await loadEvents()
}
/** 一键指派：操作确认 → 提交选中/筛选出的待指派场次 → 结果反馈（含失败明细） */
async function openAutoAssign() {
  if (assigning.value) return
  if (!eventId.value) return ElMessage.warning('请先选择赛事')
  const scope = selectedMatches.value.length ? selectedMatches.value : filteredPending.value
  const targets = scope.filter(r => r.pending)
  const skippedInScope = scope.length - targets.length
  if (!targets.length) return ElMessage.warning('当前筛选结果里没有待指派的场次')
  try {
    await ElMessageBox.confirm(
      `<div style="line-height:1.7">
        <p>将对 <b>${targets.length}</b> 场待补派比赛按赛制配足裁判：每场应派 <b>${requiredRefs.value}</b> 人${skippedInScope ? `（另有 ${skippedInScope} 场无需补派，将自动跳过）` : ''}。</p>
        <p>十一人制配 1 主裁 + 2 助理裁判，五人制配 1 主裁；同场不重复指派同一人，同日两场间隔 ≥ 90 分钟，按负载优先选最空闲的裁判。</p>
        <p>指派后状态为「待确认」、确认截止 24 小时，并同步生成裁判待办；本批共用一个批次号，写入每条指派记录以便追溯。</p>
        <p style="color:#b45309">已配足的场次不会重复指派；如需换人请走改派流程。确认继续？</p>
      </div>`,
      '确认一键指派',
      { dangerouslyUseHTMLString: true, confirmButtonText: '确认并指派', cancelButtonText: '取消', type: 'warning' }
    )
  } catch (e) { return }
  assigning.value = true
  try {
    const r = await request.post('/m04/assign-auto', {
      event_id: eventId.value,
      match_ids: targets.map(x => x.match_id)
    })
    assignResult.value = r
    resultDialog.value = true
    if (r.failed > 0) ElMessage.warning(`一键指派完成，但有 ${r.failed} 人次失败，请查看结果明细`)
    else ElMessage.success(r.msg || '一键指派完成')
    selectedMatches.value = []
    pendingTable.value?.clearSelection()
    await load()
  } finally { assigning.value = false }
}
async function doAssign() {
  if (!assignForm.match_id) return ElMessage.warning('请先选择比赛')
  await request.post('/m04/assign', { ...assignForm })
  ElMessage.success('指派成功'); load()
}
async function refreshAll() { await loadEvents(); await load(); await loadGroups() }
onMounted(refreshAll)
</script>

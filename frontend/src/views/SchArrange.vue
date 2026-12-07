<template>
<div class="page">
  <div class="card">
    <h3>抽签编排 → 赛程发布 → 裁判指派</h3>
    <PageTip text="编排时可一键抽签。发布前会检查：同一场地同一时段只排一场、同一裁判同日不连续执裁、同队两场至少间隔 48 小时；检查通过后才可发布。" />
    <div class="toolbar">
      <el-select v-model="eventId" style="width:260px" placeholder="选择赛事" @change="onEventChange">
        <el-option v-for="e in events" :key="e.id" :label="e.event_name" :value="e.id" />
      </el-select>
      <el-date-picker v-model="startDate" type="date" value-format="YYYY-MM-DD" placeholder="起始日期" style="width:170px"/>
      <el-button v-if="can('sch.draw')" type="primary" @click="draw">一键抽签编排</el-button>
      <el-button v-if="can('sch.publish')" type="success" :disabled="!draftCount" @click="publish">发布赛程（校验冲突）</el-button>
      <span v-if="can('sch.publish') && !draftCount && rows.length" class="muted">已全部发布</span>
      <el-button @click="refreshAll">刷新</el-button>
    </div>
  </div>

  <div class="card" v-if="can('sch.validate')">
    <h3>三约束实时校验（试试填一个冲突的时间）</h3>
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
    <div v-if="checked" :class="errors.length ? 'rule-tip' : 'ok-tip'">
      <b v-if="!errors.length">✓ 检查通过，可以编排</b>
      <div v-else><b>✗ 发现 {{ errors.length }} 条冲突，编排会被拦下：</b>
        <div v-for="(e,i) in errors" :key="i">· {{ e }}</div></div>
    </div>
    <p class="muted">提示：可把开赛时间设为 <code>2026-03-07 14:00:00</code>、场地选「东区足球场」，查看冲突检查效果。</p>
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
    <h3>裁判指派（同日不连执校验）</h3>
    <div class="toolbar">
      <el-select v-model="assignForm.match_id" placeholder="选择比赛" style="width:300px">
        <el-option v-for="m in rows" :key="m.id" :label="m.match_no + ' ' + m.home_name + ' vs ' + m.away_name" :value="m.id" />
      </el-select>
      <el-select v-model="assignForm.referee_id" placeholder="选择裁判" style="width:170px">
        <el-option v-for="r in referees" :key="r.id" :label="r.referee_no" :value="r.id" />
      </el-select>
      <el-button type="primary" @click="doAssign">指派</el-button>
    </div>
    <el-table :data="assigns" border stripe size="small" max-height="260">
      <el-table-column prop="match_no" label="场次" width="140" />
      <el-table-column prop="referee_no" label="裁判" width="130" />
      <el-table-column prop="referee_name" label="姓名" width="130" />
      <el-table-column prop="match_time" label="开赛时间" width="180" />
      <el-table-column prop="venue_name" label="场地" />
    </el-table>
  </div>
</div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { can, is } from '../utils/perm'

const eventId = ref(null), seasonId = ref(null), startDate = ref('2026-04-01')
const rows = ref([]), assigns = ref([]), teams = ref([]), venues = ref([]), referees = ref([]), events = ref([])
const checked = ref(false), errors = ref([])
const check = reactive({ venue_id: 1, home_team_id: 1, away_team_id: 2, match_time: '2026-03-07 14:00:00', slot_minutes: 90, referee_id: 0, self_id: 0 })
const assignForm = reactive({ match_id: null, referee_id: 1, role_type: 1 })
const draftCount = computed(() => rows.value.filter(r => !r.publish_status).length)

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
  load()
}
async function load() {
  if (!eventId.value) await loadEvents()
  if (!eventId.value) { rows.value = []; return }
  const [s, a, t, v, r] = await Promise.all([
    request.get('/m04/schedules', { params: { eventId: eventId.value } }),
    request.get('/m04/assigns'),
    request.get('/data/d05_team', { params: { size: 100 } }),
    request.get('/data/d06_venue', { params: { size: 100 } }),
    request.get('/data/d07_referee', { params: { size: 100 } })
  ])
  rows.value = s || []; assigns.value = a || []
  teams.value = t?.rows || []; venues.value = v?.rows || []; referees.value = r?.rows || []
}
async function doCheck() { errors.value = await request.post('/m04/validate', { ...check }) || []; checked.value = true }
async function draw() {
  const r = await request.post('/m04/draw', { event_id: eventId.value, season_id: seasonId.value, start_date: startDate.value })
  ElMessage.success(r.msg); load()
}
async function publish() {
  const r = await request.post('/m04/publish', { event_id: eventId.value })
  ElMessage.success(r.msg); load()
}
async function doAssign() {
  if (!assignForm.match_id) return ElMessage.warning('请先选择比赛')
  await request.post('/m04/assign', { ...assignForm })
  ElMessage.success('指派成功'); load()
}
async function refreshAll() { await loadEvents(); await load() }
onMounted(refreshAll)
</script>

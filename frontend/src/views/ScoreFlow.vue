<template>
<div class="page">
  <div class="card">
    <h3>赛况录入 → 学院确认 → 学校审核公示 → 归档</h3>
    <PageTip :text="can('score.record')
      ? '录入本场比分与红黄牌后提交，成绩进入待确认。'
      : can('score.confirm')
        ? '请核对裁判提交的比分与判罚，确认无误后点「学院确认」；之后由学校发布公示。'
        : can('score.transition')
          ? '成绩按状态顺序推进；公示满 48 小时后才可归档，需要更正时可填原因回退。'
          : '在这里查看各场比赛的成绩状态。'" />
    <el-steps :active="3" finish-status="success" simple style="margin-bottom:8px">
      <el-step v-for="s in states" :key="s" :title="s" />
    </el-steps>
  </div>

  <div class="card">
    <h3>比赛与成绩状态</h3>
    <el-table :data="matches" border stripe size="small" max-height="400">
      <el-table-column prop="match_no" label="场次" width="130" />
      <el-table-column prop="home_name" label="主队" />
      <el-table-column prop="away_name" label="客队" />
      <el-table-column label="比分" width="100">
        <template #default="{row}">{{ row.score_home ?? '—' }} : {{ row.score_away ?? '—' }}</template>
      </el-table-column>
      <el-table-column prop="score_status" label="成绩状态" width="110">
        <template #default="{row}"><el-tag size="small" :type="tagOf(row.score_status)">{{ row.score_status || '待开赛' }}</el-tag></template>
      </el-table-column>
      <el-table-column v-if="can('score.record')" label="赛况录入" width="240">
        <template #default="{row}">
          <el-input-number v-model="row._h" :min="0" size="small" style="width:70px" :disabled="!canRecord(row)" />
          <span class="muted"> : </span>
          <el-input-number v-model="row._a" :min="0" size="small" style="width:70px" :disabled="!canRecord(row)" />
          <el-button size="small" text type="primary" :disabled="!canRecord(row)" @click="record(row)">录入</el-button>
        </template>
      </el-table-column>
      <el-table-column v-if="can('score.confirm') || can('score.transition') || can('score.rollback')" label="确认 / 流转" width="290" fixed="right">
        <template #default="{row}">
          <template v-if="can('score.confirm')">
            <el-button v-if="row.score_status === '待确认'" size="small" type="success" plain @click="confirmScore(row)">学院确认</el-button>
            <span v-else class="muted" style="font-size:11px">{{ row.score_status === '已确认' ? '已确认，待学校发布公示' : (row.score_status ? '当前：' + row.score_status : '待裁判录入') }}</span>
          </template>
          <template v-else>
            <el-button v-if="schoolNext(row)" size="small" text type="success" @click="transition(row, schoolNext(row))">提交到「{{ schoolNext(row) }}」</el-button>
            <span v-else class="muted" style="font-size:11px">{{ schoolHint(row) }}</span>
            <el-button v-if="canRollback(row)" size="small" text type="warning" @click="rollback(row)">回退</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <p class="muted" style="margin-top:8px">
      提示：成绩须按状态顺序推进；公示满 48 小时后才能归档。
    </p>
  </div>

  <div class="card" v-if="can('score.publicity')">
    <h3>成绩公示</h3>
    <PageTip title="公示说明" text="成绩确认为「已确认」后才能发布公示，公示期 48 小时；公示期内可收到申诉，期满后可归档。" />
    <div class="toolbar">
      <el-select v-model="scoreId" placeholder="选择「已确认」的成绩" style="width:340px">
        <el-option v-for="s in publishable" :key="s.id" :label="'#' + s.id + ' ' + (s.home_name||'') + ' vs ' + (s.away_name||'')" :value="s.id" />
      </el-select>
      <el-button type="primary" :disabled="!scoreId" @click="doPublish">发布公示</el-button>
      <span v-if="!publishable.length" class="muted">暂无可公示的成绩</span>
    </div>
    <el-table :data="scores" border stripe size="small" max-height="260">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="home_name" label="主队" />
      <el-table-column prop="away_name" label="客队" />
      <el-table-column prop="home_score" label="主队比分" width="100" />
      <el-table-column prop="away_score" label="客队比分" width="100" />
      <el-table-column prop="score_status" label="状态" width="110" />
      <el-table-column prop="publish_time" label="公示时间" width="180" />
    </el-table>
  </div>
</div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'
import { can, is } from '../utils/perm'
const matches = ref([]), scores = ref([]), states = ref([]), scoreId = ref(null)
const tagOf = s => ({'待开赛':'info','进行中':'primary','待确认':'warning','已确认':'warning','已公示':'success','已归档':'success'})[s] || 'info'
const FLOW_STATES = ['待开赛','进行中','待确认','已确认','已公示','已归档']
// 录入：未录入 / 待确认 / 已确认 可改比分（已公示、已归档不可改）
const canRecord = row => !row.score_status || ['待确认','已确认'].includes(row.score_status)
// 回退：后端只允许 已确认 / 已公示 退一级
const canRollback = row => ['已确认','已公示'].includes(row.score_status)
// 发布公示：只列「已确认」的成绩
const publishable = computed(() => scores.value.filter(s => s.score_status === '已确认'))
// 学校端逐级流转：只给出唯一的下一态；待确认→已确认是学院职责，已确认→已公示走公示流程
function schoolNext(row) {
  const cur = row.score_status || '待开赛'
  const i = FLOW_STATES.indexOf(cur)
  if (i < 0 || i >= FLOW_STATES.length - 1) return ''
  const next = FLOW_STATES[i + 1]
  if (next === '已确认' || cur === '已确认') return ''
  return next
}
function schoolHint(row) {
  const cur = row.score_status || '待开赛'
  if (cur === '已归档') return '已归档'
  if (cur === '已确认') return '待发布公示'
  if (cur === '待确认') return '待学院确认'
  return '—'
}
async function load() {
  const [m, s, st] = await Promise.all([
    request.get('/m06/matches'), request.get('/query/scores'), request.get('/query/states')
  ])
  matches.value = (m || []).map(x => ({ ...x, _h: x.score_home ?? 0, _a: x.score_away ?? 0, _next: '' }))
  scores.value = s || []; states.value = st || []
}
function scoreIdOf(row) {
  return (scores.value.find(s => s.match_id === row.id) || {}).id
}
async function record(row) {
  await request.post('/m06/record', { match_id: row.id, home: row._h, away: row._a })
  ElMessage.success('赛况录入成功，成绩进入「待确认」'); load()
}
async function confirmScore(row) {
  const id = scoreIdOf(row)
  if (!id) return ElMessage.warning('该比赛还没有成绩记录，请等裁判先录入赛况')
  await request.post('/m06/transition', { score_id: id, next: '已确认' })
  ElMessage.success('学院已核对确认，成绩进入「已确认」，报送学校端审核')
  load()
}
async function transition(row, next) {
  if (!next) return ElMessage.warning('该状态当前不可流转')
  const id = scoreIdOf(row)
  if (!id) return ElMessage.warning('该比赛还没有成绩记录，请先录入赛况')
  await request.post('/m06/transition', { score_id: id, next })
  ElMessage.success('状态已提交到「' + next + '」'); load()
}
async function rollback(row) {
  const id = scoreIdOf(row)
  if (!id) return ElMessage.warning('该比赛还没有成绩记录')
  try {
    const { value } = await ElMessageBox.prompt(
      '回退只允许退一级（已确认→待确认、已公示→已确认），必须填写原因以便留痕',
      '成绩回退', { inputPlaceholder: '如：比分录入有误，需裁判重新确认', confirmButtonText: '确定回退', cancelButtonText: '取消' }
    )
    await request.post('/m06/rollback', { score_id: id, reason: value })
    ElMessage.success('已回退一级，原因已留痕并通知相关端')
    load()
  } catch (e) { /* 用户取消 */ }
}
async function doPublish() {
  if (!scoreId.value) return ElMessage.warning('请选择成绩记录')
  const sc = scores.value.find(s => s.id === scoreId.value)
  if (!sc || sc.score_status !== '已确认') return ElMessage.warning('只有「已确认」的成绩才能发布公示')
  await request.post('/m06/publicity', { score_id: scoreId.value })
  ElMessage.success('公示发布成功'); load()
}
onMounted(load)
</script>

<template>
<div class="page">
  <div class="card">
    <h3>赛况录入 → 学院确认 → 学校审核公示 → 归档</h3>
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
      <el-table-column v-if="can('score.confirm') || can('score.transition') || can('score.rollback')" label="确认 / 流转" width="320" fixed="right">
        <template #default="{row}">
          <template v-if="can('score.confirm')">
            <template v-if="row.score_status === '待确认'">
              <el-button v-if="myConfirmPending(row)" size="small" type="success" plain @click="confirmScore(row)">确认本院成绩</el-button>
              <span v-else class="muted" style="font-size:11px">{{ confirmHint(row) }}</span>
              <div class="muted" style="font-size:11px">
                {{ row.home_college_name || '主队学院' }}：{{ row.home_confirm_status == 1 ? '已确认' : '待确认' }}
                / {{ row.away_college_name || '客队学院' }}：{{ row.away_confirm_status == 1 ? '已确认' : '待确认' }}
              </div>
            </template>
            <span v-else class="muted" style="font-size:11px">{{ row.score_status === '已确认' ? '双方已确认，待学校发布公示' : (row.score_status ? '当前：' + row.score_status : '待裁判录入') }}</span>
          </template>
          <template v-else>
            <el-button v-if="schoolNext(row)" size="small" text type="success" @click="transition(row, schoolNext(row))">提交到「{{ schoolNext(row) }}」</el-button>
            <span v-else class="muted" style="font-size:11px">{{ schoolHint(row) }}</span>
            <el-button v-if="canRollback(row)" size="small" text type="warning" @click="rollback(row)">回退</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <!-- 异常中止裁定：流程死胡同的出口（第 7 条） -->
  <div class="card" v-if="can('abnormal.verdict')">
    <h3>异常比赛裁定</h3>
    <el-table :data="abnormals" border stripe size="small" max-height="280">
      <el-table-column prop="match_no" label="场次" width="140" />
      <el-table-column prop="home_name" label="主队" />
      <el-table-column prop="away_name" label="客队" />
      <el-table-column prop="match_time" label="开赛时间" width="180" />
      <el-table-column label="操作" width="130" fixed="right">
        <template #default="{row}"><el-button size="small" type="warning" plain @click="openVerdict(row)">作出裁定</el-button></template>
      </el-table-column>
    </el-table>
    <p v-if="!abnormals.length" class="muted" style="margin-top:8px">当前没有挂起的异常比赛。</p>
  </div>

  <el-dialog v-model="verdictDlg" title="异常比赛裁定" width="480px">
    <el-form :model="vform" label-width="110px">
      <el-form-item label="裁定结果">
        <el-select v-model="vform.decision" style="width:100%">
          <el-option label="重赛（回到待开赛，清空已录赛况）" value="重赛" />
          <el-option label="判负（0:3，进入待确认）" value="判负" />
          <el-option label="维持比分（进入待确认）" value="维持比分" />
        </el-select>
      </el-form-item>
      <el-form-item label="判负方" v-if="vform.decision === '判负'">
        <el-select v-model="vform.loser_team_id" style="width:100%" placeholder="选择判负队伍">
          <el-option :label="vrow.home_name || '主队'" :value="vrow.home_team_id" />
          <el-option :label="vrow.away_name || '客队'" :value="vrow.away_team_id" />
        </el-select>
      </el-form-item>
      <el-form-item label="裁定理由"><el-input v-model="vform.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="verdictDlg=false">取消</el-button><el-button type="primary" @click="doVerdict">提交裁定</el-button></template>
  </el-dialog>

  <div class="card" v-if="can('score.publicity')">
    <h3>成绩公示</h3>
    <PageTip text="公示期 48 小时，期满可归档。" />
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
const abnormals = ref([]), verdictDlg = ref(false)
const vform = ref({ decision: '重赛', reason: '', loser_team_id: null }), vrow = ref({})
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
  if (can('abnormal.verdict')) abnormals.value = await request.get('/m07/abnormal-matches') || []
}
function openVerdict(row) {
  vrow.value = row
  vform.value = { decision: '重赛', reason: '', loser_team_id: row.home_team_id }
  verdictDlg.value = true
}
async function doVerdict() {
  if (!vform.value.reason || vform.value.reason.trim().length < 5)
    return ElMessage.warning('裁定理由不少于 5 个字')
  const r = await request.post('/m07/abnormal-verdict', {
    match_id: vrow.value.id, decision: vform.value.decision,
    reason: vform.value.reason, loser_team_id: vform.value.loser_team_id
  })
  ElMessage.success(r?.tip || '裁定完成')
  verdictDlg.value = false; load()
}
function scoreIdOf(row) {
  return (scores.value.find(s => s.match_id === row.id) || {}).id
}
async function record(row) {
  let reason = ''
  if (row.score_status === '待确认') {
    try {
      const { value } = await ElMessageBox.prompt('本次是修改已录入的比分，请填写修改原因（不少于 4 个字）', '修改比分',
        { inputPlaceholder: '如：核对记录单后发现比分笔误', confirmButtonText: '确认修改' })
      if (!value || value.trim().length < 4) return ElMessage.warning('修改原因不少于 4 个字')
      reason = value
    } catch (e) { return }
  }
  await request.post('/m06/record', { match_id: row.id, home: row._h, away: row._a, reason })
  ElMessage.success('赛况录入成功，成绩进入「待确认」'); load()
}
// 本院承担主队 / 客队 / 双方（同院对决）；总管理员没有分院归属，不能代确认
function mySide(row) { return row.my_confirm_side || '' }
function myDone(row) {
  const s = mySide(row)
  if (!s) return true
  if (s === 'BOTH') return Number(row.home_confirm_status) === 1 && Number(row.away_confirm_status) === 1
  if (s === 'HOME') return Number(row.home_confirm_status) === 1
  if (s === 'AWAY') return Number(row.away_confirm_status) === 1
  return true
}
function myConfirmPending(row) { return !!mySide(row) && !myDone(row) }
function confirmHint(row) {
  const s = mySide(row)
  if (!s) return '非本院比赛，不能确认'
  if (!myDone(row)) return '待本院确认'
  const other = s === 'HOME' ? (row.away_college_name || '客队学院')
    : (s === 'AWAY' ? (row.home_college_name || '主队学院') : '对方学院')
  return '本院已确认，待' + other + '确认'
}
async function confirmScore(row) {
  const id = scoreIdOf(row)
  if (!id) return ElMessage.warning('该比赛还没有成绩记录，请等裁判先录入赛况')
  const r = await request.post('/m06/confirm', { score_id: id })
  ElMessage.success(r && r.score_status === '已确认'
    ? '双方学院均已确认，成绩进入「已确认」'
    : '本院已确认，等待对方学院确认')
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

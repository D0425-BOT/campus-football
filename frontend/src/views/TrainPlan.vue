<template>
<div class="page">
  <div class="card">
    <el-tabs v-model="tab" type="border-card">
      <el-tab-pane label="训练计划" name="plan" lazy><CrudTable v-bind="S.d28_training_plan" table="d28_training_plan" :filters="teamFilter" /></el-tab-pane>

      <el-tab-pane label="出场阵容" name="lineup" lazy>
        <PageTip text="提交条件：11–20 人、首发不超过 11、均来自报名名单且无人停赛。" />
        <div class="toolbar" v-if="is('COACH')">
          <el-select v-model="lineupMatch" placeholder="选择本队比赛" style="width:320px" filterable>
            <el-option v-for="m in myMatches" :key="m.id"
                       :label="m.match_no + ' ' + (m.home_name||'') + ' vs ' + (m.away_name||'')" :value="m.id" />
          </el-select>
          <el-button type="primary" :disabled="!lineupMatch" @click="submitLineup">提交阵容</el-button>
          <el-button :disabled="!lineupMatch" @click="withdrawLineup">撤回提交</el-button>
        </div>
        <CrudTable v-bind="S.d32_lineup" table="d32_lineup" :filters="lineupFilter"
                   :field-options="lineupFieldOptions" :form-defaults="lineupFormDefaults" />
      </el-tab-pane>

      <el-tab-pane label="请假审批" name="leave" lazy>
        <el-table :data="leaves" border stripe size="small" max-height="360">
          <el-table-column prop="user_name" label="学生" width="140" />
          <el-table-column prop="plan_id" label="训练计划" width="100" />
          <el-table-column prop="leave_type" label="类型" width="90">
            <template #default="{row}">{{ row.leave_type === 2 ? '事假' : '病假' }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="事由" />
          <el-table-column label="操作" width="170" fixed="right" v-if="can('leave.approve')">
            <template #default="{row}">
              <el-button size="small" type="success" plain @click="approveLeave(row, 1)">通过</el-button>
              <el-button size="small" type="warning" plain @click="approveLeave(row, 2)">退回</el-button>
            </template>
          </el-table-column>
        </el-table>
        <p v-if="!leaves.length" class="muted" style="margin-top:8px">暂无待审批的请假申请。</p>
      </el-tab-pane>

      <el-tab-pane label="出勤汇总" name="att" lazy>
        <div class="toolbar" v-if="can('att.recalc')">
          <el-input v-model="month" placeholder="统计月份，如 2026-03" style="width:220px" />
          <el-button type="primary" @click="recalc">从打卡重新汇总</el-button>
        </div>
        <CrudTable v-bind="S.d31_attendance" table="d31_attendance" :filters="teamFilter" :readonly="is('COACH')" ref="attTable" />
      </el-tab-pane>

      <el-tab-pane label="伤病跟踪" name="injury" lazy><CrudTable v-bind="S.d33_injury" table="d33_injury" :filters="teamFilter" /></el-tab-pane>
      <!-- d34_training_eval 没有 team_id，后端按 coach_id 隔离；不能传 teamFilter，否则报「非法字段: team_id」 -->
      <el-tab-pane label="训练评价" name="eval" lazy><CrudTable v-bind="S.d34_training_eval" table="d34_training_eval" /></el-tab-pane>
      <el-tab-pane label="战术复盘" name="review" lazy><CrudTable v-bind="S.d35_review" table="d35_review" :filters="teamFilter" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import { can, is } from '../utils/perm'
import { useAuthStore } from '../store/auth'
import request from '../api/request'

const auth = useAuthStore()
const tab = ref('plan')
const month = ref(new Date().toISOString().slice(0, 7))
const myTeamId = computed(() => Number(auth.user?.scope_id ?? 1))
const teamFilter = computed(() => is('COACH') ? { team_id: myTeamId.value } : {})
const leaves = ref([]), myMatches = ref([]), lineupMatch = ref(null), lineupPlayers = ref([])
const attTable = ref()
const lineupFilter = computed(() => lineupMatch.value
  ? { team_id: myTeamId.value, match_id: lineupMatch.value }
  : teamFilter.value)
// 阵容录入：队伍只本队、场次只本队比赛、球员只报名名单——三处下拉都收紧，不让教练看到别队数据
const myTeamName = computed(() => {
  const m = myMatches.value.find(x => Number(x.home_team_id) === myTeamId.value || Number(x.away_team_id) === myTeamId.value)
  return m ? (Number(m.home_team_id) === myTeamId.value ? m.home_name : m.away_name) : ('本队#' + myTeamId.value)
})
// 阵容球员只从本队报名名单里选，不显示学校管理员 / 裁判 / 教练等账号
const lineupOptions = computed(() => lineupPlayers.value.map(p => ({
  value: Number(p.id),
  label: `${p.user_name || ('球员#' + p.id)}（${p.account_no || '-'}）· ${p.jersey_no ?? '-'}号 ${p.position || ''}${p.suspended ? '（停赛）' : ''}`
})))
const lineupFieldOptions = computed(() => ({
  team_id: [{ value: myTeamId.value, label: myTeamName.value }],
  match_id: myMatches.value.map(m => ({ value: m.id, label: `${m.match_no} ${m.home_name || ''} vs ${m.away_name || ''}` })),
  user_id: lineupOptions.value
}))
// 新增阵容时默认就是当前选中的本队比赛 + 本队，教练不用也不能改到别队
const lineupFormDefaults = computed(() => ({ match_id: lineupMatch.value, team_id: myTeamId.value }))

async function loadLeaves() {
  if (!is('COACH') || !can('leave.approve')) return
  leaves.value = await request.get('/m08/leave/pending') || []
}
async function approveLeave(row, status) {
  await request.post('/m08/leave/approve', { id: row.id, status })
  ElMessage.success(status === 1 ? '已批准，请假将按出勤豁免计算' : '已退回该请假申请')
  loadLeaves()
}
async function recalc() {
  const r = await request.post('/m08/attendance/recalc', { month: month.value })
  ElMessage.success(r?.tip || '出勤已重新汇总')
  attTable.value?.load?.()
}
async function loadMatches() {
  if (!is('COACH')) return
  const all = await request.get('/query/schedule') || []
  myMatches.value = all.filter(m => Number(m.home_team_id) === myTeamId.value || Number(m.away_team_id) === myTeamId.value)
  if (!lineupMatch.value && myMatches.value.length) lineupMatch.value = myMatches.value[0].id
}
async function loadLineupPlayers() {
  if (!is('COACH') || !lineupMatch.value) { lineupPlayers.value = []; return }
  try {
    lineupPlayers.value = await request.get('/m08/lineup-players', {
      params: { matchId: lineupMatch.value }, silent: true
    }) || []
  } catch (e) { lineupPlayers.value = [] }
}
watch(lineupMatch, loadLineupPlayers)
async function submitLineup() {
  const r = await request.post('/m08/lineup/submit', { match_id: lineupMatch.value })
  ElMessage.success(r?.tip || '阵容已提交')
}
async function withdrawLineup() {
  const r = await request.post('/m08/lineup/withdraw', { match_id: lineupMatch.value })
  ElMessage.success(r?.tip || '已撤回提交')
}
onMounted(() => { loadLeaves(); loadMatches(); loadLineupPlayers() })
</script>

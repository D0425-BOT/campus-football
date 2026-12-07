<template>
<div class="page">
  <div class="card">
    <h3>纪律停赛与申诉受理裁定</h3>
    <PageTip text="黄牌累计 2 张或红牌停赛 1 场，按赛事单独结算；申诉须在 48 小时内提交，同一事项只可申诉一次。" />
    <div class="toolbar">
      <el-button v-if="can('disc.card')" type="primary" @click="resetForms(); cardDlg = true">录入判罚</el-button>
      <el-button v-if="can('disc.appeal')" @click="resetForms(); appealDlg = true">提交申诉</el-button>
      <el-button @click="load">刷新</el-button>
    </div>
  </div>

  <div class="card">
    <h3>累计视图：球员 × 赛事</h3>
    <el-table :data="accRows" border stripe size="small">
      <el-table-column prop="player_name" label="球员" width="160" />
      <el-table-column prop="event_name" label="赛事" width="220" />
      <el-table-column prop="yellow_cards" label="黄牌" width="100" />
      <el-table-column prop="red_cards" label="红牌" width="100" />
      <el-table-column label="是否触发停赛">
        <template #default="{row}">
          <el-tag size="small" :type="row.yellow_cards >= 2 || row.red_cards >= 1 ? 'danger' : 'success'">
            {{ row.yellow_cards >= 2 ? '黄牌累计触发' : (row.red_cards >= 1 ? '红牌触发' : '未触发') }}
          </el-tag>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <div class="card">
    <h3>判罚记录</h3>
    <el-table :data="fouls" border stripe size="small" max-height="280">
      <el-table-column prop="match_no" label="场次" width="140" />
      <el-table-column prop="player_name" label="球员" width="150" />
      <el-table-column prop="event_name" label="赛事" width="220" />
      <el-table-column prop="card_type" label="牌型" width="100">
        <template #default="{row}"><el-tag size="small" :type="row.card_type === 2 ? 'danger' : 'warning'">{{ row.card_type === 2 ? '红牌' : '黄牌' }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="foul_desc" label="说明" />
    </el-table>
  </div>

  <div class="card">
    <h3>停赛名单（赛季仅汇总展示）</h3>
    <el-table :data="suspensions" border stripe size="small" max-height="240">
      <el-table-column prop="player_name" label="球员" width="150" />
      <el-table-column prop="event_name" label="赛事" width="220" />
      <el-table-column prop="source_card" label="依据" width="150" />
      <el-table-column prop="suspend_rounds" label="停赛场次" width="110" />
      <el-table-column prop="waived" label="撤销" width="90">
        <template #default="{row}"><el-tag size="small" :type="row.waived ? 'info' : 'danger'">{{ row.waived ? '已撤销' : '生效' }}</el-tag></template>
      </el-table-column>
    </el-table>
  </div>

  <div class="card">
    <h3>申诉与裁定</h3>
    <div class="toolbar" v-if="can('disc.verdict')"><el-button size="small" type="success" @click="resetForms(); verdictDlg = true">作出裁定</el-button></div>
    <el-table :data="appeals" border stripe size="small" max-height="260">
      <el-table-column prop="appeal_no" label="申诉编号" width="160" />
      <el-table-column prop="applicant_name" label="申请人" width="140" />
      <el-table-column prop="reason" label="理由" />
      <el-table-column prop="base_type" label="起算点" width="120" />
      <el-table-column prop="deadline_time" label="截止" width="180" />
      <el-table-column prop="appeal_status" label="状态" width="100">
        <template #default="{row}"><el-tag size="small" :type="row.appeal_status >= 2 ? 'success' : 'warning'">{{ row.appeal_status >= 2 ? '已裁定' : '待裁定' }}</el-tag></template>
      </el-table-column>
    </el-table>
  </div>

  <el-dialog v-if="can('disc.card')" v-model="cardDlg" title="录入判罚" width="480px">
    <el-form :model="cardForm" label-width="110px">
      <el-form-item label="比赛"><el-select v-model="cardForm.match_id" style="width:100%" placeholder="选择比赛" @change="onCardMatchChange">
        <el-option v-for="m in matchOptions" :key="m.id" :label="m.match_no + ' ' + m.home_name + ' vs ' + m.away_name" :value="m.id" />
      </el-select></el-form-item>
      <el-form-item label="球员"><el-select v-model="cardForm.player_id" style="width:100%" placeholder="先从名单中选择比赛" filterable>
        <el-option v-for="p in playerOptions" :key="p.user_id" :label="(p.player_name || p.account_no || '球员') + ' · ' + p.jersey_no + '号'" :value="p.user_id" />
      </el-select></el-form-item>
      <el-form-item label="牌型"><el-select v-model="cardForm.card_type" style="width:100%">
        <el-option label="黄牌" :value="1"/><el-option label="红牌" :value="2"/></el-select></el-form-item>
      <el-form-item label="说明"><el-input v-model="cardForm.foul_desc" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="cardDlg=false">取消</el-button><el-button type="primary" @click="doCard">录入</el-button></template>
  </el-dialog>

  <el-dialog v-if="can('disc.appeal')" v-model="appealDlg" title="提交申诉" width="480px">
    <el-form :model="appealForm" label-width="110px">
      <el-form-item label="申诉类型"><el-select v-model="appealForm.appeal_type" style="width:100%" @change="appealForm.match_id = null">
        <el-option label="判罚申诉" :value="1" /><el-option label="成绩申诉" :value="2" /><el-option label="资格申诉" :value="3" />
      </el-select></el-form-item>
      <el-form-item label="比赛"><el-select v-model="appealForm.match_id" style="width:100%" placeholder="选择比赛" filterable>
        <el-option v-for="m in appealMatches" :key="m.id" :label="m.match_no + ' ' + m.home_name + ' vs ' + m.away_name" :value="m.id" />
      </el-select></el-form-item>
      <el-form-item label="理由"><el-input v-model="appealForm.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <p class="muted">{{ appealForm.appeal_type === 2
      ? '成绩申诉从公示结束起算，仅可选已公示比赛。'
      : '判罚 / 资格申诉从比赛结束起算。' }}限 48 小时内、本人参赛的比赛，同一事项只可申诉一次。</p>
    <template #footer><el-button @click="appealDlg=false">取消</el-button><el-button type="primary" @click="doAppeal">提交</el-button></template>
  </el-dialog>

  <el-dialog v-if="can('disc.verdict')" v-model="verdictDlg" title="作出裁定" width="480px">
    <el-form :model="verdictForm" label-width="110px">
      <el-form-item label="申诉"><el-select v-model="verdictForm.appeal_id" style="width:100%" placeholder="选择申诉">
        <el-option v-for="a in appeals" :key="a.id" :label="a.appeal_no + ' · ' + (a.reason || '')" :value="a.id" />
      </el-select></el-form-item>
      <el-form-item label="裁定类型"><el-select v-model="verdictForm.verdict_type" style="width:100%">
        <el-option v-for="t in ['维持','改判','撤销']" :key="t" :label="t" :value="t" /></el-select></el-form-item>
      <el-form-item label="裁定内容"><el-input v-model="verdictForm.verdict" type="textarea" :rows="3" /></el-form-item>
      <el-form-item label="回写成绩"><el-switch v-model="verdictForm.changed" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="verdictDlg=false">取消</el-button><el-button type="primary" @click="doVerdict">裁定</el-button></template>
  </el-dialog>
</div>
</template>
<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { can, is, roleName, ownerOf } from '../utils/perm'
const fouls = ref([]), suspensions = ref([]), appeals = ref([]), accRows = ref([])
const cardDlg = ref(false), appealDlg = ref(false), verdictDlg = ref(false)
const matchOptions = ref([]), playerOptions = ref([])
const cardForm = reactive({ match_id: null, player_id: null, card_type: 1, foul_desc: '' })
const appealForm = reactive({ match_id: null, appeal_type: 1, reason: '' })
const appealMatches = computed(() => appealForm.appeal_type === 2
  ? matchOptions.value.filter(m => m.score_status === '已公示')
  : matchOptions.value)
const verdictForm = reactive({ appeal_id: null, verdict_type: '维持', verdict: '', changed: false })

function resetForms() {
  Object.assign(cardForm, { match_id: null, player_id: null, card_type: 1, foul_desc: '' })
  Object.assign(appealForm, { match_id: null, appeal_type: 1, reason: '' })
  Object.assign(verdictForm, { appeal_id: null, verdict_type: '维持', verdict: '', changed: false })
  playerOptions.value = []
}
async function onCardMatchChange() {
  playerOptions.value = []
  const m = matchOptions.value.find(x => x.id === cardForm.match_id)
  if (!m || !m.event_id) return
  const d = await request.get('/data/d13_roster', { params: { event_id: m.event_id, size: 200 } })
  playerOptions.value = d?.rows || []
}

async function load() {
  const [f, s, a, m] = await Promise.all([
    request.get('/m07/fouls'), request.get('/m07/suspensions'), request.get('/m07/appeals'),
    request.get('/m06/matches')
  ])
  fouls.value = f || []; suspensions.value = s || []; appeals.value = a || []
  matchOptions.value = (m || []).filter(x => Number(x.match_status) >= 2) // 已开赛的比赛才能录判罚
  // 由判罚记录聚合出「球员 × 赛事」累计视图（前端同源呈现，与后端 v_card_accumulation 一致）
  const map = new Map()
  for (const x of fouls.value) {
    const key = x.player_id + '-' + x.event_id
    if (!map.has(key)) map.set(key, { player_name: x.player_name, event_name: x.event_name, yellow_cards: 0, red_cards: 0 })
    const o = map.get(key)
    if (Number(x.card_type) === 2) o.red_cards++; else o.yellow_cards++
  }
  accRows.value = [...map.values()]
}
async function doCard() {
  const r = await request.post('/m07/card', { ...cardForm })
  ElMessage.success(r?.suspension ? '判罚已录入，并自动触发停赛' : '判罚已录入'); cardDlg.value = false; load()
}
async function doAppeal() {
  await request.post('/m07/appeal', { ...appealForm })
  ElMessage.success('申诉提交成功'); appealDlg.value = false; load()
}
async function doVerdict() {
  await request.post('/m07/verdict', { ...verdictForm })
  ElMessage.success('裁定完成'); verdictDlg.value = false; load()
}
onMounted(load)
</script>

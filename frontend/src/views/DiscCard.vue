<template>
<div class="page">
  <div class="card">
    <h3>纪律停赛与申诉受理裁定</h3>
    <PageTip text="黄牌累计 2 张或红牌停 1 场，换个赛事重新算。球队下一场踢完，这名球员就算停完一场，系统自动销账。申诉须在 48 小时内提交，同一事项只可申诉一次。" />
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
      <el-table-column prop="suspend_rounds" label="剩余场次" width="110" />
      <el-table-column label="执行情况" width="110">
        <template #default="{row}"><el-tag size="small" :type="suspendTag(row)">{{ suspendText(row) }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="exec_match_id" label="已执行场次" width="120" />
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
        <template #default="{row}"><el-tag size="small" :type="appealTag(row.appeal_status)">{{ appealText(row.appeal_status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="受理" width="150" fixed="right">
        <template #default="{row}">
          <template v-if="can('disc.verdict') && Number(row.appeal_status) === 0">
            <el-button link type="success" @click="doAccept(row, true)">受理</el-button>
            <el-button link type="danger" @click="doAccept(row, false)">不受理</el-button>
          </template>
          <span v-else class="muted">—</span>
        </template>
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

  <div class="card">
    <h3>申诉处理进度</h3>
    <el-table :data="timeline" border stripe size="small" max-height="320">
      <el-table-column prop="appeal_no" label="申诉编号" width="160" />
      <el-table-column prop="status_text" label="当前状态" width="110">
        <template #default="{row}"><el-tag size="small" :type="row.status_text === '已裁定' ? 'success' : 'warning'">{{ row.status_text }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="reason" label="申诉理由" min-width="180" />
      <el-table-column label="处理轨迹" min-width="360">
        <template #default="{row}">
          <el-timeline>
            <el-timeline-item v-for="(s,i) in row.steps" :key="i" placement="top"
                              :color="s.state === 'done' ? '#67c23a' : s.state === 'doing' ? '#e6a23c' : '#c0c4cc'">
              <b>{{ s.title }}</b><span v-if="s.time" class="tl-time"> · {{ s.time }}</span>
              <div class="tl-desc">{{ s.desc }}</div>
            </el-timeline-item>
          </el-timeline>
        </template>
      </el-table-column>
    </el-table>
    <p v-if="timeline.length" class="tl-hint">申诉时限为 48 小时，不可延长；裁定结果会同步到成绩与停赛记录。</p>
  </div>

  <div class="card">
    <h3>违纪案件与跨院核查</h3>
    <el-table :data="reports" border stripe size="small" max-height="260">
      <el-table-column prop="report_no" label="上报编号" width="160" />
      <el-table-column prop="reporter_name" label="上报人" width="120" />
      <el-table-column prop="team_name" label="涉及队伍" width="150" />
      <el-table-column prop="incident_desc" label="违纪事实" />
      <el-table-column label="转交状态" width="130">
        <template #default="{row}">
          <el-tag size="small" :type="transferTag(row.transfer_status)">{{ transferText(row.transfer_status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="to_college_name" label="接收学院" width="130" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{row}">
          <el-button v-if="can('disc.transfer') && row.transfer_status !== 1" link type="primary"
                     @click="openTransfer(row)">转交核查</el-button>
          <el-button v-if="can('disc.check') && Number(row.transfer_to_org) === myOrg && Number(row.transfer_status) === 1" link type="primary"
                     @click="openCheck(row)">填写核查</el-button>
          <el-button v-if="can('disc.transfer') && Number(row.handle_status) === 4" link type="success"
                     @click="openClose(row)">结案</el-button>
          <el-tag v-if="Number(row.handle_status) === 5" size="small" type="success">已结案</el-tag>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <el-dialog v-model="transferDlg" title="转交其他学院核查" width="460px">
    <el-form label-width="100px">
      <el-form-item label="接收学院">
        <el-select v-model="transferForm.to_org_id" style="width:100%" placeholder="选择接收核查的学院">
          <el-option v-for="c in colleges" :key="c.id" :label="c.college_name" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="转交原因"><el-input v-model="transferForm.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="transferDlg=false">取消</el-button><el-button type="primary" @click="doTransfer">确认转交</el-button></template>
  </el-dialog>

  <el-dialog v-model="checkDlg" title="填写跨院核查意见" width="460px">
    <el-form label-width="100px">
      <el-form-item label="核查意见"><el-input v-model="checkForm.opinion" type="textarea" :rows="4" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="checkDlg=false">取消</el-button><el-button type="primary" @click="doCheck">提交核查</el-button></template>
  </el-dialog>

  <el-dialog v-model="closeDlg" title="违纪案件结案" width="460px">
    <p class="muted">请写清处理决定，例如：警告 / 停赛 1 场 / 扣除 3 分 / 取消参赛资格。结案后案件不能再改。</p>
    <el-form label-width="100px">
      <el-form-item label="处理决定"><el-input v-model="closeForm.result" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="closeDlg=false">取消</el-button><el-button type="success" @click="doClose">确认结案</el-button></template>
  </el-dialog>
</div>
</template>
<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { can, is, roleName, ownerOf } from '../utils/perm'
import { useAuthStore } from '../store/auth'
const auth = useAuthStore()
const myOrg = computed(() => Number(auth.user?.org_id ?? 0))
const fouls = ref([]), suspensions = ref([]), appeals = ref([]), accRows = ref([])
const cardDlg = ref(false), appealDlg = ref(false), verdictDlg = ref(false)
const matchOptions = ref([]), playerOptions = ref([])
const cardForm = reactive({ match_id: null, player_id: null, card_type: 1, foul_desc: '' })
const appealForm = reactive({ match_id: null, appeal_type: 1, reason: '' })
const appealMatches = computed(() => appealForm.appeal_type === 2
  ? matchOptions.value.filter(m => m.score_status === '已公示')
  : matchOptions.value)
const verdictForm = reactive({ appeal_id: null, verdict_type: '维持', verdict: '', changed: false })

const reports = ref([]), colleges = ref([]), timeline = ref([])
const transferDlg = ref(false), checkDlg = ref(false), closeDlg = ref(false)
const transferForm = reactive({ report_id: null, to_org_id: null, reason: '' })
const checkForm = reactive({ report_id: null, opinion: '' })
const closeForm = reactive({ report_id: null, result: '' })
function transferText(s) { return ({0:'未转交',1:'待核查',2:'已核查'})[Number(s)] ?? '未转交' }
function transferTag(s) { return Number(s) === 2 ? 'success' : Number(s) === 1 ? 'warning' : 'info' }
function appealText(s) { return ({0:'待受理',1:'已受理',2:'已裁定',3:'不受理'})[Number(s)] ?? '待受理' }
function appealTag(s) { return Number(s) === 2 ? 'success' : Number(s) === 1 ? 'primary' : Number(s) === 3 ? 'info' : 'warning' }
function suspendText(row) { return Number(row.waived) ? '已豁免' : Number(row.exec_status) === 1 ? '已执行' : '待执行' }
function suspendTag(row) { return Number(row.waived) ? 'info' : Number(row.exec_status) === 1 ? 'success' : 'warning' }
function openTransfer(row) {
  transferForm.report_id = row.id; transferForm.to_org_id = null; transferForm.reason = ''
  transferDlg.value = true
}
function openCheck(row) {
  checkForm.report_id = row.id; checkForm.opinion = ''
  checkDlg.value = true
}
function openClose(row) {
  closeForm.report_id = row.id; closeForm.result = ''
  closeDlg.value = true
}
async function doAccept(row, accept) {
  await request.post('/m07/appeal/accept', { appeal_id: row.id, accept })
  ElMessage.success(accept ? '已受理，将组织复核裁定' : '已标记为不予受理'); load()
}
async function doClose() {
  await request.post('/m07/case/close', { ...closeForm })
  ElMessage.success('案件已结案'); closeDlg.value = false; load()
}
async function doTransfer() {
  await request.post('/m07/transfer', { ...transferForm })
  ElMessage.success('已转交，接收学院负责人会收到通知'); transferDlg.value = false; load()
}
async function doCheck() {
  await request.post('/m07/transfer', { ...checkForm })
  ElMessage.success('核查意见已提交'); checkDlg.value = false; load()
}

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
  const [f, s, a, m, r, c, t] = await Promise.all([
    request.get('/m07/fouls'), request.get('/m07/suspensions'), request.get('/m07/appeals'),
    request.get('/m06/matches'), request.get('/m07/reports'),
    request.get('/data/d04_college', { params: { size: 100 } }),
    request.get('/m07/appeal-timeline')
  ])
  fouls.value = f || []; suspensions.value = s || []; appeals.value = a || []
  reports.value = r || []; colleges.value = c?.rows || []; timeline.value = t || []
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

<style scoped>
.tl-time{font-size:12px;color:#94a3b8;font-weight:normal}
.tl-desc{font-size:12px;color:#64748b;line-height:1.6}
.tl-hint{font-size:12px;color:#64748b;margin:10px 0 0}
</style>

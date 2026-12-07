<template>
<div class="page">
  <div class="card">
    <el-tabs v-model="tab" type="border-card">

      <!-- 1. 执裁任务 -->
      <el-tab-pane label="执裁任务" name="task">
        <el-table :data="tasks" border stripe size="small" max-height="380">
          <el-table-column prop="match_no" label="场次" width="130" />
          <el-table-column prop="match_time" label="开赛时间" width="175" />
          <el-table-column prop="home_name" label="主队" />
          <el-table-column prop="away_name" label="客队" />
          <el-table-column prop="venue_name" label="场地" width="150" />
          <el-table-column prop="role_type" label="执裁角色" width="100">
            <template #default="{row}">{{ roleTypeName(row.role_type) }}</template>
          </el-table-column>
          <el-table-column prop="assign_status" label="状态" width="110">
            <template #default="{row}">
              <el-tag size="small" :type="row.assign_status === 1 ? 'success' : row.assign_status === 2 ? 'warning' : 'info'">
                {{ row.assign_status === 1 ? '已确认' : row.assign_status === 2 ? '申请变更' : '待确认' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{row}">
              <el-button size="small" text type="success" :disabled="row.assign_status === 1" @click="confirmTask(row)">确认</el-button>
              <el-button size="small" text type="warning" :disabled="row.assign_status === 2" @click="changeTask(row)">申请变更</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 2. 赛前核对 -->
      <el-tab-pane label="赛前核对" name="precheck">
        <div class="toolbar">
          <el-select v-model="preMatch" placeholder="选择比赛" style="width:340px" @change="loadPrecheck">
            <el-option v-for="m in matches" :key="m.id" :label="m.match_no + ' ' + (m.home_name||'') + ' vs ' + (m.away_name||'')" :value="m.id" />
          </el-select>
          <el-button @click="loadPrecheck">重新核对</el-button>
          <el-button type="success" :disabled="!pre?.can_start" @click="startMatch">可以开赛</el-button>
        </div>
        <template v-if="pre">
          <el-alert :type="pre.conflicts?.length ? 'error' : 'success'" :closable="false" show-icon style="margin:10px 0">
            {{ pre.tip }}
          </el-alert>
          <div class="two">
            <div>
              <h4>{{ pre.match?.home_name }} 名单（{{ pre.home_roster?.length || 0 }} 人）</h4>
              <el-table :data="pre.home_roster" border size="small" max-height="240">
                <el-table-column prop="jersey_no" label="号码" width="70" />
                <el-table-column prop="player_name" label="球员" />
                <el-table-column prop="position" label="位置" width="90" />
              </el-table>
            </div>
            <div>
              <h4>{{ pre.match?.away_name }} 名单（{{ pre.away_roster?.length || 0 }} 人）</h4>
              <el-table :data="pre.away_roster" border size="small" max-height="240">
                <el-table-column prop="jersey_no" label="号码" width="70" />
                <el-table-column prop="player_name" label="球员" />
                <el-table-column prop="position" label="位置" width="90" />
              </el-table>
            </div>
          </div>
          <h4 style="margin-top:14px">停赛名单（本赛事未执行完）</h4>
          <el-table :data="pre.suspensions" border size="small" max-height="180">
            <el-table-column prop="player_name" label="球员" width="150" />
            <el-table-column prop="source_card" label="依据" />
            <el-table-column prop="suspend_rounds" label="停赛场次" width="100" />
          </el-table>
          <template v-if="pre.conflicts?.length">
            <h4 style="margin-top:14px;color:#dc2626">冲突：停赛球员仍在名单中</h4>
            <el-table :data="pre.conflicts" border size="small">
              <el-table-column prop="team_name" label="队伍" width="160" />
              <el-table-column prop="jersey_no" label="号码" width="70" />
              <el-table-column prop="player_name" label="球员" width="150" />
              <el-table-column prop="reason" label="停赛依据" />
            </el-table>
          </template>
        </template>
      </el-tab-pane>

      <!-- 3. 赛况与事件 -->
      <el-tab-pane label="赛况录入" name="score">
        <h4>比分录入</h4>
        <div class="toolbar">
          <el-select v-model="form.match_id" placeholder="选择比赛" style="width:320px" @change="loadSuggestion">
            <el-option v-for="m in matches" :key="m.id" :label="m.match_no + ' ' + (m.home_name||'') + ' vs ' + (m.away_name||'') + ' [' + (m.score_status || '待开赛') + ']'" :value="m.id" />
          </el-select>
          <el-input-number v-model="form.home" :min="0" />
          <span class="muted">:</span>
          <el-input-number v-model="form.away" :min="0" />
          <el-button v-if="can('score.record')" type="primary" @click="doRecord">录入比分</el-button>
          <span v-if="suggestion" class="muted">按事件统计应为 {{ suggestion.home }}:{{ suggestion.away }}</span>
          <el-button v-if="suggestion" size="small" @click="fillByEvents">按事件填充</el-button>
        </div>
        <p v-if="suggestion" class="muted" style="margin-top:6px">{{ suggestion.tip }}</p>

        <h4 style="margin-top:16px">事件录入</h4>
        <div class="toolbar">
          <el-select v-model="ev.match_id" placeholder="比赛" style="width:250px" @change="loadEvents">
            <el-option v-for="m in matches" :key="m.id" :label="m.match_no + ' ' + (m.home_name||'') + ' vs ' + (m.away_name||'')" :value="m.id" />
          </el-select>
          <el-input-number v-model="ev.minute" :min="0" :max="120" placeholder="分钟" style="width:110px" />
          <el-select v-model="ev.event_type" style="width:110px">
            <el-option v-for="t in eventTypes" :key="t" :label="t" :value="t" />
          </el-select>
          <el-input-number v-model="ev.player_id" :min="0" placeholder="球员ID" style="width:130px" />
          <el-input-number v-model="ev.team_id" :min="0" placeholder="队伍ID" style="width:130px" />
          <el-button type="primary" @click="doEvent">录入事件</el-button>
        </div>
        <el-table :data="events" border stripe size="small" max-height="260">
          <el-table-column prop="event_minute" label="分钟" width="80" />
          <el-table-column prop="event_type" label="类型" width="100" />
          <el-table-column prop="player_name" label="球员" width="150" />
          <el-table-column prop="team_name" label="队伍" />
        </el-table>

        <h4 style="margin-top:16px">红黄牌判罚</h4>
        <div class="toolbar">
          <el-select v-model="cardForm.match_id" placeholder="选择比赛" style="width:280px" @change="loadCardPlayers">
            <el-option v-for="m in matches" :key="m.id" :label="m.match_no + ' ' + (m.home_name||'') + ' vs ' + (m.away_name||'')" :value="m.id" />
          </el-select>
          <el-select v-model="cardForm.player_id" placeholder="选择球员" style="width:160px" filterable>
            <el-option v-for="p in cardPlayers" :key="p.user_id" :label="(p.player_name || p.account_no || '球员') + ' · ' + p.jersey_no + '号'" :value="p.user_id" />
          </el-select>
          <el-select v-model="cardForm.card_type" style="width:110px">
            <el-option label="黄牌" :value="1" /><el-option label="红牌" :value="2" />
          </el-select>
          <el-input v-model="cardForm.foul_desc" placeholder="判罚说明" style="width:180px" />
          <el-button type="primary" @click="doCard">录入判罚</el-button>
        </div>
        <el-table :data="fouls" border stripe size="small" max-height="240">
          <el-table-column prop="match_no" label="场次" width="130" />
          <el-table-column prop="player_name" label="球员" width="140" />
          <el-table-column prop="event_name" label="赛事" />
          <el-table-column prop="card_type" label="牌型" width="90">
            <template #default="{row}"><el-tag size="small" :type="row.card_type === 2 ? 'danger' : 'warning'">{{ row.card_type === 2 ? '红牌' : '黄牌' }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="foul_desc" label="说明" />
        </el-table>
      </el-tab-pane>

      <!-- 4. 异常上报 -->
      <el-tab-pane label="异常上报" name="abnormal">
        <div class="toolbar">
          <el-select v-model="ab.match_id" placeholder="选择比赛" style="width:300px">
            <el-option v-for="m in matches" :key="m.id" :label="m.match_no + ' ' + (m.home_name||'') + ' vs ' + (m.away_name||'')" :value="m.id" />
          </el-select>
          <el-select v-model="ab.type" style="width:180px">
            <el-option v-for="t in abnormalTypes" :key="t" :label="t" :value="t" />
          </el-select>
          <el-checkbox v-model="ab.abort">中止比赛并挂起</el-checkbox>
        </div>
        <el-input v-model="ab.desc" type="textarea" :rows="3" placeholder="请描述现场情况与处理措施" style="max-width:720px" />
        <div style="margin-top:10px"><el-button type="danger" plain @click="doAbnormal">提交异常上报</el-button></div>
      </el-tab-pane>

      <!-- 5. 记录单 -->
      <el-tab-pane label="记录单" name="sheet">
        <div class="toolbar">
          <el-select v-model="sheetMatch" placeholder="选择比赛" style="width:320px" @change="loadSheet">
            <el-option v-for="m in matches" :key="m.id" :label="m.match_no + ' ' + (m.home_name||'') + ' vs ' + (m.away_name||'')" :value="m.id" />
          </el-select>
          <el-button type="primary" @click="genSheet">生成记录单</el-button>
        </div>
        <template v-if="sheet">
          <el-descriptions :column="3" border size="small" style="margin-top:12px">
            <el-descriptions-item label="记录单号">#{{ sheet.id }}</el-descriptions-item>
            <el-descriptions-item label="比赛">#{{ sheet.match_id }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag size="small" :type="sheet.check_status === 1 ? 'success' : 'info'">
                {{ sheet.check_status === 1 ? '已报送' : '待签字' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="裁判签字">{{ sheet.referee_sign_time || '—' }}</el-descriptions-item>
            <el-descriptions-item label="主队队长">{{ sheet.home_sign_time || '—' }}</el-descriptions-item>
            <el-descriptions-item label="客队队长">{{ sheet.away_sign_time || '—' }}</el-descriptions-item>
          </el-descriptions>
          <div class="toolbar" style="margin-top:12px">
            <el-button size="small" :disabled="sheet.check_status === 1" @click="signSheet('referee')">裁判签字</el-button>
            <el-button size="small" :disabled="sheet.check_status === 1" @click="signSheet('home')">代录主队队长签字</el-button>
            <el-button size="small" :disabled="sheet.check_status === 1" @click="signSheet('away')">代录客队队长签字</el-button>
            <el-button size="small" type="primary" :disabled="!sheetAllSigned || sheet.check_status === 1" @click="submitSheet">报送学校端</el-button>
          </div>
          <FileUpload v-if="sheet" bizType="判罚凭证" :bizId="sheet.id" title="队长签字凭证" />
          <div v-if="proofs.length" style="margin-top:8px">
            <span class="muted">已上传凭证：</span>
            <el-tag v-for="p in proofs" :key="p.id" size="small" style="margin-right:6px">{{ p.file_name }}</el-tag>
          </div>
          <h4 style="margin-top:14px">本场事件时间轴</h4>
          <el-table :data="sheetEvents" border size="small" max-height="220">
            <el-table-column prop="event_minute" label="分钟" width="80" />
            <el-table-column prop="event_type" label="类型" width="110" />
            <el-table-column prop="player_name" label="球员" width="150" />
            <el-table-column prop="team_name" label="队伍" />
          </el-table>
        </template>
        <el-empty v-else description="选择比赛后可生成记录单" />
      </el-tab-pane>

      <!-- 6. 执裁档案 -->
      <el-tab-pane label="执裁档案" name="stats">
        <el-row :gutter="12">
          <el-col :span="6" v-for="c in statCards" :key="c.label">
            <div class="stat">
              <div class="sv">{{ c.value }}</div>
              <div class="sl">{{ c.label }}</div>
            </div>
          </el-col>
        </el-row>
      </el-tab-pane>

    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'
import FileUpload from '../components/FileUpload.vue'
import { can, is } from '../utils/perm'

const roleTypeName = v => ({ 1: '主裁', 2: '助理裁判', 3: '第四官员' })[v] ?? v
const tab = ref('task')
const tasks = ref([]), matches = ref([]), fouls = ref([]), events = ref([])
const form = reactive({ match_id: null, home: 1, away: 0 })
const suggestion = ref(null)
const cardForm = reactive({ match_id: null, player_id: null, card_type: 1, foul_desc: '' })
const cardPlayers = ref([])
async function loadCardPlayers() {
  cardPlayers.value = []; cardForm.player_id = null
  if (!cardForm.match_id) return
  const p = await request.get('/m05/precheck/' + cardForm.match_id).catch(() => null)
  if (!p) return
  cardPlayers.value = [...(p.home_roster || []), ...(p.away_roster || [])]
}
const eventTypes = ['进球', '点球', '乌龙球', '助攻', '换人', '补时']
const abnormalTypes = ['场外人员闯入', '天气中断', '球队罢赛', '设施故障']

/* 赛前核对 */
const preMatch = ref(null), pre = ref(null)
/* 事件 */
const ev = reactive({ match_id: null, minute: 0, event_type: '进球', player_id: 0, team_id: 0 })
/* 异常 */
const ab = reactive({ match_id: null, type: '天气中断', desc: '', abort: false })
/* 记录单 */
const sheetMatch = ref(null), sheet = ref(null), sheetEvents = ref([]), sheetAllSigned = ref(false)
const proofs = ref([])
/* 档案 */
const stats = ref(null)
const statCards = computed(() => stats.value ? [
  { label: '指派场次', value: stats.value.assigned_count ?? 0 },
  { label: '已录赛况场次', value: stats.value.recorded_count ?? 0 },
  { label: '出牌总数（黄/红）', value: (stats.value.yellow_count ?? 0) + ' / ' + (stats.value.red_count ?? 0) },
  { label: '场均出牌', value: stats.value.avg_card ?? 0 }
] : [])

async function load() {
  const t = await request.get('/m05/tasks')
  tasks.value = t || []
  // 裁判只能处理本人被指派的比赛，比赛下拉从执裁任务派生；学校端保留全量视图
  if (is('SCHOOL')) {
    matches.value = await request.get('/m06/matches') || []
  } else {
    matches.value = tasks.value.map(x => ({
      id: x.match_id, match_no: x.match_no, match_time: x.match_time,
      home_name: x.home_name, away_name: x.away_name
    }))
  }
  if (can('disc.card')) fouls.value = await request.get('/m07/fouls') || []
  stats.value = await request.get('/m05/referee-stats').catch(() => null)
  if (matches.value.length && !preMatch.value) preMatch.value = matches.value[0].id
}

async function confirmTask(row) {
  await request.post('/m05/task/confirm', { id: row.id })
  ElMessage.success('执裁任务已确认'); load()
}
async function changeTask(row) {
  try {
    const { value } = await ElMessageBox.prompt('请说明变更原因（不少于 5 字）', '提交变更申请',
      { inputPlaceholder: '如：与本单位课程考试时间冲突' })
    if (!value || value.trim().length < 5) {
      ElMessage.warning('变更原因不少于 5 个字')
      return
    }
    await request.post('/m05/task/change', { id: row.id, reason: value })
    ElMessage.success('变更申请已提交，待学校端改派'); load()
  } catch (e) { /* 取消 */ }
}

async function loadPrecheck() {
  if (!preMatch.value) return
  pre.value = await request.get('/m05/precheck/' + preMatch.value)
}
async function startMatch() {
  await request.post('/m05/precheck/confirm', { match_id: preMatch.value })
  ElMessage.success('赛前核对通过，比赛已置为「进行中」')
  loadPrecheck(); load()
}

async function loadSuggestion() {
  suggestion.value = null
  if (!form.match_id) return
  suggestion.value = await request.get('/m05/score-suggestion', { params: { matchId: form.match_id } }).catch(() => null)
}
function fillByEvents() {
  if (!suggestion.value) return
  form.home = Number(suggestion.value.home || 0)
  form.away = Number(suggestion.value.away || 0)
  ElMessage.info('已按事件填入比分，请核对后再录入')
}
async function doRecord() {
  if (!form.match_id) return ElMessage.warning('请先选择比赛')
  const cur = matches.value.find(m => m.id === form.match_id)
  let reason = ''
  // 已有成绩记录时属于「修改比分」，必须填原因（最多 2 次，消息留痕）
  if (cur && cur.score_status === '待确认') {
    try {
      const { value } = await ElMessageBox.prompt('本次是修改已录入的比分，请填写修改原因（不少于 4 个字）', '修改比分',
        { inputPlaceholder: '如：裁判核对记录单后发现比分笔误', confirmButtonText: '确认修改' })
      if (!value || value.trim().length < 4) return ElMessage.warning('修改原因不少于 4 个字')
      reason = value
    } catch (e) { return }
  }
  await request.post('/m06/record', { match_id: form.match_id, home: form.home, away: form.away, reason })
  ElMessage.success('赛况录入成功，成绩进入「待确认」'); load(); loadSuggestion()
}
async function loadEvents() {
  if (!ev.match_id) return
  events.value = await request.get('/m05/events', { params: { matchId: ev.match_id } })
}
async function doEvent() {
  if (!ev.match_id) return ElMessage.warning('请先选择比赛')
  await request.post('/m05/event', {
    match_id: ev.match_id, minute: ev.minute, event_type: ev.event_type,
    player_id: ev.player_id || 0, team_id: ev.team_id || 0
  })
  ElMessage.success('事件已录入'); loadEvents()
}
async function doCard() {
  if (!cardForm.match_id) return ElMessage.warning('请先选择比赛')
  const r = await request.post('/m07/card', { ...cardForm })
  ElMessage.success(r?.suspension ? '判罚已录入，并自动触发停赛' : '判罚已录入'); load()
}
async function doAbnormal() {
  if (!ab.match_id) return ElMessage.warning('请先选择比赛')
  if (!ab.desc || ab.desc.length < 5) return ElMessage.warning('请描述现场情况（不少于 5 字）')
  const r = await request.post('/m05/abnormal', {
    match_id: ab.match_id, type: ab.type, desc: ab.desc, abort: ab.abort ? 1 : 0
  })
  ElMessage.success(r?.tip || '异常已上报'); load()
}

async function loadSheet() {
  if (!sheetMatch.value) return
  const d = await request.get('/m05/recordsheet', { params: { matchId: sheetMatch.value } })
  sheet.value = d?.sheet || null
  sheetEvents.value = d?.events || []
  sheetAllSigned.value = !!d?.all_signed
  proofs.value = sheet.value ? await request.get('/file/list', { params: { bizType: '判罚凭证', bizId: sheet.value.id } }).catch(() => []) || [] : []
}
async function genSheet() {
  if (!sheetMatch.value) return ElMessage.warning('请先选择比赛')
  await request.post('/m05/recordsheet/generate', { match_id: sheetMatch.value })
  ElMessage.success('记录单已生成'); loadSheet()
}
async function signSheet(role) {
  if (!sheet.value) return ElMessage.warning('请先生成记录单')
  await request.post('/m05/recordsheet/sign', { record_id: sheet.value.id, role })
  ElMessage.success('签字成功'); loadSheet()
}
async function submitSheet() {
  if (!sheet.value) return
  await request.post('/m05/recordsheet/submit', { record_id: sheet.value.id })
  ElMessage.success('记录单已报送，数据锁定'); loadSheet()
}

onMounted(load)
</script>

<style scoped>
.two{display:grid;grid-template-columns:1fr 1fr;gap:16px}
.two h4{margin:0 0 8px;font-size:13px;color:#334155}
h4{font-size:13px;color:#334155;margin:0 0 8px}
.stat{background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:16px;text-align:center}
.sv{font-size:24px;font-weight:700;color:#1d4ed8}
.sl{font-size:12px;color:#64748b;margin-top:4px}
</style>

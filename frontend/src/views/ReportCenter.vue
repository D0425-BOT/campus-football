<template>
<div class="page">
  <div class="card">
    <h3>报表中心</h3>
    <PageTip text="按赛季、赛事汇总成绩、射手、停赛与判罚数据；选好报表点导出即可保存为 CSV，用 Excel 打开。" />
    <div class="toolbar">
      <el-select v-model="report" style="width:200px" placeholder="选择报表">
        <el-option v-for="r in reports" :key="r.key" :label="r.name" :value="r.key" />
      </el-select>
      <el-select v-model="eventId" style="width:220px" placeholder="全部赛事" clearable>
        <el-option label="全部赛事" :value="0" />
        <el-option v-for="e in events" :key="e.id" :label="e.event_name" :value="e.id" />
      </el-select>
      <el-button type="primary" :icon="Download" :loading="loading" @click="exportCsv">导出 CSV</el-button>
      <el-button @click="load">刷新</el-button>
    </div>
  </div>

  <div class="card">
    <h3>{{ current?.name }}（{{ rows.length }} 条）</h3>
    <el-table :data="rows" border stripe size="small" max-height="560" v-loading="loading">
      <el-table-column v-for="c in current?.cols || []" :key="c.prop" :prop="c.prop"
                       :label="c.label" :width="c.width" min-width="120" />
    </el-table>
    <el-empty v-if="!rows.length && !loading" description="暂无数据" />
  </div>
</div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Download } from '@element-plus/icons-vue'
import request from '../api/request'

const reports = [
  { key: 'standings', name: '赛季积分榜', data: 'standings', cols: [
    { prop:'team_name', label:'队伍' }, { prop:'played', label:'场次', width:90 },
    { prop:'win', label:'胜', width:70 }, { prop:'draw', label:'平', width:70 },
    { prop:'lose', label:'负', width:70 }, { prop:'goals_for', label:'进球', width:80 },
    { prop:'goals_against', label:'失球', width:80 }, { prop:'points', label:'积分', width:80 } ] },
  { key: 'scorers', name: '射手榜', data: 'scorers', cols: [
    { prop:'player_name', label:'球员' }, { prop:'team_name', label:'队伍' },
    { prop:'goals', label:'进球数', width:100 } ] },
  { key: 'suspensions', name: '停赛统计', data: 'suspensions', cols: [
    { prop:'player_name', label:'球员' }, { prop:'event_name', label:'赛事' },
    { prop:'source_card', label:'依据', width:140 }, { prop:'suspend_rounds', label:'停赛场次', width:110 },
    { prop:'waived', label:'是否撤销', width:100, map: v => Number(v) ? '已撤销' : '生效' } ] },
  { key: 'score_status', name: '成绩状态分布', data: 'score_status', cols: [
    { prop:'score_status', label:'状态' }, { prop:'cnt', label:'场次数', width:100 } ] },
  { key: 'card_stat', name: '判罚统计', data: 'card_stat', cols: [
    { prop:'card_type', label:'牌型', width:100, map: v => Number(v) === 2 ? '红牌' : '黄牌' },
    { prop:'cnt', label:'数量', width:100 } ] }
]
const report = ref('standings')
const eventId = ref(0)
const events = ref([])
const raw = ref({})
const loading = ref(false)
const current = computed(() => reports.find(r => r.key === report.value))
const rows = computed(() => {
  const list = raw.value[current.value?.data] || []
  // 码值列转成中文，导出与页面展示一致
  return list.map(row => {
    const out = { ...row }
    for (const c of current.value?.cols || []) if (c.map && out[c.prop] !== undefined) out[c.prop] = c.map(out[c.prop])
    return out
  })
})

async function load() {
  loading.value = true
  try { raw.value = await request.get('/query/report-data', { params: { eventId: eventId.value } }) || {} }
  catch (e) { raw.value = {} }
  finally { loading.value = false }
}
function exportCsv() {
  const cols = current.value?.cols || []
  if (!rows.value.length) { ElMessage.warning('当前报表没有可导出的数据'); return }
  const esc = v => '"' + String(v ?? '').replace(/"/g, '""') + '"'
  const lines = [cols.map(c => esc(c.label)).join(',')]
  for (const r of rows.value) lines.push(cols.map(c => esc(r[c.prop])).join(','))
  const blob = new Blob(['\ufeff' + lines.join('\n')], { type: 'text/csv;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = current.value.name + '_' + new Date().toISOString().slice(0, 10) + '.csv'
  a.click()
  URL.revokeObjectURL(a.href)
  ElMessage.success('已导出 ' + rows.value.length + ' 条')
}
onMounted(async () => {
  try {
    const d = await request.get('/data/d10_event', { params: { size: 200 } })
    events.value = (d?.rows || []).filter(e => Number(e.status) === 1)
  } catch (e) { events.value = [] }
  load()
})
</script>
<style scoped>
.page{padding:0}
.card{background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:18px 22px;margin-bottom:16px}
.card h3{font-size:15px;margin:0 0 12px;color:#1f2937}
.toolbar{display:flex;gap:10px;align-items:center;flex-wrap:wrap}
</style>

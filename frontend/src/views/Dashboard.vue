<template>
<div class="page">
  <div class="card"><h3>数据看板</h3><p class="desc">参赛规模、比赛完成率、判罚分布与队伍排名，支持按赛季、赛事查看。</p></div>
  <div class="grid">
    <div class="stat"><div class="label">比赛总场次</div><div class="value">{{ d.match_count || 0 }}</div><div class="sub">{{ d.season?.season_name || '全部赛季' }}</div></div>
    <div class="stat"><div class="label">参赛队伍</div><div class="value">{{ d.team_count || 0 }}</div><div class="sub">参赛学院</div></div>
    <div class="stat"><div class="label">判罚记录</div><div class="value">{{ cardTotal }}</div><div class="sub">黄牌 + 红牌</div></div>
    <div class="stat"><div class="label">待办事项</div><div class="value">{{ d.todos?.length || 0 }}</div><div class="sub">未办结</div></div>
  </div>
  <div class="card" style="margin-top:14px">
    <div class="grid" style="grid-template-columns:repeat(auto-fit,minmax(360px,1fr))">
      <div ref="statusEl" style="height:300px"></div>
      <div ref="cardEl" style="height:300px"></div>
      <div ref="pointsEl" style="height:300px"></div>
      <div ref="scorerEl" style="height:300px"></div>
    </div>
  </div>
  <div class="card">
    <h3>常用规则</h3>
    <el-descriptions :column="3" border size="small" v-if="d.rules">
      <el-descriptions-item label="黄牌上限">{{ d.rules.card_limit }} 张</el-descriptions-item>
      <el-descriptions-item label="停赛场次">{{ d.rules.suspend_rounds }} 场</el-descriptions-item>
      <el-descriptions-item label="名单人数">{{ d.rules.roster_min }}–{{ d.rules.roster_max }} 人</el-descriptions-item>
      <el-descriptions-item label="申诉时限">{{ d.rules.appeal_hours }} 小时</el-descriptions-item>
      <el-descriptions-item label="公示期">{{ d.rules.publicity_hours }} 小时</el-descriptions-item>
      <el-descriptions-item label="同队间隔">≥ {{ d.rules.min_match_interval_hours }} 小时</el-descriptions-item>
    </el-descriptions>
  </div>
</div>
</template>
<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import request from '../api/request'
const d = ref({})
const statusEl = ref(), cardEl = ref(), pointsEl = ref(), scorerEl = ref()
const charts = []
const cardTotal = computed(() => (d.value.card_stat || []).reduce((a,b) => a + Number(b.cnt), 0))
function draw(el, option) { if (el) { const c = echarts.init(el); c.setOption(option); charts.push(c) } }
onUnmounted(() => { charts.forEach(c => c.dispose()); charts.length = 0 })
onMounted(async () => {
  try { d.value = await request.get('/query/dashboard') || {} } catch (e) { d.value = {} }
  await nextTick()
  draw(statusEl.value, {
    title: { text: '成绩状态分布', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: {}, series: [{ type: 'pie', radius: '60%',
      data: (d.value.score_status || []).map(x => ({ name: x.score_status, value: x.cnt })) }]
  })
  draw(cardEl.value, {
    title: { text: '判罚分布', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: {}, xAxis: { type: 'category', data: (d.value.card_stat||[]).map(x => Number(x.card_type)===2?'红牌':'黄牌') },
    yAxis: { type: 'value' }, series: [{ type: 'bar', data: (d.value.card_stat||[]).map(x => x.cnt),
      itemStyle: { color: '#f59e0b' } }]
  })
  draw(pointsEl.value, {
    title: { text: '队伍积分', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: {}, xAxis: { type: 'category', data: (d.value.standings||[]).map(x => x.team_name), axisLabel: { rotate: 30, fontSize: 9 } },
    yAxis: { type: 'value' }, series: [{ type: 'bar', data: (d.value.standings||[]).map(x => x.points),
      itemStyle: { color: '#2563eb' } }]
  })
  draw(scorerEl.value, {
    title: { text: '射手榜 Top', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: {}, xAxis: { type: 'category', data: (d.value.scorers||[]).slice(0,8).map(x => x.player_name), axisLabel: { rotate: 30, fontSize: 9 } },
    yAxis: { type: 'value' }, series: [{ type: 'bar', data: (d.value.scorers||[]).slice(0,8).map(x => x.goals),
      itemStyle: { color: '#16a34a' } }]
  })
})
</script>

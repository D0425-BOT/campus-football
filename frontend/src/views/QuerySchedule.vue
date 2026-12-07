<template>
<div class="page">
  <div class="card">
    <h3>赛事查询与榜单</h3>
    <p class="desc">按赛季、赛事、轮次、学院筛选；查看赛程表、积分榜、射手榜、停赛名单与已公示成绩。</p>
    <div class="toolbar">
      <el-select v-model="eventId" style="width:230px" @change="load">
        <el-option label="全部赛事" :value="0" />
        <el-option v-for="e in events" :key="e.id" :label="e.event_name" :value="e.id" />
      </el-select>
      <el-button @click="load">刷新</el-button>
    </div>
  </div>
  <div class="card">
    <el-tabs v-model="tab" type="border-card">
      <el-tab-pane label="赛程表" name="schedule">
        <el-table :data="schedule" border stripe size="small" max-height="430">
          <el-table-column prop="match_no" label="场次" width="140" />
          <el-table-column prop="home_name" label="主队" />
          <el-table-column prop="away_name" label="客队" />
          <el-table-column prop="venue_name" label="场地" width="150" />
          <el-table-column prop="match_time" label="开赛时间" width="190" />
          <el-table-column prop="round_no" label="轮次" width="80" />
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="积分榜" name="standings">
        <el-table :data="standings" border stripe size="small" max-height="430">
          <el-table-column prop="team_name" label="队伍" />
          <el-table-column prop="played" label="已赛" width="90" />
          <el-table-column prop="win" label="胜" width="80" />
          <el-table-column prop="draw" label="平" width="80" />
          <el-table-column prop="lose" label="负" width="80" />
          <el-table-column prop="goals_for" label="进球" width="90" />
          <el-table-column prop="points" label="积分" width="90">
            <template #default="{row}"><b style="color:#2563eb">{{ row.points }}</b></template>
          </el-table-column>
        </el-table>
        <p class="muted" style="margin-top:8px">积分规则：胜 3 分、平 1 分、负 0 分。</p>
      </el-tab-pane>
      <el-tab-pane label="射手榜" name="scorers">
        <el-table :data="scorers" border stripe size="small" max-height="430">
          <el-table-column prop="player_name" label="球员" />
          <el-table-column prop="team_name" label="队伍" />
          <el-table-column prop="goals" label="进球数" width="120" />
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="成绩公示" name="scores">
        <el-table :data="scores" border stripe size="small" max-height="430">
          <el-table-column prop="match_no" label="场次" width="140" />
          <el-table-column prop="home_name" label="主队" />
          <el-table-column prop="away_name" label="客队" />
          <el-table-column prop="home_score" label="主" width="70" />
          <el-table-column prop="away_score" label="客" width="70" />
          <el-table-column prop="score_status" label="状态" width="120" />
          <el-table-column prop="publish_time" label="公示时间" width="190" />
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="停赛名单" name="susp">
        <el-table :data="suspensions" border stripe size="small" max-height="430">
          <el-table-column prop="player_name" label="球员" width="160" />
          <el-table-column prop="event_name" label="赛事" width="220" />
          <el-table-column prop="source_card" label="依据" width="150" />
          <el-table-column prop="suspend_rounds" label="停赛场次" width="110" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import request from '../api/request'
const tab = ref('schedule'), eventId = ref(0)
const schedule = ref([]), standings = ref([]), scorers = ref([]), scores = ref([]), suspensions = ref([])
const events = ref([])
async function load() {
  const p = { eventId: eventId.value }
  const [a,b,c,d,e] = await Promise.all([
    request.get('/query/schedule', { params: p }), request.get('/query/standings', { params: p }),
    request.get('/query/scorers', { params: p }), request.get('/query/scores', { params: p }),
    request.get('/query/suspensions')
  ])
  schedule.value = a || []; standings.value = b || []; scorers.value = c || []
  scores.value = d || []; suspensions.value = e || []
}
async function loadEvents() {
  const d = await request.get('/data/d10_event', { params: { size: 200 } })
  events.value = (d?.rows || []).filter(e => Number(e.status) === 1)
}
onMounted(async () => { await loadEvents(); await load() })
</script>

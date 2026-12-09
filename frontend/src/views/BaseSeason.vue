<template>
<div class="page">
  <div class="card"><h3>赛季、赛事与基础数据维护</h3></div>
  <div class="card">
    <el-tabs v-model="active" type="border-card">
      <el-tab-pane label="赛季管理" name="d08_season"><CrudTable :key="active + '-' + refreshKey" v-bind="S.d08_season" table="d08_season" @saved="onSaved" /></el-tab-pane>
      <el-tab-pane label="赛事配置" name="d10_event">
        <PageTip text="这里只做赛事建档与参数配置。新建赛事默认是草稿，学院端看不到；建档后请到「编排与赛程发布」页点「发布赛事（开放报名）」，才会开放报名并通知各院主教练。" />
        <CrudTable :key="active + '-' + refreshKey" v-bind="S.d10_event" table="d10_event" @saved="onSaved" />
      </el-tab-pane>
      <el-tab-pane label="学院维护" name="d04_college"><CrudTable v-bind="S.d04_college" table="d04_college" /></el-tab-pane>
      <el-tab-pane label="队伍建档" name="d05_team">
        <div class="filter-bar" style="display:flex;align-items:center;gap:10px;margin-bottom:12px">
          <span>按赛季筛选：</span>
          <el-select v-model="teamSeason" clearable placeholder="全部赛季" style="width:200px">
            <el-option v-for="s in seasons" :key="s.id" :label="s.season_name" :value="s.id" />
          </el-select>
        </div>
        <CrudTable v-bind="S.d05_team" table="d05_team" :filters="teamFilter" />
      </el-tab-pane>
      <el-tab-pane label="场地维护" name="d06_venue"><CrudTable v-bind="S.d06_venue" table="d06_venue" /></el-tab-pane>
      <el-tab-pane label="裁判档案" name="d07_referee"><CrudTable v-bind="S.d07_referee" table="d07_referee" /></el-tab-pane>
      <el-tab-pane label="竞赛规则" name="d09_rule"><CrudTable v-bind="S.d09_rule" table="d09_rule" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue'
import CrudTable from '../components/CrudTable.vue'
import PageTip from '../components/PageTip.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import request from '../api/request'
const active = ref('d08_season')
const refreshKey = ref(0)
// 队伍建档按赛季筛选：切换下拉即重新加载表格；清空=全部赛季
const seasons = ref([])
const teamSeason = ref(null)
const teamFilter = computed(() => teamSeason.value ? { season_id: teamSeason.value } : {})
onMounted(async () => {
  try {
    const d = await request.get('/data/d08_season', { params: { size: 200 }, silent: true })
    seasons.value = d?.rows || []
  } catch (e) { seasons.value = [] }
})
// 赛季状态变更后联动赛事状态，重建两个标签页的表格以刷新显示
function onSaved() { refreshKey.value++ }
</script>

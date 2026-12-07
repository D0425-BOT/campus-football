<template>
<div class="page">
  <div class="card"><h3>赛季、赛事与基础数据维护</h3><p class="desc">在这里维护赛季、赛事、学院、队伍、场地、裁判档案与竞赛规则。</p></div>
  <div class="card">
    <el-tabs v-model="active" type="border-card">
      <el-tab-pane label="赛季管理" name="d08_season"><CrudTable :key="active + '-' + refreshKey" v-bind="S.d08_season" table="d08_season" @saved="onSaved" /></el-tab-pane>
      <el-tab-pane label="赛事配置" name="d10_event"><CrudTable :key="active + '-' + refreshKey" v-bind="S.d10_event" table="d10_event" @saved="onSaved" /></el-tab-pane>
      <el-tab-pane label="学院维护" name="d04_college"><CrudTable v-bind="S.d04_college" table="d04_college" /></el-tab-pane>
      <el-tab-pane label="队伍建档" name="d05_team"><CrudTable v-bind="S.d05_team" table="d05_team" /></el-tab-pane>
      <el-tab-pane label="场地维护" name="d06_venue"><CrudTable v-bind="S.d06_venue" table="d06_venue" /></el-tab-pane>
      <el-tab-pane label="裁判档案" name="d07_referee"><CrudTable v-bind="S.d07_referee" table="d07_referee" /></el-tab-pane>
      <el-tab-pane label="竞赛规则" name="d09_rule"><CrudTable v-bind="S.d09_rule" table="d09_rule" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref } from 'vue'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
const active = ref('d08_season')
const refreshKey = ref(0)
// 赛季状态变更后联动赛事状态，重建两个标签页的表格以刷新显示
function onSaved() { refreshKey.value++ }
</script>

<template>
<div class="page">
  <div class="card"><h3>通知公告与待办</h3><p class="desc">按角色、学院、队伍定向发布；待办办结后自动关闭，超时标红提醒。</p></div>
  <div class="card">
    <el-tabs v-model="active" type="border-card">
      <el-tab-pane label="通知公告" name="d39_notice"><CrudTable v-bind="S.d39_notice" table="d39_notice" /></el-tab-pane>
      <el-tab-pane label="待办中心" name="d38_todo"><CrudTable v-bind="S.d38_todo" table="d38_todo" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref } from 'vue'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
const active = ref('d39_notice')
</script>

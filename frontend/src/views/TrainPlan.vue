<template>
<div class="page">
  <div class="card">
    <h3>训练与阵容管理</h3>
    <PageTip :text="is('COACH')
      ? '在这里编制并下发训练计划、提交出场阵容、跟踪伤病，并汇总训练出勤。'
      : '训练与阵容数据由教练端维护，这里只读查看。'" />
  </div>
  <div class="card">
    <el-tabs v-model="tab" type="border-card">
      <el-tab-pane label="训练计划" name="plan"><CrudTable v-bind="S.d28_training_plan" table="d28_training_plan" /></el-tab-pane>
      <el-tab-pane label="出场阵容" name="lineup"><CrudTable v-bind="S.d32_lineup" table="d32_lineup" /></el-tab-pane>
      <el-tab-pane label="出勤汇总" name="att"><CrudTable v-bind="S.d31_attendance" table="d31_attendance" /></el-tab-pane>
      <el-tab-pane label="伤病跟踪" name="injury"><CrudTable v-bind="S.d33_injury" table="d33_injury" /></el-tab-pane>
      <el-tab-pane label="训练评价" name="eval"><CrudTable v-bind="S.d34_training_eval" table="d34_training_eval" /></el-tab-pane>
      <el-tab-pane label="战术复盘" name="review"><CrudTable v-bind="S.d35_review" table="d35_review" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref } from 'vue'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import { is } from '../utils/perm'
const tab = ref('plan')
</script>

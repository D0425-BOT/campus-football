<template>
<div class="page">
  <div class="card"><h3>{{ canSeeTodo ? '通知公告与待办' : '通知公告' }}</h3></div>
  <div class="card">
    <el-tabs v-model="active" type="border-card">
      <el-tab-pane label="通知公告" name="d39_notice" lazy><CrudTable v-bind="S.d39_notice" table="d39_notice" /></el-tab-pane>
      <el-tab-pane v-if="canSeeTodo" label="待办中心" name="d38_todo" lazy><CrudTable v-bind="S.d38_todo" table="d38_todo" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, computed } from 'vue'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import { canReadTable } from '../utils/perm'
const active = ref('d39_notice')
// 待办中心原表含 receiver_id，只给学校端通用查看；其它端去「待办首页」看隔离后的自己的待办。
const canSeeTodo = computed(() => canReadTable('d38_todo'))
</script>

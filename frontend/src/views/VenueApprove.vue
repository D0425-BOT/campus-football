<template>
<div class="page">
  <div class="card">
    <h3>训练场地审批</h3>
    <PageTip text="在这里审批学院提交的场地申请。申请须提前 24 小时提交，每队每周不超过 5 个时段；若场地时段已被赛事或其它队伍占用，需改选时段。" />
    <div class="toolbar"><el-button @click="load">刷新</el-button><span class="muted">待审批 {{ pending }} 条</span></div>
  </div>
  <div class="card">
    <el-table :data="rows" border stripe size="small" empty-text="暂无场地申请" max-height="480">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="venue_id" label="场地ID" width="100" />
      <el-table-column prop="team_id" label="队伍ID" width="100" />
      <el-table-column prop="apply_date" label="申请日期" width="140" />
      <el-table-column prop="time_slot" label="时段" width="170" />
      <el-table-column prop="approve_status" label="审批状态" width="120">
        <template #default="{row}">
          <el-tag size="small" :type="row.approve_status === 1 ? 'success' : (row.approve_status === 2 ? 'danger' : 'warning')">
            {{ ({0:'待审批',1:'已通过',2:'已退回'})[row.approve_status] || '待审批' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="170" v-if="is('SCHOOL')">
        <template #default="{row}">
          <el-button size="small" text type="success" :disabled="row.approve_status === 1" @click="decide(row,1)">通过</el-button>
          <el-button size="small" text type="danger" :disabled="row.approve_status === 2" @click="decide(row,2)">退回</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { is, roleName } from '../utils/perm'
const rows = ref([])
const pending = computed(() => rows.value.filter(r => Number(r.approve_status) === 0).length)
async function load() {
  const d = await request.get('/data/d36_venue_apply', { params: { size: 200 } })
  rows.value = d?.rows || []
}
async function decide(row, status) {
  await request.put('/data/d36_venue_apply/' + row.id, { approve_status: status })
  ElMessage.success(status === 1 ? '审批通过，已同步教练' : '已退回并附占用日历供改选')
  load()
}
onMounted(load)
</script>

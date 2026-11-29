<template>
<div class="page">
  <div class="card">
    <h3>训练打卡与请假</h3>
    <PageTip text="在这里对已下发的训练计划打卡、提交请假申请；请假由教练端审批。" />
  </div>
  <div class="card">
    <el-tabs v-model="tab" type="border-card">
      <el-tab-pane label="训练打卡" name="checkin">
        <CrudTable v-bind="checkinSchema" table="d29_checkin" :filters="myFilter" />
      </el-tab-pane>
      <el-tab-pane label="请假申请" name="leave">
        <CrudTable v-bind="leaveSchema" table="d30_leave" :filters="myFilter" />
      </el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, computed } from 'vue'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import { useAuthStore } from '../store/auth'
const auth = useAuthStore()
const tab = ref('checkin')
const myId = computed(() => auth.user?.id ?? 5)
const myFilter = computed(() => ({ user_id: myId.value }))
function withMine(schema, title, desc) {
  return computed(() => ({
    ...schema, title, desc,
    fields: schema.fields.map(f => f.prop === 'user_id' ? { ...f, default: myId.value } : f)
  }))
}
const checkinSchema = withMine(S.d29_checkin, '我的训练打卡', '只显示本人打卡记录，新建时自动带出本人学号。')
const leaveSchema = withMine(S.d30_leave, '我的请假申请', '提交后由教练端审批。')
</script>

<template>
<div class="page">
  <div class="card">
    <el-tabs v-model="tab" type="border-card">
      <el-tab-pane label="训练打卡" name="checkin">
        <CrudTable v-bind="checkinSchema" table="d29_checkin" :filters="myFilter" />
      </el-tab-pane>
      <el-tab-pane label="请假申请" name="leave">
        <div class="toolbar">
          <el-button type="primary" @click="leaveDlg = true">提交请假申请</el-button>
        </div>
        <CrudTable v-bind="leaveSchema" table="d30_leave" :filters="myFilter" readonly ref="leaveTable" />
      </el-tab-pane>
    </el-tabs>
  </div>

  <el-dialog v-model="leaveDlg" title="提交请假申请" width="460px">
    <el-form :model="form" label-width="110px">
      <el-form-item label="训练计划">
        <el-select v-model="form.plan_id" style="width:100%" placeholder="选择训练计划" filterable>
          <el-option v-for="p in plans" :key="p.id" :label="(p.plan_week || '计划') + ' · ' + (p.plan_date || '')" :value="p.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="请假类型">
        <el-select v-model="form.leave_type" style="width:100%">
          <el-option label="病假" :value="1" /><el-option label="事假" :value="2" />
        </el-select>
      </el-form-item>
      <el-form-item label="请假事由"><el-input v-model="form.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="leaveDlg=false">取消</el-button>
      <el-button type="primary" @click="submitLeave">提交</el-button>
    </template>
  </el-dialog>
</div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import { useAuthStore } from '../store/auth'
import request from '../api/request'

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
const checkinSchema = withMine(S.d29_checkin, '我的训练打卡', '')
const leaveSchema = computed(() => ({
  ...S.d30_leave,
  title: '我的请假申请',
  columns: S.d30_leave.columns.filter(c => c.prop !== 'approver_id')
}))

const leaveDlg = ref(false), leaveTable = ref()
const plans = ref([])
const form = ref({ plan_id: null, leave_type: 1, reason: '' })
async function loadPlans() {
  const d = await request.get('/data/d28_training_plan', { params: { size: 200 } })
  plans.value = (d?.rows || []).filter(p => Number(p.publish_status) === 1)
}
async function submitLeave() {
  if (!form.value.plan_id) return ElMessage.warning('请选择训练计划')
  if (!form.value.reason || form.value.reason.trim().length < 3) return ElMessage.warning('请填写请假事由')
  await request.post('/m09/leave/apply', { ...form.value })
  ElMessage.success('请假已提交，等待教练审批')
  leaveDlg.value = false
  form.value = { plan_id: null, leave_type: 1, reason: '' }
  leaveTable.value?.load?.()
}
onMounted(loadPlans)
</script>

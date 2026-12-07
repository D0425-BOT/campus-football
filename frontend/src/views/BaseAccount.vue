<template>
<div class="page">
  <div class="card">
    <h3>账号与权限管理</h3>
  </div>

  <div class="card">
    <h3>开通 / 变更角色</h3>
    <el-form :inline="true" :model="grant" label-width="80px">
      <el-form-item label="账号">
        <el-input v-model="grant.accountNo" placeholder="学号 / 工号" style="width:180px" />
      </el-form-item>
      <el-form-item label="开通角色">
        <el-select v-model="grant.roleCode" style="width:170px">
          <el-option v-for="r in roles" :key="r.code" :label="r.name" :value="r.code" />
        </el-select>
      </el-form-item>
      <el-form-item :label="grant.roleCode === 'COLLEGE' ? '所属学院' : grant.roleCode === 'COACH' ? '所带队伍' : '归属'">
        <el-input v-model.number="grant.scopeId" :placeholder="scopeHint" style="width:170px"
                  :disabled="grant.roleCode !== 'COLLEGE' && grant.roleCode !== 'COACH'" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="granting" @click="doGrant">开 通</el-button>
      </el-form-item>
    </el-form>
    <el-alert v-if="lastGrant" type="success" :closable="false" show-icon style="margin-top:6px">
      已将账号 <b>{{ lastGrant.account_no }}</b> 的角色设置为 <b>{{ lastGrant.role_name }}</b>
      （数据范围 {{ scopeText(lastGrant) }}）。该账号需重新登录后菜单才会刷新。
    </el-alert>
  </div>

  <div class="card" v-if="can('account.logout')">
    <h3>账号注销（历史数据保留）</h3>
    <p class="desc">注销后该账号不能登录，但成绩、判罚、名单等历史记录全部保留；与「删除账号」不同，不会破坏数据关联。</p>
    <el-form :inline="true" label-width="90px">
      <el-form-item label="账号">
        <el-input v-model="logoutForm.accountNo" placeholder="学号 / 工号" style="width:180px" />
      </el-form-item>
      <el-form-item label="注销原因">
        <el-input v-model="logoutForm.reason" placeholder="如：毕业离校、重复建档" style="width:220px" />
      </el-form-item>
      <el-form-item>
        <el-button type="danger" plain :loading="loggingOut" @click="doLogout">注销账号</el-button>
      </el-form-item>
    </el-form>
    <el-alert v-if="logoutResult" type="success" :closable="false" show-icon style="margin-top:6px">
      {{ logoutResult.user_name }}（{{ logoutResult.account_no }}）已注销，历史数据完整保留。
    </el-alert>
  </div>

  <div class="card">
    <el-tabs v-model="active" type="border-card">
      <el-tab-pane label="账号管理" name="d01_account"><CrudTable v-bind="S.d01_account" table="d01_account" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, reactive, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import { can } from '../utils/perm'
import request from '../api/request'

const active = ref('d01_account')
const logoutForm = reactive({ accountNo: '', reason: '' })
const loggingOut = ref(false), logoutResult = ref(null)

async function doLogout() {
  if (!logoutForm.accountNo) { ElMessage.warning('请填写要注销的账号'); return }
  await ElMessageBox.confirm(
    '注销后该账号不能登录，但历史数据会完整保留。确认继续？', '注销账号',
    { type: 'warning', confirmButtonText: '确认注销', cancelButtonText: '取消' }
  )
  loggingOut.value = true
  try {
    logoutResult.value = await request.post('/m01/account/logout', logoutForm)
    ElMessage.success('账号已注销，历史数据保留')
    logoutForm.accountNo = ''; logoutForm.reason = ''
  } finally { loggingOut.value = false }
}

const roles = [
  { code: 'STUDENT', name: '学生球员' },
  { code: 'COACH', name: '教练员' },
  { code: 'REFEREE', name: '裁判员' },
  { code: 'COLLEGE', name: '学院负责人' },
  { code: 'SCHOOL', name: '学校管理员' }
]
const grant = reactive({ accountNo: '', roleCode: 'STUDENT', scopeId: undefined })
const granting = ref(false), lastGrant = ref(null)

const scopeHint = computed(() => {
  if (grant.roleCode === 'COLLEGE') return '请填写所属学院编号'
  if (grant.roleCode === 'COACH') return '请填写所带队伍编号'
  return '无需填写'
})

function scopeText(g) {
  const t = { 1: '全校', 2: '学院', 3: '队伍', 4: '个人' }[g.scope_type] || g.scope_type
  return t + (g.scope_id ? ' #' + g.scope_id : '')
}

async function doGrant() {
  if (!grant.accountNo) { ElMessage.warning('请填写账号'); return }
  granting.value = true
  try {
    const data = await request.post('/m01/account/grant-role', {
      accountNo: grant.accountNo,
      roleCode: grant.roleCode,
      scopeId: grant.scopeId || null
    })
    lastGrant.value = data
    ElMessage.success('角色已开通：' + data.role_name)
  } finally { granting.value = false }
}
</script>

<style scoped>
.page{padding:0}
.card{background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:18px 22px;margin-bottom:16px}
.card h3{font-size:15px;margin:0 0 6px;color:#1f2937}
.desc{font-size:12px;color:#64748b;margin:0 0 12px;line-height:1.8}
</style>

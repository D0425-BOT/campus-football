<template>
<div class="page">
  <div class="card">
    <h3>账号与权限管理</h3>
    <PageTip text="五端账号统一在这里管理。自助注册只授予学生球员角色，教练、裁判和学院管理员需要在这里开通。" />
  </div>

  <div class="card">
    <h3>开通 / 变更角色</h3>
    <p class="desc">
      填账号后选择角色即可开通。学院负责人需选择所属学院，教练员需选择所带队伍，裁判与学生无需填写。
    </p>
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

  <div class="card">
    <el-tabs v-model="active" type="border-card">
      <el-tab-pane label="账号管理" name="d01_account"><CrudTable v-bind="S.d01_account" table="d01_account" /></el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, reactive, computed } from 'vue'
import { ElMessage } from 'element-plus'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import request from '../api/request'

const active = ref('d01_account')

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

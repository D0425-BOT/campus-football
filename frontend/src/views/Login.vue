<template>
<div class="login-wrap">
  <div class="login-card">
    <div class="logo">⚽</div>
    <h1>东大校园足球俱乐部联赛综合管理系统</h1>
    <p class="sub">一份数据 · 一条链路 · 五端协同</p>
    <el-form :model="form" :rules="rules" ref="formRef" label-position="top" @keyup.enter="doLogin">
      <el-form-item label="账号" prop="accountNo">
        <el-input v-model="form.accountNo" size="large" placeholder="请输入学号 / 工号" :prefix-icon="User" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input v-model="form.password" size="large" type="password" show-password
                  placeholder="请输入密码" :prefix-icon="Lock" />
      </el-form-item>
      <div class="forgot"><el-link type="primary" :underline="false" @click="openReset">忘记密码？</el-link></div>
      <el-button type="primary" size="large" style="width:100%" :loading="loading" @click="doLogin">登 录</el-button>
    </el-form>
    <div class="to-reg">还没有账号？<el-link type="primary" :underline="false" @click="$router.push('/register')">注册账号</el-link></div>
    <el-divider>快速登录（演示账号）</el-divider>
    <div class="quick">
      <el-button v-for="a in accounts" :key="a.no" size="small" plain @click="fill(a)">{{ a.name }}</el-button>
    </div>
    <div class="picker">
      <div class="picker-row">
        <span class="picker-label">学院端</span>
        <el-select v-model="collegeAccount" size="small" clearable placeholder="选择学院管理员"
                   @change="onCollegePick">
          <el-option v-for="opt in adminOptions" :key="opt.no" :label="opt.label" :value="opt.no" />
        </el-select>
      </div>
      <div class="picker-row">
        <span class="picker-label">教练端</span>
        <el-select v-model="coachCollegeId" size="small" clearable placeholder="先选学院"
                   @change="onCoachCollegeChange">
          <el-option v-for="c in colleges" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="coachAccount" size="small" clearable :disabled="!coachCollegeId"
                   placeholder="再选教练" @change="onCoachPick">
          <el-option v-for="coach in coachOptions" :key="coach.no" :label="coach.label" :value="coach.no" />
        </el-select>
      </div>
      <p class="picker-hint">选中后自动带入上方账号与密码，再点「登录」即可。</p>
    </div>
    <p class="tip">所有演示账号密码：<b>Football@2026</b></p>

    <!-- 找回密码：演示环境不接短信网关，改为校验「学号/工号 + 绑定手机号」 -->
    <el-dialog v-model="resetVisible" title="找回密码" width="420px">
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom:14px">
        正式环境走短信验证码；演示环境改为校验注册时绑定的手机号。
      </el-alert>
      <el-form :model="resetForm" label-position="top">
        <el-form-item label="学号 / 工号">
          <el-input v-model="resetForm.accountNo" placeholder="请输入账号" />
        </el-form-item>
        <el-form-item label="绑定手机号">
          <el-input v-model="resetForm.phone" maxlength="11" placeholder="请输入注册时绑定的手机号" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="resetForm.newPassword" type="password" show-password
                    placeholder="8–32 位，须同时含字母与数字" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetLoading" @click="doReset">重置密码</el-button>
      </template>
    </el-dialog>
  </div>
</div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import request from '../api/request'
import { useAuthStore } from '../store/auth'

const router = useRouter(), route = useRoute(), auth = useAuthStore()
const formRef = ref(), loading = ref(false)
// 演示环境预填账号与密码，方便五端快速体验；正式部署时必须清空默认密码
const form = reactive({ accountNo: route.query.account || 'SCH001', password: route.query.account ? '' : 'Football@2026' })
const rules = {
  accountNo: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}
const accounts = [
  { no: 'SCH001', name: '学校端' }, { no: 'COL000', name: '学院端' },
  { no: 'REF001', name: '裁判端' }, { no: 'COA001', name: '教练端' },
  { no: 'STU001', name: '学生端' }
]
// 演示账号矩阵与 db/migrations/V3__accounts_matrix_reset.sql 保持一致：
// 学院管理员 COL000 总管 + 每院一名；教练每院主/副各一名（序号奇数为正教练）。
const colleges = [
  { id: 1, name: '信息学院', admin: 'COL001' },
  { id: 2, name: '经济管理学院', admin: 'COL002' },
  { id: 3, name: '人文与艺术学院', admin: 'COL003' },
  { id: 4, name: '机电工程学院', admin: 'COL004' },
  { id: 5, name: '土木建筑工程学院', admin: 'COL005' },
  { id: 6, name: '外国语学院', admin: 'COL006' },
  { id: 7, name: '理学院', admin: 'COL007' },
  { id: 8, name: '法学院', admin: 'COL008' },
  { id: 9, name: '医学院', admin: 'COL009' },
  { id: 10, name: '工商管理学院', admin: 'COL010' }
]
const adminOptions = [
  { no: 'COL000', label: '总学院管理员（COL000）' },
  ...colleges.map(c => ({ no: c.admin, label: `${c.name}负责人（${c.admin}）` }))
]
const collegeAccount = ref(''), coachCollegeId = ref(null), coachAccount = ref('')
const coachOptions = computed(() => {
  if (!coachCollegeId.value) return []
  const n = coachCollegeId.value
  const base = (n - 1) * 2 + 1 // 学院1 为 COA001/COA002，此后每院递增两名
  return [
    { no: `COA${String(base).padStart(3, '0')}`, label: '主教练' },
    { no: `COA${String(base + 1).padStart(3, '0')}`, label: '副教练' }
  ].map(c => ({ ...c, label: `${colleges[n - 1].name} · ${c.label}（${c.no}）` }))
})
function applyAccount(no) { form.accountNo = no; form.password = 'Football@2026' }
function fill(a) {
  applyAccount(a.no)
  collegeAccount.value = ''; coachCollegeId.value = null; coachAccount.value = ''
}
function onCollegePick(no) { if (no) applyAccount(no) }
function onCoachCollegeChange() { coachAccount.value = '' }
function onCoachPick(no) { if (no) applyAccount(no) }
async function doLogin() {
  await formRef.value.validate(async ok => {
    if (!ok) return
    loading.value = true
    try {
      const data = await request.post('/auth/login', form)
      auth.setLogin(data)
      ElMessage.success('登录成功，欢迎回来')
      router.push('/home')
    } finally { loading.value = false }
  })
}

/* 找回密码 */
const resetVisible = ref(false), resetLoading = ref(false)
const resetForm = reactive({ accountNo: '', phone: '', newPassword: '' })
function openReset() {
  resetForm.accountNo = form.accountNo
  resetForm.phone = ''
  resetForm.newPassword = ''
  resetVisible.value = true
}
async function doReset() {
  if (!resetForm.accountNo || !resetForm.phone || !resetForm.newPassword) {
    ElMessage.warning('请填写完整信息')
    return
  }
  if (!/^1[3-9]\d{9}$/.test(resetForm.phone)) {
    ElMessage.warning('请填写正确的手机号')
    return
  }
  const pwd = resetForm.newPassword
  if (pwd.length < 8 || pwd.length > 32 || !/[A-Za-z]/.test(pwd) || !/\d/.test(pwd)) {
    ElMessage.warning('新密码须为 8-32 位，且同时包含字母和数字')
    return
  }
  resetLoading.value = true
  try {
    await request.post('/auth/reset-password', resetForm)
    ElMessage.success('密码已重置，请用新密码登录')
    form.accountNo = resetForm.accountNo
    form.password = resetForm.newPassword
    resetVisible.value = false
  } finally { resetLoading.value = false }
}
</script>

<style scoped>
.login-wrap{min-height:100vh;display:flex;align-items:center;justify-content:center;
  background:linear-gradient(135deg,#1e3a8a 0%,#2563eb 55%,#38bdf8 100%)}
.login-card{width:420px;background:#fff;border-radius:14px;padding:32px 34px;box-shadow:0 18px 50px rgba(0,0,0,.22)}
.logo{text-align:center;font-size:44px;line-height:1}
h1{font-size:17px;text-align:center;margin:12px 0 4px;color:#1f2937}
.sub{text-align:center;font-size:12px;color:#9ca3af;margin:0 0 22px}
.forgot{text-align:right;margin:-10px 0 12px;font-size:12px}
.to-reg{text-align:center;font-size:12px;color:#6b7280;margin-top:14px}
.quick{display:flex;gap:6px;flex-wrap:wrap;justify-content:center}
.picker{margin-top:12px;padding:10px 12px 8px;border:1px dashed #dbeafe;border-radius:8px;background:#f8fbff}
.picker-row{display:flex;align-items:center;gap:8px;margin-bottom:8px}
.picker-row:last-of-type{margin-bottom:0}
.picker-label{width:36px;flex:none;font-size:12px;color:#6b7280}
.picker-row .el-select{flex:1;min-width:0}
.picker-hint{text-align:center;font-size:11px;color:#94a3b8;margin:6px 0 0}
.tip{text-align:center;font-size:12px;color:#6b7280;margin:14px 0 0}
</style>

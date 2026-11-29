<template>
<div class="reg-wrap">
  <div class="reg-card">
    <div class="logo">⚽</div>
    <h1>注册账号</h1>
    <p class="sub">以学号 / 工号注册 · 绑定手机号 · 设置密码</p>

    <el-alert type="info" :closable="false" show-icon class="role-tip">
      注册仅授予「学生球员」角色；教练、裁判、学院管理员角色需由学校端开通。
    </el-alert>

    <el-form :model="form" :rules="rules" ref="formRef" label-position="top" @keyup.enter="doRegister">
      <el-form-item label="学号 / 工号" prop="accountNo">
        <el-input v-model="form.accountNo" size="large" placeholder="6–20 位字母或数字，如 20260099" :prefix-icon="User" />
      </el-form-item>
      <el-form-item label="姓名" prop="userName">
        <el-input v-model="form.userName" size="large" placeholder="请输入真实姓名" :prefix-icon="Avatar" />
      </el-form-item>
      <el-form-item label="手机号" prop="phone">
        <el-input v-model="form.phone" size="large" maxlength="11" placeholder="11 位手机号，用于找回密码" :prefix-icon="Iphone" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input v-model="form.password" size="large" type="password" show-password
                  placeholder="8–32 位，须同时含字母与数字" :prefix-icon="Lock" />
      </el-form-item>
      <el-form-item label="确认密码" prop="password2">
        <el-input v-model="form.password2" size="large" type="password" show-password
                  placeholder="请再次输入密码" :prefix-icon="Lock" />
      </el-form-item>
      <el-button type="primary" size="large" style="width:100%" :loading="loading" @click="doRegister">注 册</el-button>
    </el-form>

    <div class="foot">
      已有账号？<el-link type="primary" :underline="false" @click="$router.push('/login')">返回登录</el-link>
    </div>
  </div>
</div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Iphone, Avatar } from '@element-plus/icons-vue'
import request from '../api/request'

const router = useRouter(), route = useRoute()
const formRef = ref(), loading = ref(false)
const form = reactive({ accountNo: '', userName: '', phone: '', password: '', password2: '' })

const rules = {
  accountNo: [
    { required: true, message: '请输入学号 / 工号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9]{6,20}$/, message: '须为 6–20 位字母或数字', trigger: 'blur' }
  ],
  userName: [
    { required: true, message: '请输入姓名', trigger: 'blur' },
    { min: 2, max: 20, message: '姓名须为 2–20 个字符', trigger: 'blur' }
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 32, message: '密码须为 8–32 位', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).+$/, message: '密码须同时包含字母与数字', trigger: 'blur' }
  ],
  password2: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (r, v, cb) => v === form.password ? cb() : cb(new Error('两次输入的密码不一致')),
      trigger: 'blur'
    }
  ]
}

async function doRegister() {
  await formRef.value.validate(async ok => {
    if (!ok) return
    loading.value = true
    try {
      const data = await request.post('/auth/register', {
        accountNo: form.accountNo, userName: form.userName,
        phone: form.phone, password: form.password
      })
      ElMessage.success(data?.tip || '注册成功，请登录')
      router.push({ path: '/login', query: { account: form.accountNo } })
    } finally { loading.value = false }
  })
}
</script>

<style scoped>
.reg-wrap{min-height:100vh;display:flex;align-items:center;justify-content:center;padding:28px 16px;
  background:linear-gradient(135deg,#1e3a8a 0%,#2563eb 55%,#38bdf8 100%)}
.reg-card{width:460px;background:#fff;border-radius:14px;padding:28px 34px 24px;box-shadow:0 18px 50px rgba(0,0,0,.22)}
.logo{text-align:center;font-size:40px;line-height:1}
h1{font-size:18px;text-align:center;margin:10px 0 4px;color:#1f2937}
.sub{text-align:center;font-size:12px;color:#9ca3af;margin:0 0 16px}
.role-tip{margin-bottom:14px}
.foot{text-align:center;font-size:12px;color:#6b7280;margin-top:14px}
</style>

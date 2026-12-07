<template>
<el-container style="height:100vh">
  <el-aside width="230px" class="aside">
    <div class="brand"><span>⚽</span><b>东大足球联赛</b></div>
    <el-menu :default-active="route.path" router background-color="#1e293b"
             text-color="#cbd5e1" active-text-color="#60a5fa" unique-opened>
      <el-menu-item v-for="m in auth.menus" :key="m.menu_code" :index="m.path">
        <el-icon><component :is="m.icon" /></el-icon>
        <span>{{ m.menu_name }}</span>
      </el-menu-item>
    </el-menu>
  </el-aside>
  <el-container>
    <el-header class="header">
      <div class="crumb">{{ currentTitle }}</div>
      <div class="right">
        <el-tag size="small" type="primary" effect="plain">{{ auth.roleName }}</el-tag>
        <span class="uname">{{ auth.user?.user_name }}</span>
        <el-button size="small" text @click="logout">退出登录</el-button>
      </div>
    </el-header>
    <el-main class="main">
      <div class="guide-slot"><ErrorGuide /></div>
      <router-view />
    </el-main>
  </el-container>
</el-container>
</template>

<script setup>
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../store/auth'
import request from '../api/request'
import ErrorGuide from '../components/ErrorGuide.vue'
import { clearGuide } from '../utils/errorCopy'

const route = useRoute(), router = useRouter(), auth = useAuthStore()
const currentTitle = computed(() => auth.menus.find(m => m.path === route.path)?.menu_name || '系统主页')
watch(() => route.path, () => clearGuide())
async function logout() {
  try { await request.post('/auth/logout') } catch (e) {}
  auth.logout(); router.push('/login')
}
</script>

<style scoped>
.aside{background:#1e293b;display:flex;flex-direction:column;overflow-y:auto}
.brand{height:60px;display:flex;align-items:center;gap:9px;padding:0 20px;color:#fff;font-size:15px;border-bottom:1px solid #334155}
.brand span{font-size:22px}
.el-menu{border-right:none;flex:1}
.aside-foot{padding:14px;color:#64748b;font-size:11px;border-top:1px solid #334155}
.header{background:#fff;border-bottom:1px solid #e5e9f0;display:flex;align-items:center;justify-content:space-between}
.crumb{font-size:15px;font-weight:700}
.right{display:flex;align-items:center;gap:10px}
.uname{font-size:13px;color:#475569}
.main{background:#f4f6fa;padding:0;overflow-y:auto}
</style>

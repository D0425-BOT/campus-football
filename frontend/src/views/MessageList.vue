<template>
<div class="page">
  <div class="card head">
    <div>
      <h3>消息中心</h3>
      <p class="desc">这里只显示发送给你的消息和全员广播；点击消息可标记已读。</p>
    </div>
    <div class="ops">
      <el-tag v-if="unread > 0" type="danger" effect="dark" round>未读 {{ unread }}</el-tag>
      <el-button size="small" @click="load">刷新</el-button>
      <el-button size="small" type="primary" plain :disabled="unread === 0" @click="readAll">全部已读</el-button>
    </div>
  </div>

  <div class="card">
    <el-empty v-if="!loading && list.length === 0" description="暂无消息" />
    <div v-for="m in list" :key="m.id" class="msg" :class="{ unread: m.read_status === 0 }" @click="read(m)">
      <div class="mh">
        <span class="dot" v-if="m.read_status === 0"></span>
        <el-tag size="small" :type="typeColor(m.msg_type)" effect="light">{{ typeName(m.msg_type) }}</el-tag>
        <b>{{ m.title }}</b>
        <span class="time">{{ m.send_time || m.create_time }}</span>
      </div>
      <div class="content">{{ m.content }}</div>
      <div class="from" v-if="m.sender_name">来自：{{ m.sender_name }}</div>
    </div>
  </div>
</div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { CODE } from '../utils/dict'

const list = ref([]), unread = ref(0), loading = ref(false)

// 与 dict.js 统一口径，避免多处硬编码打架
const MSG_TYPES = CODE['d37_message.msg_type']
function typeName(t) { return MSG_TYPES[t] || (typeof t === 'string' ? t : '通知') }

function typeColor(t) {
  const name = typeName(t)
  if (name.includes('停赛') || name.includes('违纪') || name.includes('异常')) return 'danger'
  if (name.includes('成绩') || name.includes('回退')) return 'warning'
  if (name.includes('审核') || name.includes('审批')) return 'success'
  return 'info'
}

async function load() {
  loading.value = true
  try {
    const [msgs, cnt] = await Promise.all([
      request.get('/messages'),
      request.get('/messages/unread')
    ])
    list.value = msgs || []
    unread.value = cnt?.count || 0
  } finally { loading.value = false }
}

async function read(m) {
  if (m.read_status === 0) {
    await request.post('/messages/read', { id: m.id })
    m.read_status = 1
    unread.value = Math.max(0, unread.value - 1)
  }
}

async function readAll() {
  const r = await request.post('/messages/read-all', {})
  list.value.forEach(m => { m.read_status = 1 })
  unread.value = 0
  ElMessage.success('已将 ' + (r?.updated ?? 0) + ' 条消息标记为已读')
}

onMounted(load)
</script>

<style scoped>
.page{padding:0}
.card{background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:18px 22px;margin-bottom:16px}
.head{display:flex;justify-content:space-between;align-items:flex-start;gap:16px;flex-wrap:wrap}
.card h3{font-size:15px;margin:0 0 6px;color:#1f2937}
.desc{font-size:12px;color:#64748b;margin:0;line-height:1.8}
.ops{display:flex;gap:8px;align-items:center;flex-wrap:wrap}
.msg{border:1px solid #eef2f7;border-radius:8px;padding:12px 14px;margin-bottom:10px;cursor:pointer;background:#fcfdff;transition:.15s}
.msg:hover{border-color:#c7d2fe;background:#f8faff}
.msg.unread{background:#eff6ff;border-left:3px solid #2563eb}
.mh{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.mh b{font-size:13.5px;color:#1f2937}
.time{margin-left:auto;font-size:11px;color:#94a3b8}
.dot{width:7px;height:7px;border-radius:50%;background:#2563eb;display:inline-block}
.content{font-size:12.5px;color:#475569;margin-top:6px;line-height:1.75}
.from{font-size:11px;color:#94a3b8;margin-top:4px}
</style>

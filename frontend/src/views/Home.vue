<template>
<div class="page">
  <div class="card">
    <h3>待办驱动首页</h3>
    <div class="grid" style="margin-bottom:16px">
      <div class="stat"><div class="label">待办事项</div><div class="value">{{ todos.length }}</div><div class="sub">未办结</div></div>
      <div class="stat"><div class="label">进行中赛事</div><div class="value">{{ matches.length }}</div><div class="sub">{{ seasonName }}</div></div>
      <div class="stat"><div class="label">参赛队伍</div><div class="value">{{ teamCount }}</div><div class="sub">参赛学院</div></div>
      <div class="stat"><div class="label">成绩公示</div><div class="value">{{ published }}</div><div class="sub">已公示 / 已归档</div></div>
    </div>
  </div>

  <div class="card">
    <h3>我的待办</h3>
    <el-table :data="todos" border stripe size="small" empty-text="暂无待办">
      <el-table-column prop="todo_no" label="待办编号" width="160" />
      <el-table-column prop="biz_type" label="事项类型" width="130">
        <template #default="{row}">{{ bizName(row.biz_type) }}</template>
      </el-table-column>
      <el-table-column prop="due_time" label="截止时间" width="190">
        <template #default="{row}"><span :class="{overdue: isOverdue(row.due_time)}">{{ fmt(row.due_time) }}</span></template>
      </el-table-column>
      <el-table-column label="状态"><template #default><el-tag size="small" type="warning">待办</el-tag></template></el-table-column>
      <el-table-column label="操作" width="170" v-if="can('event.forward')">
        <template #default="{row}">
          <el-button v-if="Number(row.biz_type) === 7 && Number(row.todo_status) === 0"
                     size="small" type="primary" @click="forwardEvent(row)">转发给本院主教练</el-button>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <div class="card">
    <h3>通知公告</h3>
    <el-timeline>
      <el-timeline-item v-for="n in notices" :key="n.id" :timestamp="fmt(n.publish_time)" placement="top">
        <b>{{ n.title }}</b><div class="muted">{{ n.content }}</div>
      </el-timeline-item>
    </el-timeline>
  </div>
</div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'
import { can } from '../utils/perm'
const todos = ref([]), notices = ref([]), matches = ref([]), published = ref(0)
const seasonName = ref('全部赛季'), teamCount = ref(0)
const bizName = t => ({1:'资格初审',2:'学校复核',3:'名单审批',4:'申诉裁定',5:'执裁任务',6:'训练打卡',7:'赛事待转发',8:'赛事报名'})[t] || '业务办理'
const fmt = v => v ? String(v).replace('T',' ').slice(0,19) : '—'
const isOverdue = v => v && new Date(String(v).replace(' ','T')) < new Date()
async function forwardEvent(row) {
  try {
    await ElMessageBox.confirm(`确认将赛事 #${row.biz_id} 转发给本院主教练？转发后主教练即可开始报名。`,
                               '转发赛事报名', { type: 'warning' })
  } catch { return }
  const r = await request.post('/m03/event/forward', { event_id: row.biz_id })
  ElMessage.success(r?.tip || '已转发给本院主教练')
  todos.value = await request.get('/query/todos', { params: { all: 1 } }) || []
}
onMounted(async () => {
  const [t, n, d] = await Promise.all([
    request.get('/query/todos', { params: { all: 1 } }), // 学校端看全局待办，其它端自动忽略
    request.get('/query/notices'), request.get('/query/dashboard')
  ])
  todos.value = t || []; notices.value = n || []; matches.value = d?.standings || []
  seasonName.value = d?.season?.season_name || '全部赛季'
  teamCount.value = Number(d?.team_count || 0)
  published.value = (d?.score_status || []).filter(s => ['已公示','已归档'].includes(s.score_status))
                     .reduce((a,b) => a + Number(b.cnt), 0)
})
</script>
<style scoped>.overdue{color:#dc2626;font-weight:700}</style>

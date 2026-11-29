<template>
<div class="page">
  <div class="card">
    <h3>我的信息</h3>
    <p class="desc">个人信息由学校端维护；学生端可完善本人档案，查看数据画像与记录。</p>
    <el-descriptions :column="2" border v-if="profile">
      <el-descriptions-item label="账号">{{ profile.account_no }}</el-descriptions-item>
      <el-descriptions-item label="姓名">{{ profile.user_name }}</el-descriptions-item>
      <el-descriptions-item label="手机号">{{ profile.phone }}</el-descriptions-item>
      <el-descriptions-item label="角色">{{ auth.roleName }}</el-descriptions-item>
      <el-descriptions-item label="状态"><el-tag size="small" type="success">正常</el-tag></el-descriptions-item>
      <el-descriptions-item label="最后登录">{{ profile.last_login_time || '—' }}</el-descriptions-item>
    </el-descriptions>
  </div>

  <!-- 学生端：个人档案 -->
  <div class="card" v-if="is('STUDENT')">
    <h3>我的档案</h3>
    <p class="desc">
      身高体重、场上位置、运动经历与紧急联系人由本人维护；学号与学院在资格审核通过后不可自行修改，需学院端提交变更申请。
    </p>
    <el-form :model="card" label-width="96px" style="max-width:720px">
      <el-row :gutter="12">
        <el-col :span="12"><el-form-item label="身高(cm)">
          <el-input-number v-model="card.height_cm" :min="100" :max="250" :precision="1" style="width:100%" />
        </el-form-item></el-col>
        <el-col :span="12"><el-form-item label="体重(kg)">
          <el-input-number v-model="card.weight_kg" :min="30" :max="150" :precision="1" style="width:100%" />
        </el-form-item></el-col>
        <el-col :span="12"><el-form-item label="场上位置">
          <el-select v-model="card.play_position" style="width:100%" clearable placeholder="请选择">
            <el-option v-for="p in positions" :key="p" :label="p" :value="p" />
          </el-select>
        </el-form-item></el-col>
        <el-col :span="12"><el-form-item label="紧急联系人">
          <el-input v-model="card.emergency_contact" placeholder="姓名 + 电话，如：父亲 138****" />
        </el-form-item></el-col>
      </el-row>
      <el-form-item label="运动经历">
        <el-input v-model="card.sport_exp" type="textarea" :rows="2" maxlength="255" show-word-limit
                  placeholder="如：2023 年校队边前卫，参加过市高校联赛" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="saving" @click="saveCard">保存档案</el-button>
        <span class="muted" style="margin-left:10px">队伍与球衣号：{{ roster ? roster.team_name + ' · ' + roster.jersey_no + ' 号' : '尚未进入参赛名单' }}</span>
      </el-form-item>
    </el-form>
  </div>

  <!-- 学生端：数据画像 -->
  <div class="card" v-if="is('STUDENT')">
    <h3>我的数据画像</h3>
    <p class="desc">数据来源：比赛事件、判罚记录与训练打卡；仅统计已确认 / 已公示的比赛，未公示数据不计入。</p>
    <el-row :gutter="12">
      <el-col :span="4" v-for="c in statCards" :key="c.label">
        <div class="stat"><div class="sv">{{ c.value }}</div><div class="sl">{{ c.label }}</div></div>
      </el-col>
    </el-row>
    <h4 style="margin:16px 0 8px">最近已公示比赛</h4>
    <el-table :data="stats?.recent || []" border stripe size="small" max-height="240">
      <el-table-column prop="match_no" label="场次" width="130" />
      <el-table-column prop="match_time" label="开赛时间" width="175" />
      <el-table-column prop="home_name" label="主队" />
      <el-table-column prop="away_name" label="客队" />
      <el-table-column label="比分" width="100">
        <template #default="{row}">{{ row.home_score }} : {{ row.away_score }}</template>
      </el-table-column>
      <el-table-column prop="score_status" label="状态" width="100" />
    </el-table>
  </div>

  <div class="card">
    <h3>我的判罚与停赛</h3>
    <el-table :data="suspensions" border stripe size="small" max-height="300">
      <el-table-column prop="player_name" label="球员" width="140" />
      <el-table-column prop="event_name" label="赛事" width="200" />
      <el-table-column prop="source_card" label="依据" width="150" />
      <el-table-column prop="suspend_rounds" label="停赛场次" width="110" />
      <el-table-column prop="exec_status" label="执行状态">
        <template #default="{row}">{{ execText(row.exec_status) }}</template>
      </el-table-column>
    </el-table>
  </div>
</div>
</template>
<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { useAuthStore } from '../store/auth'
import { is } from '../utils/perm'

const execText = v => ({ 0: '未执行', 1: '已执行', 2: '执行中', 3: '已豁免' })[v] ?? v
const auth = useAuthStore()
const profile = ref(null), suspensions = ref([])

/* 档案 */
const positions = ['守门员', '后卫', '中场', '前锋']
const card = reactive({ height_cm: null, weight_kg: null, play_position: '', sport_exp: '', emergency_contact: '' })
const roster = ref(null), saving = ref(false)

/* 画像 */
const stats = ref(null)
const statCards = computed(() => {
  const s = stats.value
  if (!s) return []
  return [
    { label: '进球', value: s.goals ?? 0 },
    { label: '助攻', value: s.assists ?? 0 },
    { label: '黄牌', value: s.yellow ?? 0 },
    { label: '红牌', value: s.red ?? 0 },
    { label: '停赛场次', value: s.suspend_rounds ?? 0 },
    { label: '出勤率', value: (s.attendance_rate ?? 0) + '%' }
  ]
})

async function loadCard() {
  const d = await request.get('/m09/my-card')
  roster.value = d?.roster || null
  const a = d?.account || {}
  card.height_cm = a.height_cm != null ? Number(a.height_cm) : null
  card.weight_kg = a.weight_kg != null ? Number(a.weight_kg) : null
  card.play_position = a.play_position || ''
  card.sport_exp = a.sport_exp || ''
  card.emergency_contact = a.emergency_contact || ''
}
async function saveCard() {
  saving.value = true
  try {
    await request.post('/m09/my-card', { ...card })
    ElMessage.success('档案已保存')
    loadCard()
  } finally { saving.value = false }
}

onMounted(async () => {
  const [p, s] = await Promise.all([
    request.get('/auth/profile'), request.get('/query/suspensions')
  ])
  profile.value = p; suspensions.value = s || []
  if (is('STUDENT')) {
    await loadCard()
    stats.value = await request.get('/m09/my-stats')
  }
})
</script>

<style scoped>
.stat{background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:14px;text-align:center;margin-bottom:8px}
.sv{font-size:22px;font-weight:700;color:#1d4ed8}
.sl{font-size:12px;color:#64748b;margin-top:4px}
h4{font-size:13px;color:#334155;margin:0 0 8px}
.muted{color:#94a3b8;font-size:12px}
</style>

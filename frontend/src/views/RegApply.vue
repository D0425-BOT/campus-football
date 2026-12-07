<template>
<div class="page">
  <div class="card">
    <h3>报名 → 资格审核 → 名单报送审批</h3>
    <PageTip text="名单须 11–20 人，经学院初审、学校复核后锁定。" />
    <div class="toolbar">
      <el-button v-if="can('qual.apply')" type="primary" @click="applyDlg = true">{{ canResubmit ? '重新提交参赛资格申请' : '提交参赛资格申请' }}</el-button>
      <el-button @click="loadAll">刷新</el-button>
    </div>
  </div>

  <div class="card">
    <h3>资格审核（两级）</h3>
    <el-table :data="quals" border stripe size="small" max-height="330">
      <el-table-column prop="apply_no" label="申请编号" width="150" />
      <el-table-column prop="student_name" label="学生" width="140" />
      <el-table-column prop="college_name" label="学院" width="160" />
      <el-table-column prop="review_status" label="学院初审" width="120">
        <template #default="{row}"><el-tag size="small" :type="stTag(row.review_status)">{{ stTxt(row.review_status) }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="school_review_status" label="学校复核" width="120">
        <template #default="{row}"><el-tag size="small" :type="stTag(row.school_review_status)">{{ stTxt(row.school_review_status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="250" v-if="can('qual.collegeReview') || can('qual.schoolReview')">
        <template #default="{row}">
          <template v-if="can('qual.collegeReview')">
            <template v-if="row.review_status === 0">
              <el-button size="small" text type="primary" @click="review(row, 'college', 1)">初审通过</el-button>
              <el-button size="small" text type="warning" @click="review(row, 'college', 2)">初审退回</el-button>
            </template>
            <span v-else class="muted">已初审</span>
          </template>
          <template v-if="can('qual.schoolReview')">
            <el-button v-if="row.review_status === 1 && row.school_review_status === 0"
                       size="small" text type="success" @click="review(row, 'school', 1)">学校复核</el-button>
            <span v-else class="muted">{{ row.review_status === 0 ? '待初审' : (row.review_status === 2 ? '初审退回' : '已复核') }}</span>
          </template>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <div class="card">
    <h3>名单报送与审批</h3>
    <div class="toolbar">
      <el-select v-model="teamId" style="width:220px" placeholder="选择队伍">
        <el-option v-for="t in teams" :key="t.id" :label="t.team_name" :value="t.id" />
      </el-select>
      <el-select v-model="eventId" style="width:200px" placeholder="选择赛事" @change="onEventChange">
        <el-option v-for="e in events" :key="e.id" :label="e.event_name" :value="e.id" />
      </el-select>
      <el-button @click="loadRoster">查看名单</el-button>
      <el-button v-if="can('reg.submit')" type="primary" @click="submitReg">报送名单</el-button>
      <span class="muted">当前名单 {{ roster.length }} 人</span>
    </div>
    <el-table :data="roster" border stripe size="small" max-height="280">
      <el-table-column prop="jersey_no" label="球衣号" width="90" />
      <el-table-column prop="player_name" label="球员" width="160" />
      <el-table-column prop="account_no" label="学号" width="140" />
      <el-table-column prop="position" label="位置" width="110" />
      <el-table-column prop="locked" label="锁定" width="90">
        <template #default="{row}"><el-tag size="small" :type="row.locked ? 'info' : 'success'">{{ row.locked ? '已锁定' : '可编辑' }}</el-tag></template>
      </el-table-column>
    </el-table>
    <el-button v-if="can('roster.add')" style="margin-top:10px" size="small" @click="addDlg = true" :disabled="!teamId">添加球员</el-button>
  </div>

  <div class="card">
    <h3>报送记录</h3>
    <el-table :data="regs" border stripe size="small">
      <el-table-column prop="reg_no" label="报送编号" width="160" />
      <el-table-column prop="team_name" label="队伍" />
      <el-table-column prop="event_name" label="赛事" width="230" />
      <el-table-column prop="roster_count" label="人数" width="90" />
      <el-table-column prop="school_review_status" label="学校审批" width="110">
        <template #default="{row}"><el-tag size="small" :type="stTag(row.school_review_status)">{{ stTxt(row.school_review_status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="180" v-if="can('reg.approve')">
        <template #default="{row}">
          <template v-if="row.school_review_status === 0">
            <el-button size="small" text type="success" @click="approve(row, 1)">通过</el-button>
            <el-button size="small" text type="danger" @click="approve(row, 2)">退回</el-button>
          </template>
          <span v-else class="muted">已审批</span>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <el-dialog v-if="can('qual.apply')" v-model="applyDlg" title="提交参赛资格申请" width="480px">
    <el-form :model="applyForm" ref="applyRef" label-width="110px" :rules="applyRules">
      <el-form-item label="赛季" prop="season_id">
        <el-select v-model="applyForm.season_id" style="width:100%" placeholder="选择赛季">
          <el-option v-for="s in seasons" :key="s.id" :label="s.season_name" :value="s.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="体检合格" prop="physical_ok">
        <el-select v-model="applyForm.physical_ok"><el-option label="合格" :value="1"/><el-option label="不合格" :value="0"/></el-select>
      </el-form-item>
      <el-form-item label="保险有效" prop="insurance_ok">
        <el-select v-model="applyForm.insurance_ok"><el-option label="有效" :value="1"/><el-option label="过期" :value="0"/></el-select>
      </el-form-item>
    </el-form>
    <template #footer><el-button @click="applyDlg=false">取消</el-button><el-button type="primary" @click="doApply">提交</el-button></template>
  </el-dialog>

  <el-dialog v-if="can('roster.add')" v-model="addDlg" title="添加球员到名单" width="460px">
    <el-form :model="addForm" label-width="110px">
      <el-form-item label="选择球员"><el-input-number v-model="addForm.user_id" :min="1" style="width:100%" placeholder="填写球员账号"/></el-form-item>
      <el-form-item label="球衣号"><el-input v-model="addForm.jersey_no" /></el-form-item>
      <el-form-item label="位置"><el-input v-model="addForm.position" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="addDlg=false">取消</el-button><el-button type="primary" @click="doAdd">添加</el-button></template>
  </el-dialog>
</div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { can, is, roleName } from '../utils/perm'

const quals = ref([]), regs = ref([]), roster = ref([]), teams = ref([])
const seasons = ref([]), events = ref([])
const teamId = ref(1), eventId = ref(null), seasonId = ref(null)
const applyDlg = ref(false), addDlg = ref(false), applyRef = ref()
const applyForm = reactive({ season_id: null, physical_ok: 1, insurance_ok: 1 })
const applyRules = {
  season_id:[{required:true,message:'请选择赛季',trigger:'change'}],
  physical_ok:[{required:true,message:'请选择',trigger:'change'}],
  insurance_ok:[{required:true,message:'请选择',trigger:'change'}]
}
const addForm = reactive({ user_id: 1001, jersey_no: '99', position: '中场' })
// 初审或复核退回后，允许复用原申请重新提交（后端有则更新、无则新增）
const canResubmit = computed(() => quals.value.some(q =>
  Number(q.review_status) === 2 || Number(q.school_review_status) === 2))
const stTxt = v => ({0:'待审',1:'通过',2:'退回'})[v] || '待审'
const stTag = v => ({0:'warning',1:'success',2:'danger'})[v] || 'warning'

async function loadMeta() {
  // 赛季与赛事动态加载：只显示进行中赛季、正常状态赛事
  const [sd, ed] = await Promise.all([
    request.get('/data/d08_season', { params: { size: 200 } }),
    request.get('/data/d10_event', { params: { size: 200 } })
  ])
  seasons.value = (sd?.rows || []).filter(s => Number(s.status) === 1)
  if (!seasons.value.length) seasons.value = sd?.rows || []
  events.value = (ed?.rows || []).filter(e => Number(e.status) === 1)
  if (!events.value.length) events.value = ed?.rows || []
  if (!applyForm.season_id && seasons.value.length) applyForm.season_id = seasons.value[0].id
  if (!eventId.value && events.value.length) {
    eventId.value = events.value[0].id
    seasonId.value = events.value[0].season_id
  } else if (eventId.value) {
    const cur = events.value.find(e => e.id === eventId.value)
    seasonId.value = cur?.season_id ?? seasonId.value
  }
}
function onEventChange() {
  const cur = events.value.find(e => e.id === eventId.value)
  seasonId.value = cur?.season_id ?? null
  loadRoster()
}
async function loadAll() {
  await loadMeta()
  const [q, r, t] = await Promise.all([
    request.get('/m03/qualifications'), request.get('/m03/registrations'),
    request.get('/data/d05_team', { params: { size: 100 } })
  ])
  quals.value = q || []; regs.value = r || []; teams.value = t?.rows || []
  await loadRoster()
}
async function loadRoster() {
  roster.value = await request.get('/m03/roster', { params: { teamId: teamId.value, eventId: eventId.value } }) || []
}
async function review(row, stage, status) {
  await request.post('/m03/qualification/' + (stage === 'college' ? 'college-review' : 'school-review'),
                     { id: row.id, status })
  ElMessage.success('审核完成'); loadAll()
}
async function submitReg() {
  if (roster.value.length < 11 || roster.value.length > 20) {
    ElMessage.warning(`名单须 11–20 人才能报送，当前 ${roster.value.length} 人`)
    return
  }
  await request.post('/m03/registration/submit', { team_id: teamId.value, event_id: eventId.value, season_id: seasonId.value })
  ElMessage.success('名单报送成功'); loadAll()
}
async function approve(row, status) {
  await request.post('/m03/registration/approve', { id: row.id, status })
  ElMessage.success('审批完成'); loadAll()
}
async function doApply() {
  await applyRef.value.validate(async ok => {
    if (!ok) return
    const r = await request.post('/m03/qualification/apply', {
      season_id: applyForm.season_id,
      physical_ok: applyForm.physical_ok,
      insurance_ok: applyForm.insurance_ok
    })
    ElMessage.success(r?.tip || '申请已提交'); applyDlg.value = false; loadAll()
  })
}
async function doAdd() {
  if (!addForm.user_id || addForm.user_id < 1) { ElMessage.warning('请选择有效的球员账号'); return }
  const jersey = Number(addForm.jersey_no)
  if (!Number.isInteger(jersey) || jersey < 1 || jersey > 99) {
    ElMessage.warning('球衣号须为 1–99 的整数')
    return
  }
  if (roster.value.length >= 20) { ElMessage.warning('名单已达 20 人上限'); return }
  await request.post('/m03/roster/add', { ...addForm, jersey_no: jersey, team_id: teamId.value, event_id: eventId.value, season_id: seasonId.value })
  ElMessage.success('添加成功'); addDlg.value = false; loadRoster()
}
onMounted(loadAll)
</script>

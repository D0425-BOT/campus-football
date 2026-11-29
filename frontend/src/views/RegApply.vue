<template>
<div class="page">
  <div class="card">
    <h3>报名 → 资格审核 → 名单报送审批</h3>
    <PageTip :text="is('STUDENT')
      ? '在这里提交参赛资格申请，并查看学院初审和学校复核的进度。'
      : is('COLLEGE')
        ? '在这里初审本院学生的资格申请、报送参赛名单。名单须 11–20 人，学院通过后再由学校复核。'
        : '在这里复核学院报送的名单并审批。名单须 11–20 人，审批通过后名单锁定。'" />
    <div class="toolbar">
      <el-button v-if="can('qual.apply')" type="primary" @click="applyDlg = true">提交参赛资格申请</el-button>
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
      <el-select v-model="eventId" style="width:200px">
        <el-option label="2026 春季十一人制联赛" :value="1" />
        <el-option label="2026 春季五人制杯赛" :value="2" />
      </el-select>
      <el-button @click="loadRoster">查看名单</el-button>
      <el-button v-if="can('reg.submit')" type="primary" @click="submitReg">报送名单（校验 11–20 人）</el-button>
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
    <el-button v-if="can('roster.add')" style="margin-top:10px" size="small" @click="addDlg = true" :disabled="!teamId">添加球员（超 20 会被拦）</el-button>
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
      <el-form-item label="体检合格" prop="physical_ok">
        <el-select v-model="applyForm.physical_ok"><el-option label="合格" :value="1"/><el-option label="不合格" :value="0"/></el-select>
      </el-form-item>
      <el-form-item label="保险有效" prop="insurance_ok">
        <el-select v-model="applyForm.insurance_ok"><el-option label="有效" :value="1"/><el-option label="过期" :value="0"/></el-select>
      </el-form-item>
    </el-form>
    <p class="muted">选「不合格」或「过期」提交，会看到资格申请被拦下。</p>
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
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { can, is, roleName } from '../utils/perm'

const quals = ref([]), regs = ref([]), roster = ref([]), teams = ref([])
const teamId = ref(1), eventId = ref(1), seasonId = ref(1)
const applyDlg = ref(false), addDlg = ref(false), applyRef = ref()
const applyForm = reactive({ physical_ok: 1, insurance_ok: 1 })
const applyRules = { physical_ok:[{required:true,message:'请选择',trigger:'change'}], insurance_ok:[{required:true,message:'请选择',trigger:'change'}] }
const addForm = reactive({ user_id: 1001, jersey_no: '99', position: '中场' })
const stTxt = v => ({0:'待审',1:'通过',2:'退回'})[v] || '待审'
const stTag = v => ({0:'warning',1:'success',2:'danger'})[v] || 'warning'

async function loadAll() {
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
    await request.post('/m03/qualification/apply', { ...applyForm })
    ElMessage.success('申请已提交'); applyDlg.value = false; loadAll()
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

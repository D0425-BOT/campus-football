<template>
<div class="page">
  <div class="card">
    <h3>学院协同办理</h3>
    <PageTip text="在这里维护本院队伍、提交训练场地申请与违纪上报，上传赛况材料并核对确认成绩。资格初审与名单报送请在「报名与资格审核」页办理。" />
  </div>
  <div class="card">
    <el-tabs v-model="tab" type="border-card">
      <el-tab-pane label="本院队伍建档" name="team">
        <CrudTable v-bind="teamSchema" table="d05_team" :filters="teamFilter" />
      </el-tab-pane>
      <el-tab-pane label="训练场地申请" name="venue">
        <CrudTable v-bind="S.d36_venue_apply" table="d36_venue_apply" />
      </el-tab-pane>
      <el-tab-pane label="违纪上报" name="disc">
        <CrudTable v-bind="S.d26_discipline_report" table="d26_discipline_report" />
      </el-tab-pane>

      <!-- 赛况上传与成绩确认 -->
      <el-tab-pane label="赛况与成绩确认" name="score">
        <PageTip text="请核对比分、进球与判罚，确认无误后点「核对确认」；成绩进入「已确认」后由学校发布公示。有异议请填写异议说明。" />
        <el-table :data="scores" border stripe size="small" max-height="300">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="match_no" label="场次" width="130" />
          <el-table-column prop="home_name" label="主队" />
          <el-table-column prop="away_name" label="客队" />
          <el-table-column label="比分" width="90">
            <template #default="{row}">{{ row.home_score }} : {{ row.away_score }}</template>
          </el-table-column>
          <el-table-column prop="score_status" label="状态" width="110">
            <template #default="{row}"><el-tag size="small" :type="tagOf(row.score_status)">{{ row.score_status }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="150">
            <template #default="{row}">
              <el-button size="small" type="success" plain
                         :disabled="row.score_status !== '待确认'" @click="confirmScore(row)">核对确认</el-button>
            </template>
          </el-table-column>
        </el-table>

        <h4 style="margin:16px 0 8px">赛况材料上传（比赛结束后 12 小时内上传图文赛况）</h4>
        <div class="toolbar" style="margin-bottom:8px">
          <el-select v-model="scMatch" placeholder="选择比赛" style="width:340px">
            <el-option v-for="s in scores" :key="s.id"
                       :label="'#' + s.id + ' ' + (s.home_name || '') + ' vs ' + (s.away_name || '')"
                       :value="s.id" />
          </el-select>
        </div>
        <FileUpload bizType="赛况" :bizId="scMatch || 0" title="图文赛况附件" />
      </el-tab-pane>

      <el-tab-pane label="出勤汇总" name="att">
        <CrudTable v-bind="S.d31_attendance" table="d31_attendance" />
      </el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import CrudTable from '../components/CrudTable.vue'
import FileUpload from '../components/FileUpload.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import { useAuthStore } from '../store/auth'
import request from '../api/request'

const auth = useAuthStore()
const tab = ref('team')
const orgId = computed(() => auth.user?.org_id ?? 1)
const teamFilter = computed(() => ({ college_id: orgId.value }))
const teamSchema = computed(() => ({
  ...S.d05_team,
  title: '本院队伍建档与备案',
  desc: '一个学院在同一组别下只允许一支队伍，新建时自动带出本学院。',
  fields: S.d05_team.fields.map(f => f.prop === 'college_id' ? { ...f, default: orgId.value } : f)
}))

const scores = ref([]), scMatch = ref(null)
const tagOf = s => ({'待开赛':'info','进行中':'primary','待确认':'warning','已确认':'warning','已公示':'success','已归档':'success'})[s] || 'info'

async function loadScores() {
  scores.value = await request.get('/query/scores') || []
  if (!scMatch.value && scores.value.length) scMatch.value = scores.value[0].id
}
async function confirmScore(row) {
  await request.post('/m06/transition', { score_id: row.id, next: '已确认' })
  ElMessage.success('已核对确认，成绩进入「已确认」，报送学校端审核')
  loadScores()
}
onMounted(loadScores)
</script>

<style scoped>
h4{font-size:13px;color:#334155;margin:0 0 8px}
</style>

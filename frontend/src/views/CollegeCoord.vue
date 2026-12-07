<template>
<div class="page">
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
        <el-table :data="scores" border stripe size="small" max-height="300">
          <el-table-column type="expand">
            <template #default="{row}">
              <div v-if="!details[row.id]" style="padding:8px">
                <el-button size="small" @click="loadDetail(row)">查看核对依据</el-button>
              </div>
              <div v-else style="padding:8px 16px;max-width:900px">
                <h5>进球 / 事件（{{ details[row.id].events.length }} 条）</h5>
                <p class="muted" v-if="!details[row.id].events.length">本场暂无事件记录</p>
                <p v-for="e in details[row.id].events" :key="e.id" style="margin:2px 0">
                  {{ e.event_minute }}' · {{ e.event_type }} · {{ e.player_name || '-' }} · {{ e.team_name || '-' }}
                </p>
                <h5 style="margin-top:10px">红黄牌（{{ details[row.id].fouls.length }} 条）</h5>
                <p class="muted" v-if="!details[row.id].fouls.length">本场暂无判罚记录</p>
                <p v-for="f in details[row.id].fouls" :key="f.id" style="margin:2px 0">
                  {{ f.foul_minute || 0 }}' · {{ f.card_type === 2 ? '红牌' : '黄牌' }} · {{ f.player_name || '-' }} · {{ f.foul_desc || '' }}
                </p>
                <h5 style="margin-top:10px">记录单三签</h5>
                <p class="muted" v-if="!details[row.id].sheet">尚未生成记录单</p>
                <p v-else>
                  裁判：{{ details[row.id].sheet.referee_sign_time || '未签' }} ｜
                  主队队长：{{ details[row.id].sheet.home_sign_time || '未签' }} ｜
                  客队队长：{{ details[row.id].sheet.away_sign_time || '未签' }} ｜
                  {{ details[row.id].sheet.check_status === 1 ? '已报送' : '待报送' }}
                </p>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="match_no" label="场次" width="130" />
          <el-table-column prop="home_name" label="主队" />
          <el-table-column prop="away_name" label="客队" />
          <el-table-column label="比分" width="90">
            <template #default="{row}">{{ row.home_score }} : {{ row.away_score }}</template>
          </el-table-column>
          <el-table-column prop="score_status" label="状态" width="110">
            <template #default="{row}"><el-tag size="small" :type="tagOf(row.score_status)">{{ row.score_status }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="200">
            <template #default="{row}">
              <el-checkbox v-if="row.score_status === '待确认'" v-model="checked[row.id]" style="margin-right:6px">已核对</el-checkbox>
              <el-button size="small" type="success" plain
                         :disabled="row.score_status !== '待确认' || !checked[row.id]" @click="confirmScore(row)">核对确认</el-button>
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
const checked = ref({}), details = ref({})
const tagOf = s => ({'待开赛':'info','进行中':'primary','待确认':'warning','已确认':'warning','已公示':'success','已归档':'success'})[s] || 'info'

async function loadDetail(row) {
  if (details.value[row.id]) return
  const [events, fouls, sheet] = await Promise.all([
    request.get('/m05/events', { params: { matchId: row.match_id } }).catch(() => []),
    request.get('/m07/fouls').catch(() => []),
    request.get('/m05/recordsheet', { params: { matchId: row.match_id } }).catch(() => null)
  ])
  details.value[row.id] = {
    events: (events || []).filter(e => Number(e.match_id) === Number(row.match_id)),
    fouls: (fouls || []).filter(f => Number(f.match_id) === Number(row.match_id)),
    sheet: sheet?.sheet || null
  }
}
async function loadScores() {
  scores.value = await request.get('/query/scores') || []
  if (!scMatch.value && scores.value.length) scMatch.value = scores.value[0].id
}
async function confirmScore(row) {
  if (!checked.value[row.id]) return ElMessage.warning('请先展开查看并勾选「已核对事件与判罚」')
  await request.post('/m06/transition', { score_id: row.id, next: '已确认' })
  ElMessage.success('已核对确认，成绩进入「已确认」，报送学校端审核')
  loadScores()
}
onMounted(loadScores)
</script>

<style scoped>
h4{font-size:13px;color:#334155;margin:0 0 8px}
</style>

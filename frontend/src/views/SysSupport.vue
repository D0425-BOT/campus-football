<template>
<div class="page">
  <div class="card">
    <h3>申诉受理 → 裁定 → 复核时间线</h3>
    <el-table :data="appeals" border stripe size="small" max-height="320">
      <el-table-column prop="appeal_no" label="申诉编号" width="150" />
      <el-table-column prop="match_id" label="场次" width="80" />
      <el-table-column prop="reason" label="理由" min-width="180" show-overflow-tooltip />
      <el-table-column label="时限起算" width="180">
        <template #default="{row}">{{ row.base_time || '—' }}</template>
      </el-table-column>
      <el-table-column label="截止时间" width="180">
        <template #default="{row}">
          <span :class="row.deadline_time ? '' : 'muted'">{{ row.deadline_time || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="受理时间" width="180">
        <template #default="{row}">{{ row.accept_time || '—' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{row}">
          <el-tag size="small" :type="statusType(row.appeal_status)">{{ statusText(row.appeal_status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="复核/回写" min-width="200">
        <template #default="{row}">
          <span v-if="row.verdict_type">裁定：{{ row.verdict_type }}</span>
          <span v-else class="muted">尚未裁定</span>
          <template v-if="row.score_rollback_flag === 1"> · <el-tag size="small" type="warning">成绩回写</el-tag></template>
          <template v-if="row.suspension_waived_flag === 1"> · <el-tag size="small" type="info">停赛豁免</el-tag></template>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <div class="card">
    <h3>支撑功能（既有表 → 独立交互页）</h3>
    <el-tabs v-model="active" type="border-card">
      <el-tab-pane label="附件与文件管理" name="d27_attachment">
        <CrudTable v-bind="S.d27_attachment" table="d27_attachment" />
      </el-tab-pane>
      <el-tab-pane label="数据画像与统计" name="d40_statistics">
        <CrudTable v-bind="S.d40_statistics" table="d40_statistics" />
      </el-tab-pane>
      <el-tab-pane label="竞赛规则" name="d09_rule">
        <CrudTable v-bind="S.d09_rule" table="d09_rule" />
      </el-tab-pane>
    </el-tabs>
  </div>
</div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS as S } from '../utils/schemas'
import request from '../api/request'

const active = ref('d27_attachment')
const appeals = ref([])
function statusText(v) { return ({ 0: '待受理', 1: '已受理', 2: '已裁定', 3: '已驳回' })[v] || '待受理' }
function statusType(v) { return ({ 0: 'info', 1: 'warning', 2: 'success', 3: 'danger' })[v] || 'info' }
async function loadAppeals() {
  try {
    const list = await request.get('/m07/appeals') || []
    // 把裁定信息并到申诉行，展示完整时间线
    const verdicts = await request.get('/m07/verdicts') || []
    const byAppeal = {}
    verdicts.forEach(v => { byAppeal[v.appeal_id] = v })
    // 只取裁定字段，避免 verdict.id 覆盖 appeal.id
    const VF = ['verdict_type', 'verdict', 'verdict_time', 'changed',
                'score_rollback_flag', 'suspension_waived_flag']
    appeals.value = list.map(a => {
      const v = byAppeal[a.id]
      const extra = {}
      if (v) VF.forEach(k => { extra[k] = v[k] })
      return { ...a, ...extra }
    })
  } catch (e) { appeals.value = [] }
}
onMounted(loadAppeals)
</script>
<style scoped>
code { background:#f1f5f9; padding:1px 5px; border-radius:4px; font-size:12px; color:#2563eb; }
</style>

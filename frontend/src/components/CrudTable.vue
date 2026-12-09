<template>
<div>
  <div class="card" v-if="title || desc">
    <h3 v-if="title">{{ title }}</h3>
    <p class="desc" v-if="desc">{{ desc }}</p>
  </div>
  <div class="ok-tip" v-if="!writable">只读</div>
  <div class="card">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="关键字搜索" clearable style="width:220px" :prefix-icon="Search" @keyup.enter="load(1)" />
      <el-button type="primary" :icon="Refresh" @click="load(1)">查询</el-button>
      <el-button v-if="writable" type="success" :icon="Plus" @click="openCreate">新增</el-button>
      <el-button :icon="Download" @click="exportCsv">导出 CSV</el-button>
      <span class="muted">共 {{ total }} 条</span>
    </div>
    <el-table :data="rows" border stripe size="small" v-loading="loading" empty-text="暂无数据" max-height="520">
      <el-table-column v-for="c in cols" :key="c.prop" :prop="c.prop" :label="c.label" :width="c.width" show-overflow-tooltip>
        <template #default="{row}" v-if="c.map">
          <el-tag v-if="c.tag" size="small" :type="c.tag(row[c.prop])">{{ c.map(row[c.prop]) }}</el-tag>
          <span v-else>{{ c.map(row[c.prop]) }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="writable" label="操作" width="150" fixed="right">
        <template #default="{row}">
          <el-button size="small" text type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button size="small" text type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination style="margin-top:12px" background layout="prev,pager,next,total" :total="total"
                   :page-size="size" :current-page="page" @current-change="load" />
  </div>

  <el-dialog v-if="writable" v-model="dialog" :title="editing ? '编辑记录' : '新增记录'" width="600px">
    <el-form :model="form" :rules="formRules" ref="formRef" label-width="130px">
      <el-form-item v-for="f in formFields" :key="f.prop" :label="f.label" :prop="f.prop">
        <el-select v-if="f.options" v-model="form[f.prop]" style="width:100%" clearable>
          <el-option v-for="o in f.options" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-input-number v-else-if="f.type === 'number'" v-model="form[f.prop]" style="width:100%" :min="0" />
        <div v-else-if="f.type === 'date' || f.type === 'datetime'" style="display:flex;gap:6px;width:100%">
          <el-date-picker v-model="form[f.prop]" :type="f.type === 'date' ? 'date' : 'datetime'"
            :value-format="f.type === 'date' ? 'YYYY-MM-DD' : 'YYYY-MM-DD HH:mm:ss'"
            :editable="true" :clearable="true" style="flex:1" />
          <el-button size="small" @click="form[f.prop] = today(f.type)">今天</el-button>
        </div>
        <el-input v-else-if="f.type === 'password'" v-model="form[f.prop]" type="password" show-password
                  :placeholder="f.placeholder || ''" />
        <el-input v-else v-model="form[f.prop]" :type="f.type === 'textarea' ? 'textarea' : 'text'" :rows="3"
                  :placeholder="f.placeholder || ''" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialog = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>

  <!-- 删除前引用体检：记录被其它数据引用时，列出明细并让用户选择安全删除方式 -->
  <el-dialog v-model="delDialog" title="删除前检查" width="590px">
    <div v-if="delInfo" class="del-check">
      <p class="del-lead">「<b>{{ delInfo.name }}</b>」被以下业务数据引用，共 <b>{{ delInfo.totalRows }}</b> 条：</p>
      <ul class="ref-list">
        <li v-for="r in delInfo.refs" :key="r.table + '.' + r.column">
          <span class="ref-name">{{ r.label }}</span>
          <span class="ref-col">{{ r.table }}.{{ r.column }}</span>
          <span class="ref-num">{{ r.rows }} 条</span>
        </li>
      </ul>
      <el-radio-group v-model="delMode" class="del-modes">
        <el-radio value="unlink" :disabled="!delInfo.canUnlink">
          <b>解除关联后删除（推荐，安全）</b>
          <div class="mode-desc">只清空这些数据的关联字段，业务数据一条都不删；它们会显示为「未指定」，之后可重新挂到别的记录上。</div>
        </el-radio>
        <el-radio value="cascade" :disabled="!delInfo.canCascade">
          <b>连同关联数据一起删除</b>
          <div class="mode-desc">把由本记录衍生的数据一并清理，适合彻底清掉测试数据；不可恢复。</div>
        </el-radio>
      </el-radio-group>
      <p v-if="delMode === 'cascade'" class="del-warn">⚠ 该操作不可撤销，请确认这些数据不再需要。</p>
      <p v-if="delInfo.blocked && delInfo.blocked.length" class="del-note">
        级联删除不可用：引用中包含 {{ delInfo.blocked.join('、') }}（基础档案 / 归档凭证需先单独迁移或删除）。
      </p>
      <p v-if="!delInfo.canUnlink" class="del-note">解除关联不可用：有引用列不允许为空，请改用级联删除。</p>
    </div>
    <template #footer>
      <el-button @click="delDialog = false">取消</el-button>
      <el-button type="danger" :disabled="!delMode" :loading="deleting" @click="confirmDelete">确认删除</el-button>
    </template>
  </el-dialog>
</div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
const emit = defineEmits(['saved'])
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus, Download } from '@element-plus/icons-vue'
import request from '../api/request'
import { canWriteTable, canReadTable } from '../utils/perm'
import { LABEL_COL, dictOf, display, optionsOf, refOf } from '../utils/dict'

const props = defineProps({
  table: { type: String, required: true },
  columns: { type: Array, required: true },
  fields: { type: Array, required: true },
  title: String, desc: String, filters: { type: Object, default: () => ({}) },
  // 业务专用下拉：如教练端阵容的球员只取本队报名名单，优先级高于自动外键下拉
  fieldOptions: { type: Object, default: () => ({}) },
  // 新增表单的字段默认值（如阵容默认填当前比赛 / 本队），只在新增时生效
  formDefaults: { type: Object, default: () => ({}) },
  // 只读模式：即使本端按权限表可写，也隐藏新增 / 编辑 / 删除（如教练端出勤页由系统汇总生成）
  readonly: { type: Boolean, default: false }
})
const rows = ref([]), total = ref(0), page = ref(1), size = 20
const keyword = ref(''), loading = ref(false), dialog = ref(false), editing = ref(false), saving = ref(false)
const formRef = ref(), form = reactive({}), editId = ref(null)
const writable = computed(() => canWriteTable(props.table) && !props.readonly)
// 删除前引用体检：delInfo = { name, totalRows, refs, canUnlink, canCascade, blocked }
const delDialog = ref(false), delInfo = ref(null), delMode = ref(''), deleting = ref(false)

// 关联表名称缓存：{ d08_season: { 1: '2026 春季联赛' } }
const refNames = reactive({})
async function loadRefs() {
  const need = new Map()
  ;[...props.columns, ...props.fields].forEach(x => {
    const r = refOf(props.table, x.prop)
    if (r) need.set(r.table + '|' + (r.role ?? ''), r)
  })
  for (const [key, r] of need) {
    // 新建赛季 / 赛事 / 队伍后，关联下拉必须能拿到最新数据，每次打开表单重新拉取。
    // 敏感表（d02_user_role / d09_rule 等）仅学校端可读，非学校端直接跳过，
    // 避免每打开一个 Tab 就弹一串「越权读取被拦截」告警。
    // d01_account 外键姓名翻译必须走 /ref/accounts 脱敏接口，绝不返回密码哈希、手机号。
    if (r.table !== 'd01_account' && !canReadTable(r.table)) continue
    try {
      let list
      if (r.table === 'd01_account') {
        list = await request.get('/ref/accounts', { silent: true })
      } else {
        const d = await request.get('/data/' + r.table, { params: { page: 1, size: 500 }, silent: true })
        list = d.rows || []
      }
      const map = {}
      const col = LABEL_COL[r.table] || 'id'
      ;(list || []).forEach(row => {
        // 账号表按角色过滤：教练只列教练，球员只列学生
        if (r.role && Number(row.default_role) !== r.role) return
        map[row.id] = row[col] ?? ('#' + row.id)
      })
      refNames[key] = map
    } catch (e) {
      // 预加载属于后台辅助请求：失败时静默并保留上一次缓存，不弹全局告警
      if (!refNames[key]) refNames[key] = {}
    }
  }
}

/** 表格列：码值 / 外键 / 标志位自动翻译成中文，页面无需逐个配置 */
const cols = computed(() => props.columns.filter(c => c.prop !== 'id').map(c => {
  if (!dictOf(props.table, c.prop) && c.map) return c
  return {
    ...c,
    map: v => display(props.table, c.prop, v, refNames),
    tag: c.tag || (v => (v === 0 || v === '0') ? 'info' : 'success')
  }
}))

/** 表单字段：码值与外键改成下拉，不再让用户填数字 */
const formFields = computed(() => props.fields.map(f => {
  const custom = props.fieldOptions && props.fieldOptions[f.prop]
  if (custom) return { ...f, type: undefined, options: custom }
  if (f.options) return f
  const opts = optionsOf(props.table, f.prop, refNames)
  return opts && opts.length ? { ...f, type: undefined, options: opts } : f
}))
const formRules = computed(() => {
  const r = {}
  formFields.value.forEach(f => {
    // required: 'create' 表示只在新增时必填（如初始密码，编辑留空表示不修改）
    if (f.required === 'create' && editing.value) return
    if (f.required) r[f.prop] = [{ required: true, message: '请填写' + f.label, trigger: 'blur' }]
  })
  return r
})

async function load(p = page.value) {
  page.value = p; loading.value = true
  try {
    const q = { page: p, size, keyword: keyword.value, ...props.filters }
    const d = await request.get('/data/' + props.table, { params: q })
    rows.value = d.rows || []; total.value = Number(d.total || 0)
  } finally { loading.value = false }
}
function blank() {
  Object.keys(form).forEach(k => delete form[k])
  formFields.value.forEach(f => { form[f.prop] = f.default ?? '' })
  // 新增时按外部指定覆盖默认值（如阵容的 match_id / team_id 固定为本队本场），编辑时不覆盖
  if (!editing.value && props.formDefaults) Object.assign(form, props.formDefaults)
}
async function openCreate() { editing.value = false; editId.value = null; await loadRefs(); blank(); dialog.value = true }
async function openEdit(row) {
  editing.value = true; editId.value = row.id; await loadRefs(); blank()
  formFields.value.forEach(f => { form[f.prop] = row[f.prop] ?? '' })
  dialog.value = true
}
/** 生成"今天"，按字段类型给 date / datetime 格式 */
function today(type) {
  const d = new Date(), p = n => String(n).padStart(2, '0')
  const day = `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
  return type === 'datetime' ? `${day} ${p(d.getHours())}:${p(d.getMinutes())}:00` : day
}
/** 把用户手动输入的不规范日期（如 2026-6-1）补齐为 2026-06-01，避免后端格式校验失败 */
function normalizeDate(v, type) {
  if (v instanceof Date) {
    const p = n => String(n).padStart(2, '0')
    const day = `${v.getFullYear()}-${p(v.getMonth() + 1)}-${p(v.getDate())}`
    return type === 'datetime' ? `${day} ${p(v.getHours())}:${p(v.getMinutes())}:${p(v.getSeconds())}` : day
  }
  const s = String(v).trim()
  const m = s.match(/^(\d{4})-(\d{1,2})-(\d{1,2})(?:[ T](\d{1,2}):(\d{2})(?::(\d{2}))?)?$/)
  if (!m) return s
  const p = n => String(n).padStart(2, '0')
  const day = `${m[1]}-${p(m[2])}-${p(m[3])}`
  if (type === 'datetime') return `${day} ${p(m[4] || 0)}:${p(m[5] || 0)}:${p(m[6] || 0)}`
  return day
}
/** 数值/日期字段留空时不提交该字段，避免后端收到空字符串 */
function payload() {
  const out = {}
  formFields.value.forEach(f => {
    let v = form[f.prop]
    if (v === '' || v === null || v === undefined || (typeof v === 'number' && Number.isNaN(v))) return
    if (f.type === 'date' || f.type === 'datetime') v = normalizeDate(v, f.type)
    out[f.prop] = v
  })
  return out
}
async function save() {
  await formRef.value.validate(async ok => {
    if (!ok) return
    saving.value = true
    try {
      const body = payload()
      if (editing.value) await request.put('/data/' + props.table + '/' + editId.value, body)
      else await request.post('/data/' + props.table, body)
      ElMessage.success(editing.value ? '修改成功' : '新增成功')
      dialog.value = false
      await loadRefs()  // 保存后同步刷新关联名称，表格里的赛季 / 赛事列立即显示新名称
      load(editing.value ? page.value : 1)
      emit('saved')
    } finally { saving.value = false }
  })
}
async function remove(row) {
  let info
  try {
    info = await request.get('/data/' + props.table + '/' + row.id + '/references')
  } catch (e) { return }  // 错误提示已由 request 拦截器统一显示
  if (!info || !info.refs || !info.refs.length) {
    try { await ElMessageBox.confirm('确定删除该记录？', '提示', { type: 'warning' }) } catch (e) { return }
    try {
      await request.delete('/data/' + props.table + '/' + row.id)
      ElMessage.success('删除成功'); await loadRefs(); load()
    } catch (e) { /* 拦截器已提示 */ }
    return
  }
  delInfo.value = info
  delMode.value = info.canUnlink ? 'unlink' : (info.canCascade ? 'cascade' : '')
  delDialog.value = true
}
async function confirmDelete() {
  if (!delInfo.value || !delMode.value) return
  deleting.value = true
  try {
    await request.delete('/data/' + props.table + '/' + delInfo.value.id, { params: { mode: delMode.value } })
    ElMessage.success(delMode.value === 'unlink' ? '已解除关联并删除（业务数据已保留）' : '已连同关联数据一起删除')
    delDialog.value = false; delInfo.value = null
    await loadRefs()  // 关联下拉里被删掉的记录立即消失
    load()
  } finally { deleting.value = false }
}

function exportCsv() {
  if (!rows.value.length) return ElMessage.warning('没有可导出的数据')
  const heads = cols.value.map(c => c.label)
  const lines = [heads.join(',')].concat(rows.value.map(r => cols.value.map(c => {
    const v = c.map ? c.map(r[c.prop]) : r[c.prop]
    return '"' + String(v ?? '').replace(/"/g, '""') + '"'
  }).join(',')))
  const blob = new Blob(['\ufeff' + lines.join('\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a'); a.href = url
  a.download = props.table + '.csv'; a.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
watch(() => props.filters, () => load(1), { deep: true })
watch(() => props.table, async () => { keyword.value = ''; page.value = 1; await loadRefs(); await load(1); })
onMounted(async () => { await loadRefs(); load(1) })
defineExpose({ load })
</script>

<style scoped>
.del-check { font-size: 14px; line-height: 1.6; }
.del-lead { margin: 0 0 10px; }
.ref-list {
  list-style: none; margin: 0 0 14px; padding: 8px 12px; background: #f7f9fc;
  border: 1px solid #e6eaf0; border-radius: 6px; max-height: 190px; overflow: auto;
}
.ref-list li { display: flex; align-items: center; gap: 10px; padding: 3px 0; }
.ref-name { min-width: 96px; font-weight: 600; }
.ref-col { flex: 1; color: #8a94a6; font-family: monospace; font-size: 12px; }
.ref-num { color: #d03050; font-weight: 600; }
.del-modes { display: flex; flex-direction: column; align-items: flex-start; gap: 12px; }
.del-modes :deep(.el-radio) { height: auto; align-items: flex-start; margin-right: 0; white-space: normal; }
.del-modes :deep(.el-radio__label) { line-height: 1.6; }
.mode-desc { color: #7b8496; font-size: 12px; margin-top: 2px; }
.del-warn { color: #c45656; margin: 12px 0 0; font-weight: 600; }
.del-note { color: #8a94a6; font-size: 12px; margin: 8px 0 0; }
</style>

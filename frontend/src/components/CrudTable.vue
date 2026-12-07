<template>
<div>
  <div class="card" v-if="title || desc">
    <h3 v-if="title">{{ title }}</h3>
    <p class="desc" v-if="desc">{{ desc }}</p>
  </div>
  <div class="ok-tip" v-if="!writable">
    当前登录：<b>{{ roleName() }}</b>（只读查看）。本表由 <b>{{ tableOwner(props.table) }}</b> 维护，新增 / 编辑 / 删除按钮已对本端隐藏。
  </div>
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
            :editable="true" :clearable="true" placeholder="可直接输入或点选" style="flex:1" />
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
</div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
const emit = defineEmits(['saved'])
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus, Download } from '@element-plus/icons-vue'
import request from '../api/request'
import { canWriteTable, tableOwner, roleName } from '../utils/perm'
import { LABEL_COL, dictOf, display, optionsOf, refOf } from '../utils/dict'

const props = defineProps({
  table: { type: String, required: true },
  columns: { type: Array, required: true },
  fields: { type: Array, required: true },
  title: String, desc: String, filters: { type: Object, default: () => ({}) }
})
const rows = ref([]), total = ref(0), page = ref(1), size = 20
const keyword = ref(''), loading = ref(false), dialog = ref(false), editing = ref(false), saving = ref(false)
const formRef = ref(), form = reactive({}), editId = ref(null)
const writable = computed(() => canWriteTable(props.table))

// 关联表名称缓存：{ d08_season: { 1: '2026 春季联赛' } }
const refNames = reactive({})
async function loadRefs() {
  const need = new Map()
  ;[...props.columns, ...props.fields].forEach(x => {
    const r = refOf(props.table, x.prop)
    if (r) need.set(r.table + '|' + (r.role ?? ''), r)
  })
  for (const [key, r] of need) {
    if (refNames[key]) continue
    try {
      const d = await request.get('/data/' + r.table, { params: { page: 1, size: 500 } })
      const map = {}
      const col = LABEL_COL[r.table] || 'id'
      ;(d.rows || []).forEach(row => {
        // 账号表按角色过滤：教练只列教练，球员只列学生
        if (r.role && Number(row.default_role) !== r.role) return
        map[row.id] = row[col] ?? ('#' + row.id)
      })
      refNames[key] = map
    } catch (e) { refNames[key] = {} }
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
}
function openCreate() { editing.value = false; editId.value = null; blank(); dialog.value = true }
function openEdit(row) {
  editing.value = true; editId.value = row.id; blank()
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
      dialog.value = false; load(editing.value ? page.value : 1)
      emit('saved')
    } finally { saving.value = false }
  })
}
async function remove(row) {
  try {
    await ElMessageBox.confirm('确定删除该记录？', '提示', { type: 'warning' })
  } catch (e) { return }
  try {
    await request.delete('/data/' + props.table + '/' + row.id)
    ElMessage.success('删除成功'); load()
  } catch (e) { /* 错误提示已由 request 拦截器统一显示 */ }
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

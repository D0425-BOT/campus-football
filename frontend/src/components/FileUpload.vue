<template>
<div class="fu">
  <div class="fu-head">
    <span class="fu-title">{{ title }}</span>
    <el-upload
      :show-file-list="false"
      :http-request="doUpload"
      :before-upload="beforeUpload"
      accept=".jpg,.jpeg,.png,.pdf,.docx,.xlsx">
      <el-button size="small" type="primary" plain :loading="uploading">上传附件</el-button>
    </el-upload>
    <span class="fu-tip">支持 JPG / PNG / PDF / DOCX / XLSX，单个不超过 5MB</span>
  </div>

  <el-table :data="files" border size="small" max-height="220" style="margin-top:8px">
    <el-table-column prop="file_name" label="文件名" />
    <el-table-column label="大小" width="100">
      <template #default="{row}">{{ kb(row.file_size) }}</template>
    </el-table-column>
    <el-table-column prop="create_time" label="上传时间" width="170" />
    <el-table-column label="操作" width="90">
      <template #default="{row}">
        <el-button size="small" text type="primary" @click="download(row)">下载</el-button>
      </template>
    </el-table-column>
  </el-table>
  <el-empty v-if="files.length === 0" description="暂无附件" :image-size="60" />
</div>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const props = defineProps({
  bizType: { type: String, default: '其他' },
  bizId: { type: [Number, String], default: 0 },
  title: { type: String, default: '附件材料' }
})

const files = ref([]), uploading = ref(false)

function kb(n) {
  if (!n) return '—'
  const v = Number(n)
  return v > 1024 * 1024 ? (v / 1024 / 1024).toFixed(2) + ' MB' : Math.max(1, Math.round(v / 1024)) + ' KB'
}

function beforeUpload(file) {
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('上传被拦下：单个文件不得超过 5MB')
    return false
  }
  return true
}

async function doUpload(opt) {
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', opt.file)
    fd.append('bizType', props.bizType)
    fd.append('bizId', String(props.bizId || 0))
    await request.post('/file/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
    ElMessage.success('上传成功')
    await load()
  } finally { uploading.value = false }
}

async function load() {
  const list = await request.get('/file/list', { params: { bizType: props.bizType, bizId: props.bizId || 0 } })
  files.value = list || []
}

async function download(row) {
  try {
    // 通过 Authorization 头传递令牌（不再把 token 拼进 URL），以 Blob 方式下载
    const blob = await request.get('/file/download/' + row.id, { responseType: 'blob' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = row.file_name || ('附件' + row.id)
    a.click()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch (e) { /* 错误提示由 request 拦截器统一显示 */ }
}

watch(() => [props.bizType, props.bizId], load)
onMounted(load)
</script>

<style scoped>
.fu-head{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
.fu-title{font-size:13px;font-weight:700;color:#334155}
.fu-tip{font-size:11px;color:#94a3b8}
</style>

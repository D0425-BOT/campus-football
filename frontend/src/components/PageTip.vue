<template>
  <el-alert class="page-tip" :title="title" type="info" :closable="false" show-icon effect="light">
    <template #default>{{ text }}</template>
  </el-alert>
</template>

<script setup>
defineProps({
  title: { type: String, default: '操作提示' },
  text: { type: String, default: '' }
})
</script>

<style scoped>
.page-tip{margin:0 0 14px;padding:8px 12px;background:#eff6ff;border:1px solid #dbeafe;color:#1e40af;line-height:1.7}
.page-tip :deep(.el-alert__title){font-size:12px;font-weight:700}
.page-tip :deep(.el-alert__description){font-size:12px;margin-top:2px}
.page-tip :deep(.el-alert__icon){font-size:15px}
</style>

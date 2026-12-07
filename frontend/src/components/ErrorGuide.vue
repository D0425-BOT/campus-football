<template>
  <div v-if="guide" class="guide" :class="'guide-' + guide.kind" role="status" aria-live="polite">
    <span class="guide-mark" aria-hidden="true">!</span>
    <div class="guide-body">
      <div class="guide-main">{{ guide.message }}</div>
      <div v-if="guide.hint" class="guide-hint">{{ guide.hint }}</div>
    </div>
    <el-button v-if="guide.action" size="small" type="primary" plain @click="go">
      {{ guide.action.label }}
    </el-button>
    <button class="guide-close" type="button" aria-label="关闭提示" @click="clearGuide">×</button>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { errorState, clearGuide } from '../utils/errorCopy'

const guide = computed(() => errorState.guide)
const router = useRouter()
function go() {
  const path = guide.value?.action?.path
  clearGuide()
  if (path) router.push(path)
}
</script>

<style scoped>
/* 引导条：只说下一步，不重复红色长条；颜色跟随错误类型但保持克制 */
.guide{
  display:flex;align-items:center;gap:12px;
  margin:14px 16px 0;padding:11px 14px;border:1px solid #fde68a;
  border-left:3px solid #f59e0b;border-radius:6px;
  background:#fffbeb;color:#92400e;font-size:13px;line-height:1.6;
}
.guide-blocked{background:#fff7ed;border-color:#fed7aa;border-left-color:#ea580c;color:#9a3412}
.guide-system{background:#fef2f2;border-color:#fecaca;border-left-color:#dc2626;color:#991b1b}
.guide-mark{
  flex:none;width:20px;height:20px;border-radius:50%;
  background:#f59e0b;color:#fff;font-weight:700;font-size:13px;
  display:flex;align-items:center;justify-content:center;
}
.guide-blocked .guide-mark{background:#ea580c}
.guide-system .guide-mark{background:#dc2626}
.guide-body{flex:1;min-width:0}
.guide-main{font-weight:700}
.guide-hint{font-size:12px;margin-top:2px;opacity:.9}
.guide-close{
  flex:none;border:0;background:transparent;color:inherit;
  font-size:18px;line-height:1;cursor:pointer;padding:2px 4px;opacity:.6;
}
.guide-close:hover{opacity:1}
@media (prefers-reduced-motion: reduce){ .guide *{transition:none!important} }
</style>

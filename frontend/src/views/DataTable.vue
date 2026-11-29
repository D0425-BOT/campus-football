<template>
<div class="page">
  <CrudTable v-if="schema" v-bind="schema" :table="table" />
  <div class="card" v-else><h3>未配置的表</h3><p class="desc">{{ table }} 暂无页面配置</p></div>
</div>
</template>
<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CrudTable from '../components/CrudTable.vue'
import { TABLE_SCHEMAS } from '../utils/schemas'
import { canReadTable } from '../utils/perm'
const route = useRoute(), router = useRouter()
const table = computed(() => route.params.table)
const schema = computed(() => canReadTable(table.value) ? TABLE_SCHEMAS[table.value] : null)
if (!canReadTable(table.value)) router.replace('/home')
</script>

<template>
  <div class="page">
    <div class="page-head"><h1>题库</h1><p>面试中已提问的技术点（后端按简历 chatId 在 Redis 中记录）。</p></div>
    <div class="card">
      <div class="row-between">
        <h2>已提问技术点（{{ data?.count ?? 0 }} 个）</h2>
        <el-button type="danger" plain :disabled="!data?.count" @click="onClear">清空并重新开始</el-button>
      </div>
      <p v-if="data" class="muted">用户：{{ data.username }} · chatId：<span class="mono">{{ data.chatId }}</span></p>
      <div v-if="data?.topics?.length" class="mt-3">
        <el-tag v-for="t in data.topics" :key="t" style="margin: 3px">{{ t }}</el-tag>
      </div>
      <EmptyState v-else title="还没有提问记录" desc="开始一次模拟面试，技术点会自动记录在这里。" action-label="去面试" @action="$router.push('/interview')" />
      <el-divider />
      <h2>手动添加技术点</h2>
      <p class="muted">多个技术点用逗号、中文逗号或顿号分隔（后端按 [,，、] 切分）。</p>
      <div style="display: flex; gap: 8px">
        <el-input v-model="addInput" placeholder="例如：Spring, Redis, JVM" />
        <el-button type="primary" :loading="adding" @click="onAdd">添加</el-button>
      </div>
    </div>
    <el-alert v-if="error" type="error" :title="error" class="mt-4" show-icon />
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { topicsApi } from '@/api/topics'
import type { TopicsListData } from '@/types/backend'

const data = ref<TopicsListData | null>(null)
const addInput = ref('')
const adding = ref(false)
const error = ref('')

async function load() {
  try { data.value = await topicsApi.list() }
  catch (e) { error.value = e instanceof Error ? e.message : '加载失败' }
}
async function onAdd() {
  if (!addInput.value.trim()) return ElMessage.warning('请先输入技术点')
  adding.value = true
  try {
    const msg = await topicsApi.add(addInput.value.trim())
    ElMessage.success(msg)
    addInput.value = ''
    await load()
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '添加失败') }
  finally { adding.value = false }
}
async function onClear() {
  try {
    await ElMessageBox.confirm('清空后技术点记录将删除，可以重新开始面试。确定清空吗？', '清空题库', { type: 'warning' })
    const msg = await topicsApi.clear()
    ElMessage.success(msg)
    await load()
  } catch { /* 取消或失败时不处理 */ }
}
onMounted(load)
</script>

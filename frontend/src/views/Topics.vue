<template>
  <div class="page">
    <div class="sub-nav"><button type="button" class="active" @click="$router.push('/topics')">技术点</button><button type="button" class="" @click="$router.push('/topics/stats')">统计</button><button type="button" class="" @click="$router.push('/mistakes')">错题本</button><button type="button" @click="$router.push('/history')">面试记录</button></div>
    <div class="page-head"><h1>技术点</h1><p>面试中已提问的技术点，按本次模拟面试的会话记录。</p></div>
    <div class="card">
      <div class="row-between">
        <h2>已提问技术点（{{ data?.count ?? 0 }} 个）</h2>
        <span>
          <el-button plain :loading="loading" @click="load">刷新</el-button>
          <el-button type="danger" plain :disabled="!data?.count" @click="onClear">清空并重新开始</el-button>
        </span>
      </div>
      <p v-if="data" class="muted">
        用户：{{ data.username }} · 来源简历：{{ sourceResume }}
        <el-tooltip :content="`会话标识：${data.chatId}`" placement="top">
          <span class="mono">（会话 {{ shortChatId }}）</span>
        </el-tooltip>
      </p>
      <el-alert v-if="organizing" type="info" title="技术点整理中：面试刚结束时提取需要几秒，正在自动刷新…" show-icon class="mt-3" />
      <el-skeleton v-if="loading && !data" :rows="3" animated class="mt-3" />
      <div v-else-if="data?.topics?.length" class="mt-3">
        <el-tag v-for="t in data.topics" :key="t" style="margin: 3px">{{ t }}</el-tag>
      </div>
      <EmptyState v-else-if="!organizing" title="还没有提问记录" desc="开始一次模拟面试，技术点会自动记录在这里。" action-label="去面试" @action="$router.push('/interview')" />
      <el-divider />
      <h2>手动添加技术点</h2>
      <p class="muted">多个技术点用逗号、中文逗号或顿号分隔。</p>
      <div style="display: flex; gap: 8px">
        <el-input v-model="addInput" placeholder="例如：Spring, Redis, JVM" @keyup.enter="onAdd" />
        <el-button type="primary" :loading="adding" @click="onAdd">添加</el-button>
      </div>
    </div>
    <el-alert v-if="error" type="error" :title="error" class="mt-4" show-icon />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { topicsApi } from '@/api/topics'
import type { TopicsListData } from '@/types/backend'

const data = ref<TopicsListData | null>(null)
const addInput = ref('')
const adding = ref(false)
const error = ref('')
const loading = ref(true)
const organizing = ref(false)
let timers: ReturnType<typeof setTimeout>[] = []

const sourceResume = computed(() => {
  const id = data.value?.chatId ?? ''
  const idx = id.lastIndexOf('_')
  return idx > 0 ? id.slice(0, idx) : '本次模拟面试'
})
const shortChatId = computed(() => {
  const id = data.value?.chatId ?? ''
  return id.length > 18 ? `${id.slice(0, 10)}…${id.slice(-4)}` : id
})

async function load() {
  loading.value = true
  try { data.value = await topicsApi.list() }
  catch (e) { error.value = e instanceof Error ? e.message : '加载失败' }
  finally { loading.value = false }
}
// 技术点由 AI 在面试中异步提取，刚结束时可能还没写完：为 0 时有限重试，不无限轮询
function scheduleRetry() {
  if (Number(data.value?.count ?? 0) > 0) return
  organizing.value = true
  const delays = [1500, 3000, 5000]
  delays.forEach((delay, i) => {
    timers.push(setTimeout(async () => {
      await load()
      if (Number(data.value?.count ?? 0) > 0 || i === delays.length - 1) organizing.value = false
    }, delay))
  })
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
    await ElMessageBox.confirm('清空后技术点记录将删除，可以重新开始面试。确定清空吗？', '清空技术点', { type: 'warning' })
    const msg = await topicsApi.clear()
    ElMessage.success(msg)
    await load()
  } catch { /* 取消或失败时不处理 */ }
}
onMounted(async () => { await load(); scheduleRetry() })
onBeforeUnmount(() => { timers.forEach(clearTimeout); timers = [] })
</script>

<style scoped>
.sub-nav { display: inline-flex; gap: 4px; background: var(--lj-surface-muted); padding: 4px; border-radius: 12px; margin-bottom: 18px; }
.sub-nav button { border: none; background: none; cursor: pointer; font: inherit; padding: 7px 18px; border-radius: 9px; font-size: 14px; color: var(--lj-text-secondary); }
.sub-nav button.active { background: var(--lj-surface); color: var(--lj-text); font-weight: 600; box-shadow: 0 1px 4px rgb(26 26 26 / 0.07); }
</style>

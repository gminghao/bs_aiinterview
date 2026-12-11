<template>
  <div class="page">
    <div class="page-head">
      <h1>工作台</h1>
      <p>一屏看清你在哪、接下来做什么。</p>
    </div>
    <StepProgress :steps="['简历导入', '面试准备', '模拟面试', '复盘与错题']" :current="step" class="mb-4" />
    <div v-if="loading" class="card"><el-skeleton :rows="4" animated /></div>
    <div v-else class="grid-4">
      <div class="card stat-card" @click="$router.push('/resume')"><p class="stat-label">简历状态</p><p class="stat-num">{{ resumeChecked === null ? '—' : resumeChecked ? '已上传' : '未上传' }}</p><p class="muted">{{ resumeChecked ? '可以开始面试' : '先上传简历再面试' }}</p></div>
      <div class="card stat-card" @click="$router.push('/topics')"><p class="stat-label">已提问技术点</p><p class="stat-num">{{ topicsCount ?? '—' }}</p><p class="muted">累计覆盖的技术点数</p></div>
      <div class="card stat-card" @click="$router.push('/mistakes')"><p class="stat-label">错题总数</p><p class="stat-num">{{ mistakeTotal ?? '—' }}</p><p class="muted">待复习的错题</p></div>
      <div class="card stat-card" @click="$router.push('/interview')"><p class="stat-label">面试题库</p><p class="stat-num">{{ poolTotal ?? '—' }}</p><p class="muted">最近一次生成的题目数</p></div>
    </div>
    <div class="grid-2 mt-4">
      <div class="card">
        <h2>下一步</h2>
        <p class="muted">按主线走：{{ nextAction }}</p>
        <div class="mt-3">
          <el-button type="primary" @click="$router.push(nextRoute)">{{ nextLabel }}</el-button>
          <el-button @click="$router.push('/interview')">直接去面试</el-button>
        </div>
      </div>
      <div class="card">
        <h2>已提问技术点</h2>
        <el-skeleton v-if="loading" :rows="2" animated />
        <div v-else-if="topics.length">
          <el-tag v-for="t in topics.slice(0, 12)" :key="t" class="mt-2" style="margin-right: 6px">{{ t }}</el-tag>
        </div>
        <EmptyState v-else title="还没有提问记录" desc="开始一次模拟面试，技术点会自动记录在这里。" action-label="开始面试" @action="$router.push('/interview')" />
      </div>
    </div>
    <el-alert v-if="error" type="error" :title="error" class="mt-4" show-icon />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import StepProgress from '@/components/StepProgress.vue'
import EmptyState from '@/components/EmptyState.vue'
import { resumeApi } from '@/api/resume'
import { topicsApi } from '@/api/topics'
import { mistakesApi } from '@/api/mistakes'
import { useInterviewStore } from '@/stores/interview'

const resumeChecked = ref<boolean | null>(null)
const topicsCount = ref<number | null>(null)
const topics = ref<string[]>([])
const mistakeTotal = ref<number | null>(null)
const error = ref('')
const loading = ref(true)
const interviewStore = useInterviewStore()
const poolTotal = computed(() => interviewStore.pool?.totalCount ?? null)

const step = computed(() => {
  if (!resumeChecked.value) return 0
  if (!topicsCount.value) return 1
  return (mistakeTotal.value ?? 0) > 0 ? 3 : 2
})
const nextAction = computed(() =>
  !resumeChecked.value ? '上传简历（PDF / Markdown）' : !topicsCount.value ? '生成题库并开始第一次模拟面试' : '继续面试或复习错题')
const nextRoute = computed(() => (!resumeChecked.value ? '/resume' : '/interview'))
const nextLabel = computed(() => (!resumeChecked.value ? '上传简历' : '开始面试'))

onMounted(async () => {
  try {
    const [hasResume, topicsData, mistakes] = await Promise.all([
      resumeApi.check(),
      topicsApi.list(),
      mistakesApi.list(1, 1)
    ])
    resumeChecked.value = hasResume
    topicsCount.value = topicsData.count
    topics.value = topicsData.topics ?? []
    mistakeTotal.value = mistakes.total
  } catch (e) {
    error.value = e instanceof Error ? e.message : '仪表盘数据加载失败'
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.stat-card { cursor: pointer; transition: border-color 120ms, background 120ms; }
.stat-card:hover { border-color: var(--lj-border-strong); background: #f7f5f1; }
</style>

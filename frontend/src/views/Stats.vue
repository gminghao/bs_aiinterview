<template>
  <div class="page">
    <div class="page-head"><h1>技术点统计</h1><p>已提问技术点的分类统计（后端按关键词规则归类）。</p></div>
    <div v-if="loading" class="card"><el-skeleton :rows="5" animated /></div>
    <div v-else-if="data" class="grid-3">
      <div class="card"><p class="stat-label">技术点总数</p><p class="stat-num">{{ data.totalCount }}</p></div>
      <div class="card"><p class="stat-label">分类数</p><p class="stat-num">{{ Object.keys(data.categoryCount ?? {}).length }}</p></div>
      <div class="card"><p class="stat-label">覆盖最多的分类</p><p class="stat-num" style="font-size: 20px">{{ topCategory }}</p></div>
    </div>
    <div v-if="data" class="card">
      <h2>分类统计</h2>
      <div v-for="([k, v]) in Object.entries(data.categoryCount ?? {})" :key="k" class="stat-row">
        <span>{{ k }}</span>
        <el-progress :percentage="pct(v)" :stroke-width="10" style="flex: 1" />
        <span class="stat-num-sm">{{ v }}</span>
      </div>
      <el-divider />
      <h2>全部技术点</h2>
      <div v-if="data.topics?.length">
        <el-tag v-for="t in data.topics" :key="t" style="margin: 3px">{{ t }}</el-tag>
      </div>
      <EmptyState v-else title="还没有提问记录" desc="开始一次模拟面试，技术点会自动记录并统计。" action-label="去面试" @action="$router.push('/interview')" />
    </div>
    <el-alert v-if="error" type="error" :title="error" class="mt-4" show-icon />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import { topicsApi } from '@/api/topics'
import type { TopicsStatsData } from '@/types/backend'

const data = ref<TopicsStatsData | null>(null)
const error = ref('')
const loading = ref(true)
const topCategory = computed(() => {
  const entries = Object.entries(data.value?.categoryCount ?? {})
    .map(([k, v]) => [k, Number(v) || 0] as [string, number])
  if (!entries.length) return '—'
  const top = entries.sort((a, b) => b[1] - a[1])[0]
  // 总数为 0 时没有“覆盖最多”的分类，避免误报第一个分类
  return top[1] > 0 ? top[0] : '—'
})
function pct(v: number) {
  // 后端 totalCount 是字符串 "0"，直接相除会得到 NaN，先转数字并防除零
  const total = Number(data.value?.totalCount) || 0
  if (!total) return 0
  return Math.round(((Number(v) || 0) / total) * 100)
}
onMounted(async () => {
  try { data.value = await topicsApi.stats() }
  catch (e) { error.value = e instanceof Error ? e.message : '加载失败' }
  finally { loading.value = false }
})
</script>

<style scoped>
.stat-row { display: flex; align-items: center; gap: 12px; margin: 10px 0; }
.stat-row > span:first-child { width: 90px; }
.stat-num-sm { width: 32px; text-align: right; font-weight: 600; }
</style>

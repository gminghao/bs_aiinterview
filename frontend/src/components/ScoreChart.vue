<template>
  <div v-if="points.length" class="card chart-card">
    <div class="row-between">
      <h2>面试分数走势</h2>
      <span class="muted">最近 {{ points[points.length - 1].score }} 分 · 共 {{ points.length }} 场</span>
    </div>
    <svg viewBox="0 0 320 110" class="chart">
      <line x1="10" y1="95" x2="310" y2="95" stroke="#E7E3DA" />
      <polyline :points="line" fill="none" stroke="#D96C00" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" />
      <g v-for="(p, i) in coords" :key="i" @click="$router.push('/history')" style="cursor:pointer">
        <circle :cx="p.x" :cy="p.y" :r="i === coords.length - 1 ? 5 : 4" :fill="i === coords.length - 1 ? '#D96C00' : '#fff'" stroke="#D96C00" stroke-width="2" />
        <text :x="p.x" :y="p.y - 9" font-size="11" fill="#756F67" text-anchor="middle">{{ p.score }}</text>
      </g>
    </svg>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { interviewApi } from '@/api/interview'
const points = ref<{ score: number }[]>([])
onMounted(async () => {
  try {
    const hist = (await interviewApi.history()) ?? []
    points.value = hist.filter((h: any) => h.overallScore != null)
      .slice(0, 8).reverse().map((h: any) => ({ score: Number(h.overallScore) }))
  } catch { points.value = [] }
})
const coords = computed(() => points.value.map((p, i) => ({
  score: p.score,
  x: points.value.length === 1 ? 160 : 20 + i * (280 / (points.value.length - 1)),
  y: 95 - (p.score / 100) * 80,
})))
const line = computed(() => coords.value.map(c => `${c.x},${c.y}`).join(' '))
</script>
<style scoped>
.chart-card{margin-bottom:16px}.chart{width:100%;height:auto}
</style>

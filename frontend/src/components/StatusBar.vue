<template>
  <div v-if="chips.length" class="status-bar">
    <button v-for="c in chips" :key="c.label" class="chip" :class="c.tone" @click="c.to && $router.push(c.to)">
      {{ c.label }} <b>{{ c.value }}</b>
    </button>
  </div>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { resumeApi } from '@/api/resume'
import { interviewApi } from '@/api/interview'
import { topicsApi } from '@/api/topics'
import { mistakesApi } from '@/api/mistakes'
const props = defineProps<{ page: 'dashboard' | 'resume' | 'interview' | 'review' }>()
const chips = ref<{ label: string; value: string; tone?: string; to?: string }[]>([])
onMounted(async () => {
  const out: typeof chips.value = []
  try {
    const [list, history, stats, mistakes] = await Promise.allSettled([
      resumeApi.list(), interviewApi.history(), topicsApi.stats(), mistakesApi.list(1, 1),
    ])
    const resumes = list.status === 'fulfilled' ? list.value : []
    const cur = resumes.find((r: any) => r.isCurrent)
    const hist = history.status === 'fulfilled' ? history.value : []
    const last = hist.find((h: any) => h.overallScore != null)
    const st: any = stats.status === 'fulfilled' ? stats.value : {}
    const mk = mistakes.status === 'fulfilled' ? (mistakes.value as any)?.total : null
    if (props.page === 'dashboard' || props.page === 'resume') {
      if (resumes.length) out.push({ label: '简历', value: `${resumes.length} 份`, to: '/resume' })
      if (cur?.score != null) out.push({ label: '当前简历', value: `${cur.score} 分`, to: '/resume' })
    }
    if (props.page === 'dashboard' || props.page === 'interview') {
      if (last) out.push({ label: '最近面试', value: `${last.overallScore} 分`, to: '/history' })
      if (hist.length) out.push({ label: '已练', value: `${hist.length} 场`, to: '/history' })
    }
    if (st.total != null) out.push({ label: '技术点', value: `${st.mastered ?? 0}/${st.total}`, tone: 'green', to: '/topics' })
    if (mk != null) out.push({ label: '错题', value: `${mk}`, tone: 'orange', to: '/mistakes' })
  } catch { /* 状态栏失败不阻断页面 */ }
  chips.value = out
})
</script>
<style scoped>
.status-bar{display:flex;flex-wrap:wrap;gap:8px;background:#fff;border:1px solid #E7E3DA;border-radius:12px;padding:10px 12px;margin-bottom:16px}
.chip{background:#F5F3EF;border:none;border-radius:999px;padding:5px 11px;font-size:13px;color:#141414;cursor:pointer;font-family:inherit}
.chip.green{background:#EAF6EF;color:#167A4A}.chip.orange{background:#FDF0E2;color:#A65300}
</style>

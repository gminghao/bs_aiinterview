<template>
  <div v-if="groups.length" class="skills">
    <div v-if="keywords.length" class="kw-cloud">
      <span v-for="(k, i) in keywords" :key="k" class="tag" :class="['t' + (i % 3)]">{{ k }}</span>
    </div>
    <div v-for="(g, i) in groups" :key="i" class="skill-card">
      <div class="skill-head"><b>{{ g.level }}</b><span class="muted">{{ g.tags.length }} 项技能</span></div>
      <p>{{ g.text }}</p>
      <div v-if="g.tags.length" class="tag-row">
        <span v-for="t in g.tags" :key="t" class="tag" :class="['t' + (i % 3)]">{{ t }}</span>
      </div>
    </div>
  </div>
  <p v-else class="empty">（未提取到）</p>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { splitSentences, tagsIn } from './resumeText'

const props = defineProps<{ text?: string; keywords?: string[] }>()
const keywords = computed(() => props.keywords || [])
const groups = computed(() =>
  splitSentences(props.text || '').map((s) => {
    const m = s.match(/^(熟悉|了解|掌握|精通|熟练使用|熟练)/)
    return {
      level: m ? m[1] : '专业知识',
      text: m ? s.slice(m[1].length).trim() : s,
      tags: tagsIn(s, keywords.value),
    }
  }),
)
</script>

<style scoped>
.skills { display: flex; flex-direction: column; gap: 12px; }
.kw-cloud { display: flex; flex-wrap: wrap; gap: 2px; background: #f5f3ef; border-radius: 12px; padding: 12px; }
.skill-card { border: 1px solid #f0eee9; border-radius: 12px; padding: 14px 16px; }
.skill-head { display: flex; justify-content: space-between; align-items: center; }
.skill-card p { margin: 8px 0; font-size: 13.5px; line-height: 1.75; color: #4a4741; }
.tag-row { display: flex; flex-wrap: wrap; gap: 2px; }
.tag { display: inline-block; border-radius: 999px; padding: 4px 10px; margin: 3px; font-size: 12px; border: 1px solid; }
.tag.t0 { background: #fff3e6; color: #9a4a00; border-color: #f3d3ae; }
.tag.t1 { background: #e8f6ee; color: #14663e; border-color: #bfe6d2; }
.tag.t2 { background: #edf2ff; color: #244a9a; border-color: #c9d8f8; }
.muted { color: #a39d94; font-size: 12px; }
.empty { color: #a39d94; }
</style>

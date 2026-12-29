<template>
  <div v-if="blocks.length" class="projects">
    <article v-for="(b, i) in blocks" :key="i" class="project-card">
      <div class="project-head">
        <h3>{{ b.title }}</h3>
        <span v-if="b.role" class="role">{{ b.role }}</span>
      </div>
      <ul>
        <li v-for="(line, j) in b.bullets" :key="j" v-html="safeMarkdown(line)" />
      </ul>
      <div v-if="tags(b).length" class="tag-row">
        <span v-for="t in tags(b)" :key="t" class="tag" :class="['t' + (i % 3)]">{{ t }}</span>
      </div>
      <div v-if="metrics(b).length" class="metrics">
        <span class="muted">量化成果</span><b>{{ metrics(b).join(' · ') }}</b>
      </div>
    </article>
  </div>
  <p v-else class="empty">（未提取到）</p>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { safeMarkdown } from '@/utils/safeMarkdown'
import { parseBlocks, tagsIn, type ResumeBlock } from './resumeText'

const props = defineProps<{ text?: string; keywords?: string[] }>()
const blocks = computed(() => parseBlocks(props.text || '', '项目经历'))
const tags = (b: ResumeBlock) => tagsIn(b.title + b.bullets.join(' '), props.keywords || [])
const metrics = (b: ResumeBlock) =>
  [...b.bullets.join(' ').matchAll(/\d+(?:\.\d+)?\s*(?:%|s|ms|倍|个|条|篇|万|人|次)/g)].map((m) => m[0]).slice(0, 4)
</script>

<style scoped>
.projects { display: flex; flex-direction: column; gap: 12px; }
.project-card { border: 1px solid #f0eee9; border-radius: 12px; padding: 14px 16px; }
.project-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
.project-head h3 { margin: 0; font-size: 15px; }
.role { background: #141414; color: #fff; font-size: 11px; border-radius: 999px; padding: 2px 9px; }
ul { margin: 8px 0; padding-left: 18px; }
li { font-size: 13.5px; line-height: 1.75; color: #4a4741; margin: 3px 0; }
.tag-row { display: flex; flex-wrap: wrap; gap: 2px; }
.tag { display: inline-block; border-radius: 999px; padding: 4px 10px; margin: 3px; font-size: 12px; border: 1px solid; }
.tag.t0 { background: #fff3e6; color: #9a4a00; border-color: #f3d3ae; }
.tag.t1 { background: #e8f6ee; color: #14663e; border-color: #bfe6d2; }
.tag.t2 { background: #edf2ff; color: #244a9a; border-color: #c9d8f8; }
.metrics { display: flex; justify-content: space-between; gap: 10px; flex-wrap: wrap; margin-top: 10px; padding-top: 10px; border-top: 1px solid #f5f3ef; font-size: 13px; }
.muted { color: #a39d94; font-size: 12px; }
.empty { color: #a39d94; }
</style>

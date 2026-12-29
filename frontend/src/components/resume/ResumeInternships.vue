<template>
  <div v-if="blocks.length" class="timeline">
    <div v-for="(b, i) in blocks" :key="i" class="tl-item">
      <div class="tl-head"><b>{{ b.title }}</b><span v-if="b.role" class="muted">{{ b.role }}</span></div>
      <ul>
        <li v-for="(line, j) in b.bullets" :key="j" v-html="safeMarkdown(line)" />
      </ul>
      <div v-if="tags(b).length" class="tag-row">
        <span v-for="t in tags(b)" :key="t" class="tag">{{ t }}</span>
      </div>
    </div>
  </div>
  <p v-else class="empty">（未提取到实习经历）</p>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { safeMarkdown } from '@/utils/safeMarkdown'
import { parseBlocks, tagsIn, type ResumeBlock } from './resumeText'

const props = defineProps<{ text?: string; keywords?: string[] }>()
const blocks = computed(() => parseBlocks(props.text || '', '实习经历'))
const tags = (b: ResumeBlock) => tagsIn(b.title + b.bullets.join(' '), props.keywords || [])
</script>

<style scoped>
.timeline { border-left: 2px solid #e7e3da; margin-left: 6px; padding-left: 20px; }
.tl-item { position: relative; padding: 0 0 18px; }
.tl-item::before { content: ''; position: absolute; left: -27px; top: 4px; width: 10px; height: 10px; border-radius: 50%; background: #d96c00; border: 2px solid #fff; box-shadow: 0 0 0 1px #e7e3da; }
.tl-item:last-child { padding-bottom: 2px; }
.tl-head { display: flex; gap: 10px; align-items: baseline; flex-wrap: wrap; font-size: 14.5px; }
ul { margin: 6px 0; padding-left: 18px; }
li { font-size: 13.5px; line-height: 1.75; color: #4a4741; margin: 3px 0; }
.tag-row { display: flex; flex-wrap: wrap; gap: 2px; }
.tag { display: inline-block; background: #fff3e6; color: #9a4a00; border: 1px solid #f3d3ae; border-radius: 999px; padding: 4px 10px; margin: 3px; font-size: 12px; }
.muted { color: #a39d94; font-size: 12px; }
.empty { color: #a39d94; }
</style>

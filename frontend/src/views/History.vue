<template>
  <div class="page">
    <div class="sub-nav"><button type="button" @click="$router.push('/topics')">技术点</button><button type="button" @click="$router.push('/topics/stats')">统计</button><button type="button" @click="$router.push('/mistakes')">错题本</button><button type="button" class="active">面试记录</button></div>
    <div class="page-head"><h1>面试记录</h1><p>对话与报告，服务端保存</p></div>
    <div class="grid-2" style="align-items:start">
      <div class="card">
        <h2>历史场次</h2>
        <el-skeleton v-if="loading" :rows="4" animated />
        <EmptyState v-else-if="!list.length" title="还没有面试记录" desc="完成一场模拟面试并生成报告后，会出现在这里。" action-label="去面试" @action="$router.push('/interview')" />
        <div v-for="h in list" :key="h.chatId" class="hist" :class="{ sel: detail?.chatId === h.chatId }" @click="open(h.chatId)">
          <div class="row-between"><strong>{{ h.title || '面试记录' }}</strong><el-tag size="small">{{ typeLabel(h.interviewType) }}</el-tag></div>
          <p class="muted">{{ h.messageCount || 0 }} 条消息<span v-if="h.overallScore != null"> · 面试 {{ h.overallScore }} 分</span><span v-if="h.resumeScore != null"> · 简历 {{ h.resumeScore }} 分</span></p>
        </div>
      </div>
      <div class="card">
        <EmptyState v-if="!detail" title="选择一场记录" desc="点左侧场次查看完整对话与面试报告。" />
        <template v-else>
          <h2>{{ detail.title }}</h2>
          <div v-if="detail.report" class="report">
            <p class="score">{{ detail.report.overallScore }}<span class="muted"> / 100 面试评分</span><span v-if="detail.report.resumeScore != null" class="muted"> · 简历评分 {{ detail.report.resumeScore }}</span></p>
            <p><strong>总结</strong>：{{ detail.report.summary }}</p>
            <p><strong>优点</strong>：{{ fmtList(detail.report.strengths) }}</p>
            <p><strong>不足</strong>：{{ fmtList(detail.report.weaknesses) }}</p>
            <p><strong>建议</strong>：{{ fmtList(detail.report.suggestions) }}</p>
          </div>
          <el-alert v-else type="info" title="本场尚未生成报告（面试进行中或未点结束生成报告）。" show-icon class="mb-4" />
          <div v-for="(m, i) in detail.messages" :key="i" class="msg" :class="m.role">
            <p class="msg-role">{{ m.role === 'ai' ? '面试官' : '你' }}</p>
            <p class="pre-wrap msg-text" v-html="m.role === 'ai' ? safeMarkdown(m.content) : escapeHtml(m.content)" />
          </div>
        </template>
      </div>
    </div>
  </div>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { interviewApi } from '@/api/interview'
import { safeMarkdown } from '@/utils/safeMarkdown'
const loading = ref(true)
const list = ref<any[]>([])
const detail = ref<any>(null)
function fmtList(v: any): string {
  if (Array.isArray(v)) return v.join('；')
  if (typeof v === 'string') { try { const a = JSON.parse(v); if (Array.isArray(a)) return a.join('；') } catch { /* plain */ } return v }
  return v ?? '—'
}
const typeLabel = (t: string) => (t === 'HR' ? 'HR面' : t === 'PRESSURE' ? '压力面' : t === 'RELAY' ? '轮询制' : '技术面')
const escapeHtml = (s: string) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
async function open(id: number) {
  try { detail.value = await interviewApi.historyDetail(id) } catch (e) { ElMessage.error(e instanceof Error ? e.message : '加载失败') }
}
onMounted(async () => {
  try { list.value = (await interviewApi.history()) ?? []; if (list.value.length) await open(list.value[0].chatId) }
  catch (e) { ElMessage.error(e instanceof Error ? e.message : '加载失败') }
  finally { loading.value = false }
})
</script>
<style scoped>
.hist { padding: 12px; border: 1px solid var(--lj-border); border-radius: 12px; margin-top: 10px; cursor: pointer; }
.hist.sel { border-color: #141414; }
.score { font-size: 30px; font-weight: 700; }
.report p { margin: 8px 0; }
</style>

<template>
  <div class="page">
    <div class="page-head"><h1>模拟面试</h1><p>AI 面试官按你的简历与 RAG 知识库出题，回答以流式方式逐字显示。</p></div>
    <StepProgress :steps="['简历导入', '面试准备', '模拟面试', '复盘与错题']" :current="2" class="mb-4" />
    <el-alert v-if="resumeChecked && !hasResume" type="warning" title="尚未上传简历：开始面试需要先上传简历，未上传时已禁用开始按钮。" show-icon class="mb-4">
      <el-button size="small" type="primary" class="mt-2" @click="$router.push('/resume')">去上传简历</el-button>
    </el-alert>

    <div class="grid-2" style="align-items: start">
      <!-- 左：对话 -->
      <div class="card">
        <div class="row-between"><h2>对话</h2><el-tag v-if="streaming" type="info">面试官输入中…</el-tag></div>
        <div class="chat-box">
          <div v-if="!messages.length">
            <el-skeleton v-if="!resumeChecked" :rows="3" animated />
            <EmptyState v-else-if="hasResume" title="还没开始" desc="点“开始面试”，AI 面试官会先根据你的简历出第一道题。" action-label="开始面试" @action="onStart" />
            <EmptyState v-else title="先上传简历" desc="上传简历后才能开始模拟面试，AI 会根据简历出题。" action-label="去上传简历" @action="$router.push('/resume')" />
          </div>
          <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role">
            <p class="msg-role">{{ m.role === 'ai' ? '面试官' : '你' }}</p>
            <p v-if="m.role === 'ai'" class="pre-wrap msg-text" v-html="safeMarkdown(m.text)" />
            <p v-else class="pre-wrap msg-text">{{ m.text }}</p>
            <el-button v-if="m.role === 'ai' && m.text" size="small" class="mt-2" @click="addToMistakes(m.text)">加入错题本</el-button>
          </div>
          <p v-if="streamError" class="error-text">{{ streamError }}</p>
        </div>
        <div class="mt-3" style="display: flex; gap: 8px">
          <el-input v-model="input" placeholder="输入你的回答…" :disabled="!started || streaming" @keyup.enter="onContinue" />
          <el-button type="primary" :loading="streaming" :disabled="!started" @click="onContinue">发送</el-button>
        </div>
        <div class="mt-3">
          <el-button type="primary" :loading="streaming || !resumeChecked" :disabled="started || !resumeChecked || !hasResume" @click="onStart">开始面试</el-button>
          <el-button :disabled="!started" @click="onReset">重新开始</el-button>
        </div>
        <p class="muted mt-3">限流提示：start 10 次/2 秒、continue 20 次/5 秒，频繁发送会被后端限流。</p>
      </div>

      <!-- 右：题库准备 -->
      <div>
        <div class="card">
          <h2>面试准备 · 题库</h2>
          <p class="muted">先生成题库（按简历），或直接预加载已有题库，再开始面试。</p>
          <el-upload :auto-upload="false" :on-change="onPoolFile" :file-list="poolFiles" accept=".pdf,.md,.markdown" :limit="1" class="mt-3">
            <el-button>选择简历文件</el-button>
          </el-upload>
          <div class="mt-3" style="display: flex; gap: 8px; flex-wrap: wrap">
            <el-input-number v-model="questionCount" :min="1" :max="50" label="题目数量" />
            <el-button type="primary" :loading="poolLoading" :disabled="!poolFile" @click="onGeneratePool">生成题库</el-button>
            <el-button :loading="poolLoading" @click="onPreloadPool">预加载题库</el-button>
          </div>
          <p v-if="pool" class="mt-3">题池 {{ pool.poolId }} · 共 {{ pool.totalCount }} 题 · 生成于 {{ pool.generatedAt }}</p>
          <div v-if="pool?.suggestions?.length" class="mt-2">
            <el-tag v-for="s in pool.suggestions" :key="s" type="info" style="margin: 2px">{{ s }}</el-tag>
          </div>
        </div>
        <div v-if="pool" class="card">
          <h2>题目列表</h2>
          <div v-for="(q, i) in pool.questions" :key="i" class="question">
            <p><strong>{{ i + 1 }}. {{ q.content }}</strong></p>
            <p class="muted">{{ q.category }} · {{ q.level }} · {{ q.keywords }}</p>
          </div>
          <div v-if="pool.categoryStats" class="mt-3">
            <p class="muted">分类统计：{{ Object.entries(pool.categoryStats).map(([k, v]) => `${k} ${v}`).join('；') }}</p>
            <p class="muted">难度统计：{{ Object.entries(pool.levelStats).map(([k, v]) => `${k} ${v}`).join('；') }}</p>
          </div>
        </div>
        <div v-else class="card">
          <EmptyState title="还没有题库" desc="上传简历文件生成题库，或点预加载使用已有题库。" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, type UploadFile } from 'element-plus'
import StepProgress from '@/components/StepProgress.vue'
import EmptyState from '@/components/EmptyState.vue'
import { postSse } from '@/composables/useSsePost'
import { interviewApi } from '@/api/interview'
import { resumeApi } from '@/api/resume'
import { mistakesApi } from '@/api/mistakes'
import { useInterviewStore } from '@/stores/interview'
import { safeMarkdown } from '@/utils/safeMarkdown'

interface Msg { role: 'ai' | 'user'; text: string }

const messages = ref<Msg[]>([])
const input = ref('')
const started = ref(false)
const streaming = ref(false)
const streamError = ref('')
const hasResume = ref(false)
const resumeChecked = ref(false)
const pool = ref(useInterviewStore().pool)
const poolFile = ref<File | null>(null)
const poolFiles = ref<UploadFile[]>([])
const questionCount = ref(20)
const poolLoading = ref(false)
const interviewStore = useInterviewStore()

function onPoolFile(file: UploadFile) {
  poolFile.value = (file.raw as File) ?? null
  poolFiles.value = [file]
}
async function onGeneratePool() {
  if (!poolFile.value) return
  poolLoading.value = true
  try {
    const p = await interviewApi.generatePool(poolFile.value, questionCount.value)
    interviewStore.setPool(p)
    pool.value = p
    ElMessage.success(`题库已生成，共 ${p.totalCount} 题`)
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '生成题库失败') }
  finally { poolLoading.value = false }
}
async function onPreloadPool() {
  poolLoading.value = true
  try {
    const p = await interviewApi.preloadPool()
    interviewStore.setPool(p)
    pool.value = p
    ElMessage.success(`题库已加载，共 ${p.totalCount} 题`)
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '预加载题库失败') }
  finally { poolLoading.value = false }
}

function stream(url: string, params: Record<string, string>, target: Msg) {
  streaming.value = true
  streamError.value = ''
  void postSse(url, params, {
    onChunk: (text) => { target.text += text },
    onDone: () => { streaming.value = false },
    onError: (err) => {
      streaming.value = false
      streamError.value = err.message
      ElMessage.error(err.message)
      // 流失败时清掉空的面试官气泡，并允许重新开始，避免“输入中”卡住
      if (!target.text) messages.value = messages.value.filter((m) => m !== target)
      if (!messages.value.length) { started.value = false; interviewStore.started = false }
    }
  })
}
async function onStart() {
  if (!hasResume.value) {
    ElMessage.warning('请先上传简历，再开始模拟面试')
    return
  }
  const target: Msg = { role: 'ai', text: '' }
  messages.value = [target]
  started.value = true
  interviewStore.started = true
  stream('/api/interview-chat/start', {}, target)
}
async function onContinue() {
  const text = input.value.trim()
  if (!text || streaming.value) return
  messages.value.push({ role: 'user', text })
  input.value = ''
  const target: Msg = { role: 'ai', text: '' }
  messages.value.push(target)
  stream('/api/interview-chat/continue', { userInput: text }, target)
}
function onReset() {
  messages.value = []
  input.value = ''
  started.value = false
  interviewStore.started = false
  streamError.value = ''
}
async function addToMistakes(questionContent: string) {
  try {
    await mistakesApi.add(questionContent)
    ElMessage.success('已加入错题本')
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '加入错题本失败') }
}
onMounted(async () => {
  try { hasResume.value = await resumeApi.check() } catch { hasResume.value = false }
  finally { resumeChecked.value = true }
})
</script>

<style scoped>
.chat-box { min-height: 320px; max-height: 520px; overflow-y: auto; border: 1px solid var(--lj-border); border-radius: var(--lj-radius); padding: 16px; background: var(--lj-surface-muted); }
.msg { margin-bottom: 16px; }
.msg-role { font-size: 12px; color: var(--lj-text-secondary); margin: 0 0 4px; }
.msg-text { margin: 0; background: var(--lj-surface); border: 1px solid var(--lj-border); border-radius: var(--lj-radius); padding: 10px 12px; }
.msg.user .msg-text { background: var(--lj-accent-soft); }
.question { border-bottom: 1px solid var(--lj-border); padding: 10px 0; }
.question:last-child { border-bottom: none; }
.error-text { color: var(--lj-danger); }
</style>

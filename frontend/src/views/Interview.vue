<template>
  <div class="page">
    <div class="page-head"><h1>模拟面试</h1><p>轮询制：技术 → HR → 压力，每轮 3 问</p></div>
    <StatusBar page="interview" />
    <ScoreChart />
    <el-alert v-if="resumeChecked && !hasResume" type="warning" title="尚未上传简历：开始面试需要先上传简历，未上传时已禁用开始按钮。" show-icon class="mb-4">
      <el-button size="small" type="primary" class="mt-2" @click="$router.push('/resume')">去上传简历</el-button>
    </el-alert>

    <div class="grid-2" style="align-items: start">
      <!-- 左：对话 -->
      <div class="card">
        <div class="row-between"><h2>对话</h2><el-tag v-if="streaming" type="info">面试官输入中…</el-tag></div>
        <div class="chat-box" ref="chatBox">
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
        <div class="voice-bar">
          <el-input
            v-model="input"
            type="textarea"
            :rows="3"
            :placeholder="voiceBlockedByHttp ? '当前为 HTTP 环境，浏览器禁止语音识别，请用 HTTPS 打开或直接打字回答。' : voiceSupported ? '点麦克风语音回答，识别文字会出现在这里，确认无误后发送。也可以直接打字。' : '当前浏览器不支持语音识别，请打字回答（Chrome / Edge 支持语音）。'"
            :disabled="!started || streaming"
          />
          <div class="voice-actions">
            <button
              type="button"
              class="mic-btn"
              :class="{ recording }"
              :disabled="streaming"
              :aria-label="recording ? '停止录音' : '开始语音回答'"
              @click="toggleVoice"
            >
              <svg width="23" height="23" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"><rect x="9" y="2.5" width="6" height="11" rx="3" /><path d="M5.5 11a6.5 6.5 0 0 0 13 0M12 17.5V21" /></svg>
            </button>
            <span class="mic-hint">{{ voiceHint }}</span>
            <span style="flex: 1" />
            <el-button :disabled="!input || streaming" @click="input = ''">清空</el-button>
            <el-button type="primary" :loading="streaming" :disabled="!started || !input.trim()" @click="onContinue">确认发送</el-button>
          </div>
        </div>
        <div class="mt-3">
          <el-radio-group v-model="interviewType" :disabled="started" class="mb-4">
            <el-radio-button value="RELAY">轮询制</el-radio-button>
            <el-radio-button value="TECH">技术面</el-radio-button>
            <el-radio-button value="HR">HR面</el-radio-button>
            <el-radio-button value="PRESSURE">压力面</el-radio-button>
          </el-radio-group>
          <div>
          <el-button type="primary" :loading="streaming || !resumeChecked" :disabled="started || !resumeChecked || !hasResume" @click="onStart">开始面试</el-button>
          <el-button :disabled="!started || streaming" :loading="finishing" @click="onFinish">结束并生成报告</el-button>
          <el-button :disabled="!started" @click="onReset">重新开始</el-button>
          </div>
        </div>
        <p class="muted mt-3">限流提示：start 10 次/2 秒、continue 20 次/5 秒，频繁发送会被后端限流。</p>
      </div>

      <!-- 右：题库准备 -->
      <div>
        <div class="card">
          <h2>面试准备 · 题库</h2>
          <p class="muted">用已保存的简历直接生成题库，无需重复上传；也可另选文件生成，或预加载已有题库。</p>
          <el-upload :auto-upload="false" :on-change="onPoolFile" :file-list="poolFiles" accept=".pdf,.md,.markdown,.txt,.png,.jpg,.jpeg,.gif,.bmp" :limit="1" class="mt-3">
            <el-button>选择简历文件</el-button>
          </el-upload>
          <div class="mt-3" style="display: flex; gap: 8px; flex-wrap: wrap">
            <el-input-number v-model="questionCount" :min="1" :max="50" label="题目数量" />
            <el-button type="primary" :loading="poolLoading" :disabled="!hasResume" @click="onGeneratePoolCurrent">用当前简历生成题库</el-button>
            <el-button :loading="poolLoading" :disabled="!poolFile" @click="onGeneratePool">用所选文件生成</el-button>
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
            <p class="muted">难度统计：{{ Object.entries(pool.levelStats || {}).map(([k, v]) => `${k} ${v}`).join('；') }}</p>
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
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, type UploadFile } from 'element-plus'
import StatusBar from '@/components/StatusBar.vue'
import ScoreChart from '@/components/ScoreChart.vue'
import EmptyState from '@/components/EmptyState.vue'
import { postSse, abortSse } from '@/composables/useSsePost'
import { interviewApi } from '@/api/interview'
import { resumeApi } from '@/api/resume'
import { mistakesApi } from '@/api/mistakes'
import { useInterviewStore, type InterviewMsg } from '@/stores/interview'
import { useAuthStore } from '@/stores/auth'
import { storeToRefs } from 'pinia'
import { safeMarkdown } from '@/utils/safeMarkdown'
import { useRouter } from 'vue-router'
const router = useRouter()

type Msg = InterviewMsg
const interviewStore = useInterviewStore()
const { messages, streaming, streamError, started } = storeToRefs(interviewStore)
const chatBox = ref<HTMLElement | null>(null)
watch(() => messages.value.map(m => m.text).join(''), async () => {
  await nextTick()
  if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight
})
const input = ref('')
const hasResume = ref(false)
const resumeChecked = ref(false)
const pool = ref(useInterviewStore().pool)
const poolFile = ref<File | null>(null)
const poolFiles = ref<UploadFile[]>([])
const questionCount = ref(20)
const interviewType = ref('RELAY')
const finishing = ref(false)
const poolLoading = ref(false)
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
async function onGeneratePoolCurrent() {
  poolLoading.value = true
  try {
    const p = await interviewApi.generatePoolFromCurrent(questionCount.value)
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
    if (!p || !p.totalCount) { ElMessage.warning('暂无可预加载的题库，先生成一份'); return }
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
  restoreSeq++ // 用户已主动开始，挂起的恢复结果作废
  if (!hasResume.value) {
    ElMessage.warning('请先上传简历，再开始模拟面试')
    return
  }
  const target: Msg = { role: 'ai', text: '' }
  messages.value = [target]
  started.value = true
  interviewStore.started = true
  stream('/api/interview-chat/start', { interviewType: interviewType.value }, target)
}
async function onContinue() {
  if (recording.value) recognition?.stop()
  const text = input.value.trim()
  if (!text || streaming.value) return
  messages.value.push({ role: 'user', text })
  input.value = ''
  const target: Msg = { role: 'ai', text: '' }
  messages.value.push(target)
  stream('/api/interview-chat/continue', { userInput: text }, target)
}
async function onFinish() {
  finishing.value = true
  try {
    const d = await interviewApi.finish()
    ElMessage.success(`报告已生成，面试评分 ${d.report?.overallScore ?? '-'} 分`)
    router.push('/history')
    started.value = false
    interviewStore.started = false
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '生成报告失败') }
  finally { finishing.value = false }
}
function onReset() {
  restoreSeq++
  abortSse(); streaming.value = false
  if (recording.value) recognition?.stop()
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

// ---- 语音转文字（浏览器 Web Speech API，纯前端，不经后端）----
type SpeechRecognitionLike = {
  lang: string
  interimResults: boolean
  continuous: boolean
  onresult: ((e: any) => void) | null
  onerror: ((e: any) => void) | null
  onend: (() => void) | null
  start: () => void
  stop: () => void
}
const SpeechRecognitionCtor =
  (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition
const voiceSupported = !!SpeechRecognitionCtor
// Chrome 仅在安全上下文（HTTPS 或 localhost）允许麦克风/语音识别；
// 明文 HTTP 的 IP 站点 isSecureContext=false，构造器存在但 start 必被拒。
const voiceBlockedByHttp = voiceSupported && !window.isSecureContext
const recording = ref(false)
let recognition: SpeechRecognitionLike | null = null
let voiceBase = ''

const voiceHint = computed(() => {
  if (voiceBlockedByHttp) return '当前为 HTTP 环境，浏览器禁止语音，请用 HTTPS 或打字回答'
  if (!voiceSupported) return '语音不可用，可打字回答'
  if (recording.value) return '录音中，再点一次停止'
  if (!started.value) return '开始面试后可语音回答'
  return '点击麦克风语音回答'
})

function toggleVoice() {
  if (voiceBlockedByHttp) {
    ElMessage.warning('当前为 HTTP 环境，浏览器禁止语音识别，请用 HTTPS 打开或打字回答')
    return
  }
  if (!voiceSupported) { ElMessage.warning('当前浏览器不支持语音识别，请用 Chrome / Edge 或打字回答'); return }
  if (streaming.value) return
  if (!started.value && !recording.value) { ElMessage.info('先点「开始面试」，开始后可语音回答'); return }
  if (recording.value) {
    recognition?.stop()
    return
  }
  recognition = new SpeechRecognitionCtor() as SpeechRecognitionLike
  recognition.lang = 'zh-CN'
  recognition.interimResults = true
  recognition.continuous = true
  voiceBase = input.value ? input.value.replace(/\s+$/, '') + ' ' : ''
  recognition.onresult = (e: any) => {
    let finalText = ''
    let interimText = ''
    for (let i = e.resultIndex; i < e.results.length; i++) {
      const r = e.results[i]
      if (r.isFinal) finalText += r[0].transcript
      else interimText += r[0].transcript
    }
    if (finalText) voiceBase += finalText
    input.value = voiceBase + interimText
  }
  recognition.onerror = (e: any) => {
    recording.value = false
    if (e?.error === 'not-allowed' || e?.error === 'service-not-allowed')
      ElMessage.warning(window.isSecureContext
        ? '麦克风权限被拒绝，请在浏览器设置中允许，或打字回答'
        : '当前为 HTTP 环境，浏览器禁止语音识别，请用 HTTPS 打开或打字回答')
    else if (e?.error === 'network') ElMessage.warning('语音识别网络异常（Chrome 识别走云端），可打字或重试')
    else if (e?.error && e.error !== 'aborted' && e.error !== 'no-speech')
      ElMessage.warning('语音识别中断，可继续打字或重试')
  }
  recognition.onend = () => { recording.value = false }
  try {
    recognition.start()
    recording.value = true
  } catch {
    ElMessage.warning('语音识别启动失败，可打字回答')
  }
}
onBeforeUnmount(() => { recognition?.stop() }) // 切页不 abort 面试流：后台继续，回来完整显示

let restoreSeq = 0
onMounted(async () => {
  const myRestore = ++restoreSeq
  const sessionGen = useAuthStore().getSessionGen()
  const stale = () => myRestore !== restoreSeq || useAuthStore().getSessionGen() !== sessionGen
  try { hasResume.value = await resumeApi.check() } catch { hasResume.value = false }
  finally { resumeChecked.value = true }
  if (stale()) return
  // 恢复未结束的面试；本会话已有消息/正在流式时不覆盖（防截断恢复盖掉完整流）
  if (messages.value.length || streaming.value) return
  try {
    const list = await interviewApi.history()
    if (stale() || messages.value.length || streaming.value) return // 恢复期间已开始新面试/切账号，旧恢复不覆盖
    const cur = (list || []).find((h: any) => h.status === 'INTERVIEWING' && (h.messageCount ?? 0) > 0)
    if (cur) {
      const d = await interviewApi.historyDetail(cur.chatId ?? cur.id)
      if (stale() || messages.value.length || streaming.value) return
      const msgs = d?.messages || []
      if (msgs.length) {
        messages.value = msgs.map((m: any) => ({ role: m.role === 'user' ? 'user' : 'ai', text: m.content || m.text || '' }))
        started.value = true; interviewStore.started = true
        ElMessage.success('已恢复未结束的面试，可继续作答')
      }
    }
  } catch { /* 无未结束场次 */ }
})
</script>

<style scoped>
.chat-box { min-height: 320px; max-height: 520px; overflow-y: auto; padding: 4px 2px; }
.msg { margin-bottom: 16px; max-width: 88%; }
.msg.user { margin-left: auto; }
.msg-role { font-size: 12px; color: var(--lj-text-muted); margin: 0 0 4px; }
.msg.user .msg-role { text-align: right; }
.msg-text { margin: 0; background: var(--lj-surface-muted); border-radius: 14px; padding: 11px 15px; line-height: 1.65; }
.msg.user .msg-text { background: var(--lj-accent); color: #fff; }
.voice-bar { margin-top: 18px; border-top: 1px solid var(--lj-border); padding-top: 16px; }
.voice-actions { display: flex; align-items: center; gap: 11px; margin-top: 13px; flex-wrap: wrap; }
.mic-btn {
  width: 54px; height: 54px; border-radius: 50%; border: none; cursor: pointer;
  background: var(--lj-accent); color: #fff; flex-shrink: 0;
  display: inline-flex; align-items: center; justify-content: center;
  box-shadow: 0 8px 20px rgb(20 20 20 / 0.2);
  transition: background 120ms;
}
.mic-btn:hover:not(:disabled) { background: var(--lj-accent-hover); }
.mic-btn:disabled { background: var(--lj-accent-soft); color: #a39d94; box-shadow: none; cursor: not-allowed; }
.mic-btn.recording { background: var(--wp-red); animation: mic-pulse 1.2s infinite; }
@keyframes mic-pulse {
  0% { box-shadow: 0 0 0 0 rgb(229 72 77 / 0.35); }
  70% { box-shadow: 0 0 0 15px rgb(229 72 77 / 0); }
  100% { box-shadow: 0 0 0 0 rgb(229 72 77 / 0); }
}
.mic-hint { font-size: 13px; color: var(--lj-text-muted); }
.question { border-bottom: 1px solid var(--lj-border); padding: 10px 0; }
.question:last-child { border-bottom: none; }
.error-text { color: var(--lj-danger); }
</style>

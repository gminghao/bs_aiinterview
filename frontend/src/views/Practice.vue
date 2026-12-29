<template>
  <div class="page">
    <div class="page-head"><h1>练习</h1><p>按你的简历出题，逐题练，错题自己选进错题本</p></div>

    <el-skeleton v-if="loading" :rows="4" animated />

    <div v-else-if="!pool" class="card">
      <EmptyState title="还没有练习题库" desc="根据当前简历生成一套题，生成后逐题练习。" action-label="根据简历生成题库" @action="onGenerate" />
      <p v-if="generating" class="muted" style="text-align: center">正在生成题库，约需 1 分钟…</p>
    </div>

    <div v-else-if="!pool.questions?.length" class="card"><EmptyState title="题库为空" desc="重新生成一套题再练习。" action-label="重新生成" @action="onGenerate" /></div>
    <template v-else>
      <div class="card summary-card">
        <div class="row-between" style="flex-wrap: wrap">
          <div>
            <h2>题库共 {{ pool.totalCount }} 题</h2>
            <p class="muted">已练 {{ pool.practiced }} · 答对 {{ pool.correctCount }} · 答错 {{ pool.wrongCount }}<span v-if="pool.generatedAt"> · 生成于 {{ pool.generatedAt }}</span></p>
          </div>
          <el-button :loading="generating" :disabled="pendingQids.size > 0" @click="onGenerate">重新生成</el-button>
        </div>
        <div class="progress-track"><div class="progress-fill" :style="{ width: progressPct + '%' }" /></div>
      </div>

      <div class="practice-grid">
        <div class="card question-card">
          <div class="row-between">
            <span class="muted">第 {{ currentIndex + 1 }} / {{ pool.questions.length }} 题</span>
            <span>
              <el-tag v-if="current.category" size="small">{{ current.category }}</el-tag>
              <el-tag v-if="current.level" size="small" type="warning" style="margin-left: 6px">{{ current.level }}</el-tag>
            </span>
          </div>
          <p class="question-content">{{ current.content }}</p>
          <p v-if="current.keywords" class="muted">{{ current.keywords }}</p>

          <el-input
            v-model="answer"
            type="textarea"
            :rows="6"
            placeholder="写下你的回答…（Ctrl+Enter 提交）"
            class="mt-3"
            @keydown.ctrl.enter="onSubmit"
          />

          <div v-if="result" class="verdict" :class="result.correct ? 'ok' : 'bad'">
            <b>{{ result.correct ? '回答正确' : '回答错误' }}</b>
            <span>命中要点 {{ result.hitCount }}/{{ result.totalPoints }}</span>
            <span v-if="result.missedPoints?.length" class="muted">缺失：{{ result.missedPoints.join('；') }}</span>
          </div>

          <div v-if="analysis" class="analysis-box">
            <h3>AI 助手分析</h3>
            <p class="pre-wrap">{{ analysis.analysis }}</p>
            <template v-if="analysis.suggestedAnswer">
              <h3>参考答法</h3>
              <p class="pre-wrap">{{ analysis.suggestedAnswer }}</p>
            </template>
          </div>

          <div class="actions">
            <el-button :disabled="currentIndex === 0" @click="go(currentIndex - 1)">上一题</el-button>
            <el-button type="primary" :loading="submitting" @click="onSubmit">{{ result ? '重新提交' : '提交判题' }}</el-button>
            <el-button v-if="result" :loading="loadingAnalysis" @click="onAnalysis">AI 助手分析缺陷</el-button>
            <el-button v-if="result && !inMistakeBook" :loading="addingMistake" @click="onToMistakeBook">加入错题本</el-button>
            <el-tag v-if="result && inMistakeBook" type="success">已在错题本</el-tag>
            <el-button :disabled="currentIndex >= pool.questions.length - 1" @click="go(currentIndex + 1)">下一题</el-button>
          </div>
        </div>

        <div class="card list-card">
          <h2>题目列表</h2>
          <button
            v-for="(q, i) in pool.questions"
            :key="q.id"
            type="button"
            class="q-item"
            :class="{ active: i === currentIndex }"
            @click="go(i)"
          >
            <span class="q-seq">{{ q.seq }}</span>
            <span class="q-text">{{ q.content }}</span>
            <el-tag v-if="pendingQids.has(q.id)" size="small" type="info">判题中…</el-tag>
            <el-tag v-else-if="q.lastResult" size="small" :type="q.lastResult.correct ? 'success' : 'danger'">
              {{ q.lastResult.correct ? '答对' : '答错' }}
            </el-tag>
          </button>
          <el-button text @click="$router.push('/mistakes')">查看错题本 →</el-button>
        </div>
      </div>
    </template>

    <el-alert v-if="error" type="error" :title="error" class="mt-4" show-icon />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { practiceApi } from '@/api/practice'
import type { PracticeAnalysis, PracticeJudgeResult, PracticePool } from '@/types/backend'

const pool = ref<PracticePool | null>(null)
const loading = ref(true)
const generating = ref(false)
const pendingQids = ref<Set<number>>(new Set())
const submitting = computed(() => !!current.value && pendingQids.value.has(current.value.id))
const loadingAnalysis = ref(false)
const addingMistake = ref(false)
const error = ref('')
const currentIndex = ref(0)
const answer = ref('')
const result = ref<PracticeJudgeResult | null>(null)
const analysis = ref<PracticeAnalysis | null>(null)
const inMistakeBook = ref(false)

const current = computed(() => pool.value!.questions[currentIndex.value] ?? pool.value!.questions[0])
let reqSeq = 0
let refreshSeq = 0 // 判题后刷新序号：旧刷新响应不覆盖新状态
const drafts = ref<Record<number, string>>({})
const progressPct = computed(() =>
  pool.value && pool.value.totalCount ? Math.round((pool.value.practiced / pool.value.totalCount) * 100) : 0
)

async function load() {
  const mySeq = ++refreshSeq
  loading.value = true
  try {
    const fresh = await practiceApi.current()
    if (mySeq !== refreshSeq) return
    pool.value = fresh
    if (pool.value) {
      const firstUnpracticed = (pool.value.questions ?? []).findIndex((q) => !q.lastResult)
      currentIndex.value = firstUnpracticed >= 0 ? firstUnpracticed : 0
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : '加载失败'
  } finally {
    loading.value = false
  }
}

async function onGenerate() {
  if (pendingQids.value.size > 0) return ElMessage.warning('有题目判题中，判题完成后再重新生成')
  generating.value = true
  error.value = ''
  try {
    pool.value = await practiceApi.generate(12)
    reqSeq++; drafts.value = {}
    currentIndex.value = 0
    resetQuestion()
    ElMessage.success('题库已生成')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '生成失败')
  } finally {
    generating.value = false
  }
}

function resetQuestion() {
  answer.value = ''
  result.value = null
  analysis.value = null
  inMistakeBook.value = false
}

function go(i: number) {
  if (current.value) drafts.value[current.value.id] = answer.value
  if (current.value && pendingQids.value.has(current.value.id))
    ElMessage.info('本题判题中，结果出来会落回本题并提示你，可先看其他题')
  currentIndex.value = i
  resetQuestion()
  answer.value = drafts.value[current.value.id] || ''
  const last = current.value.lastResult
  if (last) {
    inMistakeBook.value = !!last.inMistakeBook
    result.value = { attemptId: last.attemptId, correct: last.correct, hitCount: last.hitCount, totalPoints: last.totalPoints, missedPoints: last.missedPoints || [] }
  }
}

async function onSubmit() {
  if (!answer.value.trim()) return ElMessage.warning('先写下你的回答')
  const qid = current.value.id
  const qseq = current.value.seq
  if (pendingQids.value.has(qid)) return ElMessage.warning('本题判题中，请稍等')
  pendingQids.value = new Set(pendingQids.value).add(qid)
  try {
    const r = await practiceApi.attempt(qid, answer.value.trim())
    if (current.value.id === qid) { result.value = r; analysis.value = null }
    else ElMessage.success(`第 ${qseq} 题判题完成：${r.correct ? '回答正确' : '回答错误'}，切回该题可看结果`)
    // 无条件刷新汇总/列表标签；刷新后按当前题目 id 重定位（不按旧下标，防题序变化串题），
    // 并从 fresh 回填当前题结果/inMistakeBook；序号守卫防旧刷新覆盖新状态
    const myRefresh = ++refreshSeq
    const fresh = await practiceApi.current()
    if (myRefresh !== refreshSeq) return
    if (fresh) {
      const curId = current.value?.id
      pool.value = fresh
      const idx = (fresh.questions ?? []).findIndex((q) => q.id === curId)
      currentIndex.value = idx >= 0 ? idx : Math.min(currentIndex.value, (fresh.questions ?? []).length - 1)
      // 刷新期间可能已切回原题：以 fresh 为准回填显示
      const cur = fresh.questions[currentIndex.value]
      if (cur?.id === qid) {
        result.value = r
        inMistakeBook.value = !!cur.lastResult?.inMistakeBook
      } else if (cur?.lastResult && result.value?.attemptId !== cur.lastResult.attemptId) {
        inMistakeBook.value = !!cur.lastResult.inMistakeBook
      }
    }
  } catch (e) {
    ElMessage.error(`第 ${qseq} 题判题失败：${e instanceof Error ? e.message : '请重试'}`)
  } finally {
    const s = new Set(pendingQids.value); s.delete(qid); pendingQids.value = s
  }
}

async function onAnalysis() {
  if (!result.value) return
  const attemptId = result.value.attemptId
  loadingAnalysis.value = true
  try {
    const a = await practiceApi.analysis(attemptId)
    if (result.value?.attemptId !== attemptId) { ElMessage.info('AI 分析已完成，切回该题查看'); return }
    analysis.value = a
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '分析加载失败')
  } finally {
    loadingAnalysis.value = false
  }
}

async function onToMistakeBook() {
  if (!result.value) return
  addingMistake.value = true
  try {
    const attemptId = result.value.attemptId
    const r = await practiceApi.toMistakeBook(attemptId)
    if (result.value?.attemptId === attemptId) inMistakeBook.value = true
    ElMessage.success(r.alreadyExists ? '这题已在错题本里' : '已加入错题本')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加入失败')
  } finally {
    addingMistake.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.summary-card { margin-bottom: 16px; }
.progress-track { height: 8px; background: var(--lj-surface-muted); border-radius: 999px; margin-top: 12px; overflow: hidden; }
.progress-fill { height: 100%; background: var(--wp-green); border-radius: 999px; transition: width .3s; }
.practice-grid { display: grid; grid-template-columns: 1.7fr 1fr; gap: 16px; align-items: start; }
.question-content { font-size: 17px; font-weight: 600; line-height: 1.7; margin: 14px 0 6px; }
.verdict { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-top: 14px; padding: 12px 14px; border-radius: var(--lj-radius); font-size: 14px; }
.verdict.ok { background: var(--wp-green-bg); color: var(--wp-green-text); }
.verdict.bad { background: var(--wp-red-bg); color: var(--wp-red-text); }
.analysis-box { margin-top: 14px; background: var(--lj-surface-muted); border-radius: var(--lj-radius); padding: 14px 16px; }
.analysis-box h3 { margin: 0 0 6px; font-size: 14px; }
.analysis-box p { margin: 0 0 10px; font-size: 14px; }
.actions { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-top: 16px; }
.q-item { display: flex; gap: 10px; align-items: center; width: 100%; text-align: left; background: none; border: none; border-bottom: 1px solid var(--lj-border); padding: 10px 6px; cursor: pointer; font: inherit; color: var(--lj-text); }
.q-item.active { background: var(--lj-surface-muted); border-radius: 8px; }
.q-seq { flex-shrink: 0; width: 24px; height: 24px; border-radius: 50%; background: var(--lj-accent-soft); display: inline-flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 700; }
.q-text { flex: 1; font-size: 13px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
@media (max-width: 900px) { .practice-grid { grid-template-columns: 1fr; } }
</style>

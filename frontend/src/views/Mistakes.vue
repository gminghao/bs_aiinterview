<template>
  <div class="page">
    <div class="sub-nav"><button type="button" class="" @click="$router.push('/topics')">技术点</button><button type="button" class="" @click="$router.push('/topics/stats')">统计</button><button type="button" class="active" @click="$router.push('/mistakes')">错题本</button><button type="button" @click="$router.push('/history')">面试记录</button></div>
    <div class="page-head"><h1>错题本</h1><p>答错的题，补上答案</p></div>
    <StatusBar page="review" />
    <div class="card">
      <h2>手动添加错题</h2>
      <div style="display: flex; gap: 8px" class="mt-3">
        <el-input v-model="addInput" placeholder="例如：RAG 切分 overlap 为什么是 100？" @keyup.enter="onAdd" />
        <el-button type="primary" :loading="adding" @click="onAdd">添加</el-button>
      </div>
      <el-divider />
      <el-skeleton v-if="loading && !page" :rows="3" animated />
      <div v-else-if="page?.records?.length">
        <el-table :data="page.records" style="width: 100%">
          <el-table-column label="题目" min-width="260">
            <template #default="{ row }">
              <div>{{ row.questionContent }}</div>
              <el-tag v-if="row.source === 'PRACTICE'" size="small" type="warning" class="mt-2">练习</el-tag>
              <div v-if="missedText(row)" class="muted">缺失要点：{{ missedText(row) }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="userAnswer" label="我的答案" min-width="200">
            <template #default="{ row }">{{ row.userAnswer || '（未作答）' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="220">
            <template #default="{ row }">
              <el-button size="small" @click="openAnswer(row)">补答案</el-button>
              <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination
          class="mt-4" layout="prev, pager, next, total"
          :total="page.total" :current-page="page.current" :page-size="page.size"
          @current-change="load" />
      </div>
      <EmptyState v-else title="错题本还是空的" desc="面试时点题目旁的“加入错题本”，或在这里复习已记录的错题。" action-label="去面试" @action="$router.push('/interview')" />
    </div>

    <el-dialog v-model="dialogVisible" title="补上你的答案" width="min(560px, 92vw)" append-to-body>
      <p class="muted">{{ current?.questionContent }}</p>
      <el-input v-model="answerInput" type="textarea" :rows="5" placeholder="写下你的答案…" class="mt-3" />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSaveAnswer">保存答案</el-button>
      </template>
    </el-dialog>
    <el-alert v-if="error" type="error" :title="error" class="mt-4" show-icon />
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusBar from '@/components/StatusBar.vue'
import EmptyState from '@/components/EmptyState.vue'
import { mistakesApi } from '@/api/mistakes'
import type { MistakeBook, PageData } from '@/types/backend'

const page = ref<PageData<MistakeBook> | null>(null)
const error = ref('')
const dialogVisible = ref(false)
const current = ref<MistakeBook | null>(null)
const answerInput = ref('')
const saving = ref(false)
const addInput = ref('')
const adding = ref(false)
const loading = ref(true)

function missedText(row: MistakeBook) {
  if (!row.missedPoints) return ''
  try { return (JSON.parse(row.missedPoints) as string[]).join('；') } catch { return row.missedPoints }
}
async function load(pageNum = 1) {
  loading.value = true
  try { page.value = await mistakesApi.list(pageNum, 10) }
  catch (e) { error.value = e instanceof Error ? e.message : '加载失败' }
  finally { loading.value = false }
}
async function onAdd() {
  if (!addInput.value.trim()) return ElMessage.warning('请先输入题目')
  adding.value = true
  try {
    await mistakesApi.add(addInput.value.trim())
    ElMessage.success('已添加错题')
    addInput.value = ''
    await load(1)
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '添加失败') }
  finally { adding.value = false }
}
function openAnswer(row: MistakeBook) {
  current.value = row
  answerInput.value = row.userAnswer ?? ''
  dialogVisible.value = true
}
async function onSaveAnswer() {
  if (!current.value) return
  // MistakeBookDto 要求 userId 必填；前端从登录返回的 id 取不到时用当前错题的 userId。
  // TODO 待核实：userAnswer 未标注注解，疑似按请求参数绑定；当前实现 body+query 双通道。
  saving.value = true
  try {
    await mistakesApi.addAnswer(
      { mistakeBookId: current.value.id, userId: current.value.userId, questionContent: current.value.questionContent },
      answerInput.value
    )
    ElMessage.success('答案已保存')
    dialogVisible.value = false
    await load(page.value?.current ?? 1)
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '保存失败') }
  finally { saving.value = false }
}
async function onDelete(row: MistakeBook) {
  try {
    await ElMessageBox.confirm('确定删除这条错题吗？', '删除错题', { type: 'warning' })
    await mistakesApi.delete({ mistakeBookId: row.id, userId: row.userId, questionContent: row.questionContent })
    ElMessage.success('已删除')
    await load(page.value?.current ?? 1)
  } catch { /* 取消时不处理 */ }
}
onMounted(() => load(1))
</script>

<style scoped>
.sub-nav { display: inline-flex; gap: 4px; background: var(--lj-surface-muted); padding: 4px; border-radius: 12px; margin-bottom: 18px; }
.sub-nav button { border: none; background: none; cursor: pointer; font: inherit; padding: 7px 18px; border-radius: 9px; font-size: 14px; color: var(--lj-text-secondary); }
.sub-nav button.active { background: var(--lj-surface); color: var(--lj-text); font-weight: 600; box-shadow: 0 1px 4px rgb(26 26 26 / 0.07); }
</style>

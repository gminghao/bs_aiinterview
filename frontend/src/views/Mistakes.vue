<template>
  <div class="page">
    <div class="page-head"><h1>错题本</h1><p>面试中答错或答得不好的题目，复习时补上你的答案。</p></div>
    <StepProgress :steps="['简历导入', '面试准备', '模拟面试', '复盘与错题']" :current="3" class="mb-4" />
    <div class="card">
      <div v-if="page?.records?.length">
        <el-table :data="page.records" style="width: 100%">
          <el-table-column prop="questionContent" label="题目" min-width="260" />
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

    <el-dialog v-model="dialogVisible" title="补上你的答案" width="560px">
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
import StepProgress from '@/components/StepProgress.vue'
import EmptyState from '@/components/EmptyState.vue'
import { mistakesApi } from '@/api/mistakes'
import type { MistakeBook, PageData } from '@/types/backend'

const page = ref<PageData<MistakeBook> | null>(null)
const error = ref('')
const dialogVisible = ref(false)
const current = ref<MistakeBook | null>(null)
const answerInput = ref('')
const saving = ref(false)

async function load(pageNum = 1) {
  try { page.value = await mistakesApi.list(pageNum, 10) }
  catch (e) { error.value = e instanceof Error ? e.message : '加载失败' }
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

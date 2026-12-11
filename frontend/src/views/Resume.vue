<template>
  <div class="page">
    <div class="page-head"><h1>简历</h1><p>上传 PDF 或 Markdown 简历，AI 会解析出专业知识、项目与实习经历，用于生成面试题。</p></div>
    <StepProgress :steps="['简历导入', '面试准备', '模拟面试', '复盘与错题']" :current="0" class="mb-4" />
    <div class="card">
      <h2>上传简历</h2>
      <el-alert type="info" :closable="false" class="mb-4">上传后会触发简历解析（AI 提取结构化信息）。同一用户短时间内限流 5 次/秒，请勿重复提交。</el-alert>
      <el-upload :auto-upload="false" :on-change="onFileChange" :file-list="fileList" accept=".pdf,.md,.markdown" :limit="1">
        <el-button type="primary">选择文件（PDF / Markdown）</el-button>
      </el-upload>
      <el-button type="success" :loading="uploading" :disabled="!selectedFile" class="mt-3" @click="onUpload">上传并解析</el-button>
      <p v-if="hasResume !== null" class="muted mt-3">当前状态：{{ hasResume ? '已上传简历' : '尚未上传简历' }}</p>
    </div>
    <div v-if="resume" class="card">
      <h2>解析结果</h2>
      <h3>专业知识</h3><p class="pre-wrap">{{ resume.professionalKnowledge || '（未提取到）' }}</p>
      <h3>项目经验</h3><p class="pre-wrap">{{ resume.projectExperience || '（未提取到）' }}</p>
      <h3>实习经验</h3><p class="pre-wrap">{{ resume.internshipExperience || '（未提取到）' }}</p>
      <el-button type="primary" class="mt-3" @click="$router.push('/interview')">去生成题库并面试</el-button>
    </div>
    <div v-else class="card">
      <EmptyState title="还没有解析结果" desc="上传简历后，这里会显示 AI 提取的结构化信息。" action-label="选择文件上传" @action="() => {}" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, type UploadFile } from 'element-plus'
import StepProgress from '@/components/StepProgress.vue'
import EmptyState from '@/components/EmptyState.vue'
import { resumeApi } from '@/api/resume'
import type { ResumeVo } from '@/types/backend'

const fileList = ref<UploadFile[]>([])
const selectedFile = ref<File | null>(null)
const uploading = ref(false)
const resume = ref<ResumeVo | null>(null)
const hasResume = ref<boolean | null>(null)

function onFileChange(file: UploadFile) {
  selectedFile.value = (file.raw as File) ?? null
  fileList.value = [file]
}
async function onUpload() {
  if (!selectedFile.value) return
  uploading.value = true
  try {
    resume.value = await resumeApi.create(selectedFile.value)
    hasResume.value = true
    ElMessage.success('简历上传并解析成功')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    uploading.value = false
  }
}
onMounted(async () => {
  try { hasResume.value = await resumeApi.check() } catch { /* 忽略，页面仍可上传 */ }
})
</script>

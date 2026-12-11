<template>
  <div class="page">
    <div class="page-head"><h1>简历</h1><p>上传 PDF、Markdown、TXT 或图片简历，AI 会解析出专业知识、项目与实习经历，用于生成面试题。</p></div>
    <StepProgress :steps="['简历导入', '面试准备', '模拟面试', '复盘与错题']" :current="0" class="mb-4" />
    <div class="card">
      <h2>{{ resume ? '重新上传简历' : '上传简历' }}</h2>
      <el-alert type="info" :closable="false" class="mb-4">上传后会触发简历解析（AI 提取结构化信息），原文件会保存，刷新页面也能回显预览。</el-alert>
      <el-upload :auto-upload="false" :on-change="onFileChange" :file-list="fileList" accept=".pdf,.md,.markdown,.txt,.png,.jpg,.jpeg,.gif,.bmp" :limit="1">
        <el-button type="primary">选择文件（PDF / Markdown / TXT / 图片）</el-button>
      </el-upload>
      <el-button type="success" :loading="uploading" :disabled="!selectedFile" class="mt-3" @click="onUpload">上传并解析</el-button>
      <p v-if="loading" class="muted mt-3">正在加载已保存的简历…</p>
      <p v-else class="muted mt-3">当前状态：{{ resume ? '已上传简历' : '尚未上传简历' }}</p>
    </div>

    <div v-if="resume" class="resume-grid">
      <div class="card">
        <h2>简历预览</h2>
        <p class="muted file-meta">
          {{ resume.originalFilename || '简历文件' }}
          <span v-if="resume.fileSize"> · {{ formatSize(resume.fileSize) }}</span>
          <el-tag v-if="resume.parseStatus === 'SUCCESS'" type="success" size="small" class="ml-2">解析成功</el-tag>
        </p>
        <iframe v-if="previewType === 'pdf' && previewUrl" :src="previewUrl" class="preview-frame" title="简历预览" />
        <img v-else-if="previewType === 'image' && previewUrl" :src="previewUrl" class="preview-img" alt="简历预览" />
        <pre v-else-if="previewType === 'text'" class="preview-text">{{ previewText }}</pre>
        <EmptyState v-else title="原文件未保存" desc="这是旧数据，重新上传一次即可预览和下载原文件。" />
        <div class="mt-3">
          <el-button v-if="resume.hasFile" @click="onDownload">下载原文件</el-button>
          <el-button type="primary" @click="$router.push('/interview')">去生成题库并面试</el-button>
        </div>
      </div>
      <div class="card">
        <h2>解析结果</h2>
        <h3>专业知识</h3><p class="pre-wrap">{{ resume.professionalKnowledge || '（未提取到）' }}</p>
        <h3>项目经验</h3><p class="pre-wrap">{{ resume.projectExperience || '（未提取到）' }}</p>
        <h3>实习经验</h3><p class="pre-wrap">{{ resume.internshipExperience || '（未提取到）' }}</p>
      </div>
    </div>
    <div v-else-if="!loading" class="card">
      <EmptyState title="还没有解析结果" desc="上传简历后，这里会显示预览和 AI 提取的结构化信息。" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage, type UploadFile } from 'element-plus'
import StepProgress from '@/components/StepProgress.vue'
import EmptyState from '@/components/EmptyState.vue'
import { resumeApi } from '@/api/resume'
import type { ResumeVo } from '@/types/backend'

const fileList = ref<UploadFile[]>([])
const selectedFile = ref<File | null>(null)
const uploading = ref(false)
const loading = ref(true)
const resume = ref<ResumeVo | null>(null)
const previewUrl = ref('')
const previewText = ref('')

const previewType = computed(() => {
  if (!resume.value?.hasFile) return 'none'
  const t = (resume.value.fileType || '').toLowerCase()
  if (t === 'pdf') return 'pdf'
  if (['png', 'jpg', 'jpeg', 'gif', 'bmp'].includes(t)) return 'image'
  if (['md', 'markdown', 'txt'].includes(t)) return 'text'
  return 'none'
})

function formatSize(n: number) {
  return n < 1024 * 1024 ? `${(n / 1024).toFixed(0)} KB` : `${(n / 1024 / 1024).toFixed(1)} MB`
}
function onFileChange(file: UploadFile) {
  selectedFile.value = (file.raw as File) ?? null
  fileList.value = [file]
}
async function loadPreview() {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
  previewText.value = ''
  if (!resume.value?.hasFile) return
  try {
    const blob = await resumeApi.fileBlob()
    if (previewType.value === 'text') previewText.value = await blob.text()
    else previewUrl.value = URL.createObjectURL(blob)
  } catch {
    ElMessage.warning('原文件预览加载失败，可尝试重新上传')
  }
}
async function onUpload() {
  if (!selectedFile.value) return
  uploading.value = true
  try {
    resume.value = await resumeApi.create(selectedFile.value)
    await loadPreview()
    ElMessage.success('简历上传并解析成功')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    uploading.value = false
  }
}
async function onDownload() {
  const blob = await resumeApi.fileBlob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = resume.value?.originalFilename || 'resume'
  a.click()
  URL.revokeObjectURL(url)
}
onMounted(async () => {
  try {
    resume.value = await resumeApi.current()
    await loadPreview()
  } catch { /* 忽略，页面仍可上传 */ } finally {
    loading.value = false
  }
})
onBeforeUnmount(() => { if (previewUrl.value) URL.revokeObjectURL(previewUrl.value) })
</script>

<style scoped>
.resume-grid { display: grid; grid-template-columns: 1.05fr .95fr; gap: 16px; align-items: start; }
@media (max-width: 860px) { .resume-grid { grid-template-columns: 1fr; } }
.file-meta { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.preview-frame { width: 100%; height: 560px; border: 1px solid var(--lj-border, #e7e3da); border-radius: 12px; background: #fff; }
.preview-img { width: 100%; border: 1px solid var(--lj-border, #e7e3da); border-radius: 12px; }
.preview-text { white-space: pre-wrap; word-break: break-word; background: #f5f3ef; border-radius: 12px; padding: 16px; max-height: 560px; overflow: auto; font-size: 13.5px; line-height: 1.75; }
.ml-2 { margin-left: 8px; }
</style>

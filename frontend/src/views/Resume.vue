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
        <pre v-else-if="previewType === 'text'" class="preview-text" v-html="highlightedText" />
        <EmptyState v-else title="原文件未保存" desc="这是旧数据，重新上传一次即可预览和下载原文件。" />
        <div class="mt-3">
          <el-button v-if="resume.hasFile" @click="onDownload">下载原文件</el-button>
          <el-button type="primary" @click="$router.push('/interview')">去生成题库并面试</el-button>
        </div>
      </div>
      <div class="card">
        <el-tabs v-model="activeTab">
          <el-tab-pane label="优化建议" name="advice">
            <template v-if="resume.analysis?.scores">
              <div class="score-row">
                <div class="score-num">{{ resume.analysis.scores.overall }}</div>
                <div class="score-detail">
                  <div>综合建议分 · 规则完整度 {{ resume.analysis.scores.ruleScore }}
                    <template v-if="resume.analysis.scores.aiScore != null"> · AI 表达 {{ resume.analysis.scores.aiScore }}</template>
                  </div>
                  <el-progress :percentage="resume.analysis.scores.overall" :stroke-width="8" color="#D96C00" :show-text="false" />
                  <p class="muted">规则分由代码检查联系方式/教育/技能/项目/量化成果，AI 分评估表达质量，仅供参考。</p>
                </div>
              </div>
              <div v-if="resume.analysis.keywords?.length" class="kw-row">
                <el-tag v-for="k in resume.analysis.keywords" :key="k" type="warning" effect="light">{{ k }}</el-tag>
              </div>
              <div v-for="h in resume.analysis.highlights || []" :key="h.title" class="advice-card">
                <el-tag type="success" size="small">亮点</el-tag> <b>{{ h.title }}</b>
                <p>{{ h.description }}</p>
                <p v-if="h.evidence" class="evidence">依据：{{ h.evidence }}</p>
              </div>
              <div v-for="sg in resume.analysis.suggestions || []" :key="sg.title" class="advice-card">
                <el-tag type="warning" size="small">建议</el-tag> <b>{{ sg.title }}</b>
                <p>{{ sg.description }}</p>
                <p v-if="sg.action" class="evidence">改法：{{ sg.action }}</p>
                <p v-if="sg.evidence" class="evidence">依据：{{ sg.evidence }}</p>
              </div>
              <h3>常规检查</h3>
              <div v-for="c in resume.analysis.checks || []" :key="c.code" class="check-row">
                <span :class="['dot', c.status.toLowerCase()]">{{ c.status === 'GREEN' ? '✓' : c.status === 'YELLOW' ? '!' : '×' }}</span>
                <span><b>{{ c.label }}</b> · {{ c.evidence }}</span>
              </div>
            </template>
            <EmptyState v-else title="还没有动态分析" desc="重新上传一次简历，即可生成评分、优化建议和常规检查。" />
          </el-tab-pane>
          <el-tab-pane label="专业知识" name="knowledge"><p class="pre-wrap">{{ resume.professionalKnowledge || '（未提取到）' }}</p></el-tab-pane>
          <el-tab-pane label="项目经历" name="project"><p class="pre-wrap">{{ resume.projectExperience || '（未提取到）' }}</p></el-tab-pane>
          <el-tab-pane label="实习经历" name="internship"><p class="pre-wrap">{{ resume.internshipExperience || '（未提取到）' }}</p></el-tab-pane>
          <el-tab-pane label="MD 编辑" name="md">
            <el-input v-model="mdContent" type="textarea" :rows="14" placeholder="Markdown 简历内容" />
            <div class="mt-3" style="display:flex;gap:8px;flex-wrap:wrap">
              <el-button type="primary" :loading="mdSaving" @click="onSaveMd">保存并重新评分</el-button>
              <el-button :loading="rewriting" @click="onRewrite">AI 改写全文</el-button>
              <el-button @click="onExportMd">导出 MD</el-button>
            </div>
            <p class="muted mt-2">预览</p>
            <div class="md-preview" v-html="safeMarkdown(mdContent)" />
          </el-tab-pane>
        </el-tabs>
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
import { safeMarkdown } from '@/utils/safeMarkdown'
import type { ResumeVo } from '@/types/backend'

const fileList = ref<UploadFile[]>([])
const selectedFile = ref<File | null>(null)
const uploading = ref(false)
const loading = ref(true)
const resume = ref<ResumeVo | null>(null)
const previewUrl = ref('')
const previewText = ref('')
const activeTab = ref('advice')
const mdContent = ref('')
const mdSaving = ref(false)
const rewriting = ref(false)
async function loadMd() { try { mdContent.value = (await resumeApi.markdown()) || '' } catch { /* ignore */ } }
async function onSaveMd() {
  mdSaving.value = true
  try { const a = await resumeApi.saveMarkdown(mdContent.value); if (resume.value) resume.value.analysis = a; ElMessage.success('已保存，评分已更新') }
  catch (e) { ElMessage.error(e instanceof Error ? e.message : '保存失败') } finally { mdSaving.value = false }
}
async function onRewrite() {
  if (!mdContent.value.trim()) return
  rewriting.value = true
  try { mdContent.value = await resumeApi.rewrite(mdContent.value); ElMessage.success('改写完成，确认后保存') }
  catch (e) { ElMessage.error(e instanceof Error ? e.message : '改写失败') } finally { rewriting.value = false }
}
function onExportMd() {
  const blob = new Blob([mdContent.value], { type: 'text/markdown;charset=utf-8' })
  const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = '简历.md'; a.click(); URL.revokeObjectURL(a.href)
}
const highlightedText = computed(() => {
  const esc = previewText.value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  const kws = (resume.value?.analysis?.keywords || []).filter(Boolean)
    .sort((a, b) => b.length - a.length)
  let out = esc
  for (const k of kws) {
    const safe = k.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
    out = out.replace(new RegExp(safe, 'gi'), (m) => `<mark class="kw">${m}</mark>`)
  }
  return out
})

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
  void loadMd()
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
.md-preview { border:1px solid var(--lj-border); border-radius:12px; padding:14px; margin-top:8px; line-height:1.7; }
.preview-text :deep(mark.kw) { background: #fff0dc; color: #a65300; border-radius: 4px; padding: 0 3px; }
.score-row { display: flex; gap: 16px; align-items: center; background: #f5f3ef; border-radius: 12px; padding: 16px; margin-bottom: 14px; }
.score-num { font-size: 36px; font-weight: 800; }
.score-detail { flex: 1; font-size: 13.5px; }
.score-detail .muted { margin: 6px 0 0; font-size: 12px; }
.kw-row { display: flex; gap: 6px; flex-wrap: wrap; margin-bottom: 12px; }
.advice-card { border: 1px solid #f0eee9; border-radius: 12px; padding: 12px 14px; margin-bottom: 10px; }
.advice-card p { margin: 6px 0 0; font-size: 13px; color: #4a4741; line-height: 1.7; }
.advice-card .evidence { color: #a39d94; font-size: 12px; }
.check-row { display: flex; gap: 9px; align-items: flex-start; padding: 8px 2px; border-bottom: 1px solid #f5f3ef; font-size: 13px; }
.check-row .dot { flex: none; width: 18px; height: 18px; border-radius: 50%; font-size: 11px; display: flex; align-items: center; justify-content: center; }
.dot.green { background: #e8f7ef; color: #167a4a; }
.dot.yellow { background: #fff0dc; color: #a65300; }
.dot.red { background: #fdebec; color: #b4232a; }
</style>

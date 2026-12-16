<template>
  <div class="page">
    <div class="page-head"><h1>简历</h1><p>点卡片切换，面试用当前这份</p></div>
    <StatusBar page="resume" />
    <div v-if="resumeList.length" class="resume-cards">
      <div v-for="r in resumeList" :key="r.id" class="card resume-card" :class="{ current: r.isCurrent }" @click="onActivate(r)">
        <span v-if="r.isCurrent" class="cur-badge">当前</span>
        <b>{{ r.title || r.originalFilename }}</b>
        <p class="muted">{{ r.originalFilename }}</p>
        <p v-if="r.score != null">综合 <b class="card-score">{{ r.score }}</b> 分</p>
        <p v-else class="muted">暂无评分</p>
        <div class="card-actions" @click.stop>
          <el-button v-if="!r.isCurrent" size="small" type="primary" @click="onActivate(r)">设为当前</el-button>
          <el-button size="small" @click="onRename(r)">重命名</el-button>
          <el-button size="small" type="danger" plain @click="onDelete(r)">删除</el-button>
        </div>
      </div>
    </div>
    <div class="upload-block">
      <el-upload :auto-upload="false" :on-change="onFileChange" :file-list="fileList" accept=".pdf,.md,.markdown,.txt,.png,.jpg,.jpeg,.gif,.bmp" :limit="1" :show-file-list="false">
        <div class="upload-inner"><b>+ 上传新简历</b> <span class="muted">PDF / MD / TXT / 图片</span></div>
      </el-upload>
      <div v-if="selectedFile" class="upload-actions">
        <span class="muted">{{ selectedFile.name }}</span>
        <el-button type="primary" :loading="uploading" @click="onUpload">上传并解析</el-button>
      </div>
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
import StatusBar from '@/components/StatusBar.vue'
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
const resumeList = ref<any[]>([])
async function loadList() { try { resumeList.value = await resumeApi.list() } catch { resumeList.value = [] } }
async function reloadCurrent() { resume.value = await resumeApi.current(); await loadPreview(); await loadMd(); await loadList(); await loadList() }
async function onActivate(r: any) { if (r.isCurrent) return; await resumeApi.activate(r.id); await reloadCurrent(); ElMessage.success('已切换当前简历') }
async function onDelete(r: any) { try { await resumeApi.remove(r.id); await reloadCurrent(); ElMessage.success('已删除') } catch (e) { ElMessage.error(e instanceof Error ? e.message : '删除失败') } }
async function onRename(r: any) { const t = window.prompt('简历名称', r.title || ''); if (!t) return; await resumeApi.rename(r.id, t); await loadList() }
const mdSaving = ref(false)
const rewriting = ref(false)
async function loadMd() { try { mdContent.value = (await resumeApi.markdown()) || '' } catch { /* ignore */ } }
async function onSaveMd() {
  mdSaving.value = true
  try { const a = await resumeApi.saveMarkdown(mdContent.value); if (a && resume.value) resume.value.analysis = a; await reloadCurrent(); ElMessage.success('已保存，评分已更新') }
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
    await loadPreview(); await loadMd(); await loadList()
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
  void loadMd(); void loadList()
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
.resume-cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:12px;margin-bottom:16px}
.resume-card{cursor:pointer;position:relative}.resume-card.current{border:2px solid #141414}
.cur-badge{position:absolute;top:10px;right:10px;background:#141414;color:#fff;font-size:11px;border-radius:999px;padding:2px 8px}
.card-score{font-size:20px}.card-actions{display:flex;gap:6px;flex-wrap:wrap;margin-top:8px}
@media(max-width:640px){.resume-cards{grid-template-columns:1fr 1fr}}
.upload-block{background:#F5F3EF;border:1.5px dashed #C9C2B4;border-radius:14px;padding:18px;text-align:center;margin-bottom:16px}
.upload-inner{cursor:pointer;font-size:15px}.upload-actions{display:flex;gap:10px;justify-content:center;align-items:center;margin-top:12px;flex-wrap:wrap}
</style>

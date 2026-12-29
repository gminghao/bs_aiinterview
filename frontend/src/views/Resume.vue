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
          <el-button size="small" type="danger" plain :loading="deletingId === r.id" :disabled="deletingId != null" @click="onDelete(r)">删除</el-button>
        </div>
      </div>
    </div>
    <div class="upload-block">
      <el-upload ref="uploadRef" :auto-upload="false" :on-change="onFileChange" :on-exceed="onFileExceed" :file-list="fileList" accept=".pdf,.md,.markdown,.txt,.png,.jpg,.jpeg,.gif,.bmp" :limit="1" :show-file-list="false">
        <div class="upload-inner"><b>+ 上传新简历</b> <span class="muted">PDF / MD / TXT / 图片</span></div>
      </el-upload>
      <div v-if="selectedFile" class="pending-file">
        <span class="pending-name" :title="selectedFile.name">{{ selectedFile.name }}</span>
        <span class="muted pending-size">{{ formatSize(selectedFile.size) }}</span>
        <button type="button" class="pending-remove" :disabled="uploading" title="移除这个文件，重新选择" @click="clearSelectedFile">移除</button>
      </div>
      <div v-if="selectedFile" class="upload-actions">
        <el-button :disabled="uploading" @click="clearSelectedFile">选错了，清空重选</el-button>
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
        <div class="preview-switch">
          <el-radio-group v-model="previewMode" size="small">
            <el-radio-button value="template">模板预览</el-radio-button>
            <el-radio-button value="original">原文件</el-radio-button>
          </el-radio-group>
        </div>
        <ResumeTemplatePreview v-if="previewMode === 'template'" :resume="resume" :markdown="previewMarkdown" />
        <template v-else>
          <iframe v-if="previewType === 'pdf' && previewUrl" :src="previewUrl" class="preview-frame" title="简历预览" />
          <img v-else-if="previewType === 'image' && previewUrl" :src="previewUrl" class="preview-img" alt="简历预览" />
          <div v-else-if="previewType === 'markdown' && previewMarkdown" class="preview-md" v-html="safeMarkdown(previewMarkdown)" />
          <pre v-else-if="previewType === 'text'" class="preview-text" v-html="highlightedText" />
          <EmptyState v-else title="原文件未保存" desc="这是旧数据，重新上传一次即可预览和下载原文件。" />
        </template>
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
              <div v-for="(c, i) in validChecks" :key="c.code || i" class="check-row">
                <span :class="['dot', (c.status || '').toLowerCase()]">{{ c.status === 'GREEN' ? '✓' : c.status === 'YELLOW' ? '!' : '×' }}</span>
                <span><b>{{ c.label }}</b> · {{ c.evidence }}</span>
              </div>
            </template>
            <EmptyState v-else title="还没有动态分析" desc="重新上传一次简历，即可生成评分、优化建议和常规检查。" />
          </el-tab-pane>
          <el-tab-pane label="专业知识" name="knowledge"><ResumeSkills :text="resume.professionalKnowledge" :keywords="resume.analysis?.keywords" /></el-tab-pane>
          <el-tab-pane label="项目经历" name="project"><ResumeProjects :text="resume.projectExperience" :keywords="resume.analysis?.keywords" /></el-tab-pane>
          <el-tab-pane label="实习经历" name="internship"><ResumeInternships :text="resume.internshipExperience" :keywords="resume.analysis?.keywords" /></el-tab-pane>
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
import { ElMessage, ElMessageBox, type UploadFile, type UploadInstance, type UploadRawFile } from 'element-plus'
import StatusBar from '@/components/StatusBar.vue'
import EmptyState from '@/components/EmptyState.vue'
import ResumeTemplatePreview from '@/components/resume/ResumeTemplatePreview.vue'
import ResumeSkills from '@/components/resume/ResumeSkills.vue'
import ResumeProjects from '@/components/resume/ResumeProjects.vue'
import ResumeInternships from '@/components/resume/ResumeInternships.vue'
import { resumeApi } from '@/api/resume'
import { safeMarkdown } from '@/utils/safeMarkdown'
import type { ResumeVo } from '@/types/backend'

const uploadRef = ref<UploadInstance>()
const fileList = ref<UploadFile[]>([])
const selectedFile = ref<File | null>(null)
const deletingId = ref<number | null>(null)
const uploading = ref(false)
const loading = ref(true)
const resume = ref<ResumeVo | null>(null)
const previewUrl = ref('')
const previewText = ref('')
const activeTab = ref('advice')
const previewMode = ref<'template' | 'original'>('template')
const mdContent = ref('')
const mdResumeId = ref<number | null>(null)
const mdLoadedFor = ref<number | null>(null)
const mdSaved = ref('')
const mdDirty = computed(() => mdLoadedFor.value != null && mdContent.value !== mdSaved.value)
const resumeList = ref<any[]>([])
// 竞态守卫序号：旧响应（列表/重载/MD/预览/改写）不得覆盖新状态
let listSeq = 0, reloadSeq = 0, mdSeq = 0, previewSeq = 0, rewriteSeq = 0, opSeq = 0
async function loadList() {
  const my = ++listSeq
  try { const rows = await resumeApi.list(); if (my === listSeq) resumeList.value = rows }
  catch { if (my === listSeq) resumeList.value = [] }
}
function currentResumeId() { return resumeList.value.find((r: any) => r.isCurrent)?.id ?? resume.value?.id ?? null }
async function reloadCurrent() {
  const my = ++reloadSeq
  await loadList(); if (my !== reloadSeq) return
  const cur = await resumeApi.current(); if (my !== reloadSeq) return
  resume.value = cur
  await loadPreview(); if (my !== reloadSeq) return
  await loadMd()
}
/** 未保存守卫：有未保存 MD 时先确认，取消返回 false。 */
async function confirmDiscardIfDirty(action: string) {
  if (!mdDirty.value) return true
  try {
    await ElMessageBox.confirm(`MD 编辑有未保存内容，${action}会丢失，确定继续吗？`, '未保存', { confirmButtonText: '继续', cancelButtonText: '取消', type: 'warning' })
    return true
  } catch { return false }
}
async function onActivate(r: any) {
  if (r.isCurrent) return
  if (!(await confirmDiscardIfDirty('切换简历'))) return
  const my = ++opSeq
  try {
    await resumeApi.activate(r.id)
  } catch (e) {
    // 激活失败恢复：不清 MD、不动当前简历，只同步列表徽标并报错
    ElMessage.error(e instanceof Error ? e.message : '切换失败，仍为原当前简历')
    await loadList()
    return
  }
  if (my !== opSeq) return
  mdContent.value = ''; mdSaved.value = ''; mdLoadedFor.value = null // 激活成功后再清旧内容防串份
  await reloadCurrent(); ElMessage.success('已切换当前简历')
}
async function onDelete(r: any) {
  const name = r.title || r.originalFilename || '这份简历'
  const others = resumeList.value.length - 1
  const tip = r.isCurrent && others > 0
    ? '这是当前简历，删除后会自动切换到最近一份。'
    : others === 0
      ? '这是最后一份简历，删除后将没有简历，可以重新上传。'
      : '删除后不可恢复。'
  try {
    await ElMessageBox.confirm(`确定删除「${name}」吗？${tip}`, '删除简历', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  if (r.isCurrent && !(await confirmDiscardIfDirty('删除当前简历'))) return
  deletingId.value = r.id
  const my = ++opSeq
  try {
    await resumeApi.remove(r.id)
    if (my !== opSeq) return
    if (r.isCurrent) { mdContent.value = ''; mdSaved.value = ''; mdLoadedFor.value = null }
    await reloadCurrent()
    ElMessage.success(resumeList.value.length ? '已删除' : '已删除，可重新上传简历')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  } finally { deletingId.value = null }
}
async function onRename(r: any) { const t = window.prompt('简历名称', r.title || ''); if (!t) return; try { await resumeApi.rename(r.id, t); await loadList() } catch (e) { ElMessage.error(e instanceof Error ? e.message : '重命名失败') } }
const mdSaving = ref(false)
const rewriting = ref(false)
async function loadMd() {
  const my = ++mdSeq
  if (!resumeList.value.length) await loadList() // 先有列表再定当前 id，防 mdLoadedFor 为空/旧 id
  if (my !== mdSeq) return
  const forId = currentResumeId()
  if (forId !== mdLoadedFor.value) { mdContent.value = ''; mdSaved.value = ''; mdLoadedFor.value = null }
  try {
    const md = (await resumeApi.markdown()) || ''
    if (my !== mdSeq || currentResumeId() !== forId) return // 期间已切换/新加载，旧响应丢弃
    mdContent.value = md; mdSaved.value = md; mdLoadedFor.value = forId; mdResumeId.value = forId
  } catch { if (my === mdSeq) ElMessage.warning('简历内容加载失败，已清空编辑区避免串份，请刷新重试') }
}
async function onSaveMd() {
  if (mdSaving.value) return
  const forId = mdLoadedFor.value
  if (forId == null || forId !== currentResumeId()) { ElMessage.warning('内容与当前简历不一致，请刷新后再保存'); return }
  const snapshot = mdContent.value
  mdSaving.value = true
  try {
    const a = await resumeApi.saveMarkdown(snapshot, forId)
    if (mdLoadedFor.value !== forId || currentResumeId() !== forId) { ElMessage.info('已保存到原简历，当前简历已切换'); return }
    mdSaved.value = snapshot // 保存期间的新编辑仍算未保存，不被误标已保存
    if (a && resume.value) resume.value.analysis = a
    if (mdContent.value === snapshot) await reloadCurrent(); else await loadList()
    ElMessage.success('已保存，评分已更新')
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '保存失败') } finally { mdSaving.value = false }
}
async function onRewrite() {
  if (!mdContent.value.trim() || rewriting.value) return
  const forId = mdLoadedFor.value
  const snapshot = mdContent.value
  const my = ++rewriteSeq
  rewriting.value = true
  try {
    const out = await resumeApi.rewrite(snapshot)
    if (my !== rewriteSeq || mdLoadedFor.value !== forId || currentResumeId() !== forId) {
      ElMessage.info('改写已完成，但当前简历已切换，未覆盖编辑区'); return
    }
    if (mdContent.value !== snapshot) { ElMessage.warning('改写期间内容已修改，未覆盖你的新编辑'); return }
    mdContent.value = out; ElMessage.success('改写完成，确认后保存')
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '改写失败') } finally { rewriting.value = false }
}
function onExportMd() {
  const blob = new Blob([mdContent.value], { type: 'text/markdown;charset=utf-8' })
  const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = '简历.md'; a.click(); URL.revokeObjectURL(a.href)
}
// 防御：旧数据 checks 可能是空对象，过滤掉无 status 的条目，避免渲染崩溃带走整个建议区
const validChecks = computed(() => (resume.value?.analysis?.checks || []).filter((c: any) => c && c.status && c.label))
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

// MD 预览内容：优先原文件文本（保留上传时的完整排版），无原文件时用已保存的 markdown_content
const previewMarkdown = computed(() => previewText.value || mdSaved.value || '')

const previewType = computed(() => {
  const t = (resume.value?.fileType || resume.value?.originalFilename?.split('.').pop() || '').toLowerCase()
  if (!resume.value?.hasFile) return mdSaved.value.trim() ? 'markdown' : 'none'
  if (t === 'pdf') return 'pdf'
  if (['png', 'jpg', 'jpeg', 'gif', 'bmp'].includes(t)) return 'image'
  if (['md', 'markdown'].includes(t)) return 'markdown'
  if (t === 'txt') return 'text'
  return 'none'
})

function formatSize(n: number) {
  return n < 1024 * 1024 ? `${(n / 1024).toFixed(0)} KB` : `${(n / 1024 / 1024).toFixed(1)} MB`
}
function onFileChange(file: UploadFile) {
  selectedFile.value = (file.raw as File) ?? null
  fileList.value = [file]
}
function clearSelectedFile() {
  selectedFile.value = null
  fileList.value = []
  uploadRef.value?.clearFiles()
}
function onFileExceed(files: File[]) {
  // 已选一个时再选新文件，直接替换为新文件
  const raw = files[0] as UploadRawFile
  uploadRef.value?.clearFiles()
  selectedFile.value = raw
  fileList.value = [{ name: raw.name, raw } as UploadFile]
  ElMessage.info('已替换为新选择的文件')
}
async function loadPreview() {
  const my = ++previewSeq
  const forId = resume.value?.id ?? null
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
  previewText.value = ''
  if (!resume.value?.hasFile) return
  try {
    const blob = await resumeApi.fileBlob()
    if (my !== previewSeq || (resume.value?.id ?? null) !== forId) return // 已切换，旧预览丢弃
    if (previewType.value === 'text' || previewType.value === 'markdown') {
      const text = await blob.text()
      if (my !== previewSeq || (resume.value?.id ?? null) !== forId) return
      previewText.value = text
    } else previewUrl.value = URL.createObjectURL(blob)
  } catch {
    if (my === previewSeq) ElMessage.warning('原文件预览加载失败，可尝试重新上传')
  }
}
async function onUpload() {
  if (!selectedFile.value || uploading.value) return
  if (!(await confirmDiscardIfDirty('上传新简历并切换'))) return
  uploading.value = true
  const my = ++opSeq
  try {
    const created = await resumeApi.create(selectedFile.value)
    clearSelectedFile()
    if (my !== opSeq) return
    resume.value = created
    mdContent.value = ''; mdSaved.value = ''; mdLoadedFor.value = null
    await loadList(); await loadPreview(); await loadMd() // 先刷新列表（新简历为当前）再加载 MD，首次保存 id 一致
    ElMessage.success('简历上传并解析成功')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    uploading.value = false
  }
}
async function onDownload() {
  const filename = resume.value?.originalFilename || 'resume'
  const blob = await resumeApi.fileBlob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}
onMounted(async () => {
  try {
    await loadList()
    resume.value = await resumeApi.current()
    await loadPreview(); await loadMd()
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
.preview-switch { margin: 4px 0 12px; }
.preview-frame { width: 100%; height: 560px; border: 1px solid var(--lj-border, #e7e3da); border-radius: 12px; background: #fff; }
.preview-img { width: 100%; border: 1px solid var(--lj-border, #e7e3da); border-radius: 12px; }
.preview-text { white-space: pre-wrap; word-break: break-word; background: #f5f3ef; border-radius: 12px; padding: 16px; max-height: 560px; overflow: auto; font-size: 13.5px; line-height: 1.75; }
.preview-md { background: #fff; border: 1px solid var(--lj-border, #e7e3da); border-radius: 12px; padding: 20px 22px; max-height: 560px; overflow: auto; font-size: 14px; line-height: 1.8; word-break: break-word; }
.preview-md :deep(.md-h) { display: block; margin: 18px 0 8px; font-size: 17px; font-weight: 700; color: #141414; }
.preview-md :deep(.md-h:first-child) { margin-top: 0; font-size: 22px; }
.preview-md :deep(.md-list) { margin: 6px 0 10px 20px; padding: 0; }
.preview-md :deep(.md-list li) { margin: 3px 0; }
.preview-md :deep(code) { background: #f5f3ef; border-radius: 4px; padding: 1px 5px; font-size: 13px; }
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
.pending-file{display:flex;gap:8px;justify-content:center;align-items:center;margin:12px auto 0;max-width:560px;background:#fff;border:1px solid #E7E3DA;border-radius:10px;padding:8px 12px}
.pending-name{font-size:13.5px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.pending-size{font-size:12px;flex:none}
.pending-remove{flex:none;border:1px solid #F3C2C5;background:#fff;color:#B4232A;border-radius:8px;padding:4px 10px;font-size:12.5px;cursor:pointer}
.pending-remove:hover:not(:disabled){background:#FDEBEC}
.pending-remove:disabled{opacity:.5;cursor:not-allowed}
</style>

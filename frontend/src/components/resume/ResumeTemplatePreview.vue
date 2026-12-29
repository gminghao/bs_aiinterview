<!--
  Template adapted from LuJie CareerKit ClassicTemplate
  (Chozzc/Lujie-Careerkit, src/components/preview/templates/classic.tsx),
  Apache License 2.0. Copyright retained.
  姓名/电话/邮箱等只在页面内存临时填写，不持久保存、不进数据库。
-->
<template>
  <div class="tpl-wrap">
    <div class="tpl-tools no-print">
      <div class="tpl-fields">
        <el-input v-model="form.name" placeholder="姓名" size="small" />
        <el-input v-model="form.role" placeholder="求职岗位" size="small" />
        <el-input v-model="form.phone" placeholder="电话（仅本次预览）" size="small" />
        <el-input v-model="form.email" placeholder="邮箱（仅本次预览）" size="small" />
        <el-input v-model="form.city" placeholder="城市" size="small" />
        <el-input v-model="form.github" placeholder="GitHub" size="small" />
      </div>
      <div class="tpl-actions">
        <span class="muted">联系方式只在当前页面临时填写，刷新即消失，不保存</span>
        <el-button type="primary" size="small" @click="exportPdf">导出 PDF</el-button>
      </div>
    </div>

    <div class="paper" id="resume-template-paper">
      <div class="head">
        <h1>{{ form.name || '姓名' }}</h1>
        <div v-if="form.role" class="role">{{ form.role }}</div>
        <div v-if="contact.length" class="contact"><span v-for="c in contact" :key="c">{{ c }}</span></div>
      </div>

      <template v-if="skillGroups.length">
        <h2>专业技能</h2>
        <div v-for="(g, i) in skillGroups" :key="i" class="skill">
          <b>{{ g.level }}:</b><span>{{ g.tags.length ? g.tags.join(', ') : g.text }}</span>
        </div>
      </template>

      <template v-if="projects.length">
        <h2>项目经历</h2>
        <div v-for="(b, i) in projects" :key="i" class="entry">
          <div class="ph"><b>{{ b.title }}</b><span v-if="b.role" class="date">{{ b.role }}</span></div>
          <p v-if="tags(b).length" class="tech">技术栈: {{ tags(b).join(', ') }}</p>
          <ul><li v-for="(line, j) in b.bullets" :key="j">{{ line }}</li></ul>
        </div>
      </template>

      <template v-if="internships.length">
        <h2>实习经历</h2>
        <div v-for="(b, i) in internships" :key="i" class="entry">
          <div class="ph"><b>{{ b.title }}</b><span v-if="b.role" class="date">{{ b.role }}</span></div>
          <ul><li v-for="(line, j) in b.bullets" :key="j">{{ line }}</li></ul>
        </div>
      </template>

      <template v-if="education">
        <h2>教育背景</h2>
        <p v-for="(line, i) in education.split('\n')" :key="i">{{ line }}</p>
      </template>
    </div>
    <p class="muted tpl-note no-print">导出即此版式 PDF · 模板源自录阶 Classic（Apache 2.0，保留版权声明）</p>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, watch } from 'vue'
import type { ResumeVo } from '@/types/backend'
import { markdownSection, parseBlocks, splitSentences, tagsIn, type ResumeBlock } from './resumeText'

const props = defineProps<{ resume: ResumeVo; markdown?: string }>()
const keywords = computed(() => props.resume.analysis?.keywords || [])

// 仅页面内存，不写 localStorage / 不发后端
const form = reactive({ name: '', role: '', phone: '', email: '', city: '', github: '' })
// 上次自动填入的值：markdown 异步到达后只更新仍为空或未被手动改过的字段
const autoFilled = { ...form }
type FormField = keyof typeof form

function apply(field: FormField, value: string, force: boolean) {
  if (force || !form[field] || form[field] === autoFilled[field]) {
    form[field] = value
    autoFilled[field] = value
  }
}

function extract(force: boolean) {
  const md = props.markdown || ''
  const all = [md, props.resume.professionalKnowledge, props.resume.projectExperience].join('\n')
  // 标题「李明 - 前端开发工程师」拆姓名与求职岗位；无分隔的短标题作姓名
  const heading = (md.match(/^#\s+(.+)$/m)?.[1] || '').replace(/[*_`]/g, '').trim()
  const parts = heading.split(/\s*[-—–|·•/]\s*/).filter(Boolean)
  let name = ''
  let role = ''
  if (parts.length >= 2 && parts[0].length <= 12) {
    name = parts[0]
    role = parts.slice(1).join(' - ')
  } else if (heading && heading.length <= 12) {
    name = heading
  }
  name = all.match(/姓名[:：]\s*([^\s|·,，;；]+)/)?.[1] || name
  role = all.match(/(?:求职意向|期望岗位|意向岗位|求职岗位)[:：]\s*([^\n|·;；]+)/)?.[1]?.trim() || role
  // 城市只认标注（城市：杭州 / 所在地 / 现居），没有标注不猜
  const city =
    all.match(/(?:城市|所在地|现居地|居住地|工作地点)[:：]\s*([^\s|·,，;；]+)/)?.[1] ||
    all.match(/现居[:：]?\s*([一-龥]{2,6})/)?.[1] ||
    ''
  apply('name', name, force)
  apply('role', role, force)
  apply('email', all.match(/[\w.+-]+@[\w-]+\.[\w.]+/)?.[0] || '', force)
  // 完整手机号与掩码形式（如 138****0000）都认
  apply('phone', all.match(/1[3-9](?:\d{9}|\d[\*xX]{4}\d{4})/)?.[0] || '', force)
  apply('city', city, force)
  apply('github', all.match(/github\.com\/[\w-]+/)?.[0] || '', force)
}
// 切换简历强制重新提取；markdown 异步到达时补提取但不覆盖手动修改
watch(
  () => [props.resume.id, props.markdown] as const,
  ([id], old) => extract(!old || id !== old[0]),
  { immediate: true },
)

const contact = computed(() => [form.email, form.phone, form.city, form.github].filter(Boolean))
const skillGroups = computed(() =>
  splitSentences(props.resume.professionalKnowledge || '').map((s) => {
    const m = s.match(/^(熟悉|了解|掌握|精通|熟练使用|熟练)/)
    return { level: m ? m[1] : '技能', text: m ? s.slice(m[1].length).trim() : s, tags: tagsIn(s, keywords.value) }
  }),
)
const projects = computed(() => parseBlocks(props.resume.projectExperience || '', '项目经历'))
const internships = computed(() => parseBlocks(props.resume.internshipExperience || '', '实习经历'))
const education = computed(() => markdownSection(props.markdown || '', ['教育']))
const tags = (b: ResumeBlock) => tagsIn(b.title + b.bullets.join(' '), keywords.value)

function exportPdf() {
  document.body.classList.add('printing-resume-template')
  const cleanup = () => document.body.classList.remove('printing-resume-template')
  window.addEventListener('afterprint', cleanup, { once: true })
  window.print()
  setTimeout(cleanup, 1000)
}
</script>

<style scoped>
.tpl-fields { display: grid; grid-template-columns: repeat(auto-fit, minmax(130px, 1fr)); gap: 8px; }
.tpl-actions { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin: 10px 0 4px; }
.muted { color: #a39d94; font-size: 12px; }
.tpl-note { text-align: center; margin-top: 8px; }
.paper { background: #fff; color: #18181b; border: 1px solid #e7e3da; padding: 36px 42px; box-shadow: 0 8px 28px rgba(0,0,0,.10); max-height: 640px; overflow: auto; font-family: Inter, system-ui, 'PingFang SC', 'Microsoft YaHei', sans-serif; }
.paper .head { text-align: center; border-bottom: 2px solid #27272a; padding-bottom: 16px; margin-bottom: 20px; }
.paper h1 { font-size: 24px; margin: 0; font-weight: 700; color: #18181b; }
.paper .role { color: #52525b; font-size: 17px; margin: 4px 0; }
.paper .contact { color: #71717a; font-size: 13px; display: flex; gap: 12px; justify-content: center; flex-wrap: wrap; margin-top: 8px; }
.paper h2 { font-size: 13px; font-weight: 700; text-transform: uppercase; letter-spacing: .08em; color: #27272a; border-bottom: 1px solid #d4d4d8; padding-bottom: 4px; margin: 20px 0 10px; }
.paper p, .paper li { font-size: 13px; line-height: 1.65; color: #52525b; }
.paper p { margin: 4px 0; }
.paper ul { margin: 4px 0; padding-left: 16px; }
.paper .entry { margin-bottom: 14px; }
.paper .ph { display: flex; justify-content: space-between; gap: 12px; font-size: 13px; }
.paper .ph b { color: #27272a; }
.paper .date { color: #a1a1aa; font-size: 12px; white-space: nowrap; }
.paper .skill { display: flex; font-size: 13px; margin: 3px 0; }
.paper .skill b { width: 72px; flex-shrink: 0; color: #3f3f46; font-weight: 500; }
.paper .skill span { color: #52525b; }
.paper .tech { color: #a1a1aa; font-size: 12px; margin: 2px 0; }
@media (max-width: 640px) { .paper { padding: 24px 20px; } }
</style>

<style>
/* 打印时只输出模板纸面（导出 PDF） */
@media print {
  body.printing-resume-template * { visibility: hidden !important; }
  body.printing-resume-template #resume-template-paper,
  body.printing-resume-template #resume-template-paper * { visibility: visible !important; }
  body.printing-resume-template #resume-template-paper {
    position: absolute; inset: 0 auto auto 0; width: 100%;
    max-height: none; overflow: visible; border: none; box-shadow: none;
  }
}
</style>

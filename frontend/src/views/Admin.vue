<template>
  <div class="admin">
    <aside>
      <div class="brand">登阶管理</div>
      <nav>
        <button v-for="t in tabs" :key="t.key" :class="{ on: tab === t.key }" @click="tab = t.key">
          {{ t.label }}<span v-if="t.key === 'home' && todoCount" class="badge">{{ todoCount }}</span>
        </button>
      </nav>
      <button class="logout" @click="logout">退出登录</button>
    </aside>

    <main>
      <div class="top"><span>☰ 首页 / {{ currentLabel }}</span><span>{{ auth.username }} · ADMIN</span></div>
      <div class="content">
        <!-- 首页 -->
        <template v-if="tab === 'home'">
          <div class="grid4">
            <div v-for="c in countCards" :key="c.label" class="card">
              <div class="num">{{ c.value }}</div><div class="sub">{{ c.label }}</div>
            </div>
          </div>

          <div class="card mt">
            <div class="row-between"><b>AI 用量</b><span class="sub">{{ usage.since ? `埋点自 ${fmtTime(usage.since)} 起统计` : '埋点上线后统计，暂无历史数据' }}</span></div>
            <div class="grid4 mt-sm">
              <div class="mini"><div class="num-sm">{{ usage.totalCalls ? usage.todayTokens : '—' }}</div><div class="sub">今日 token{{ usage.totalCalls ? '' : '（埋点上线后统计）' }}</div></div>
              <div class="mini"><div class="num-sm">{{ usage.totalCalls ? usage.todayCalls : '—' }}</div><div class="sub">今日 AI 调用{{ usage.totalCalls ? '' : '（埋点上线后统计）' }}</div></div>
              <div class="mini"><div class="num-sm">{{ usage.todaySuccessRate != null ? usage.todaySuccessRate + '%' : '—' }}</div><div class="sub">今日 AI 成功率{{ usage.totalCalls ? '' : '（埋点上线后统计）' }}</div></div>
              <div class="mini"><div class="num-sm">{{ usage.totalCalls ? (usage.todayAvgMs / 1000).toFixed(1) + 's' : '—' }}</div><div class="sub">平均响应{{ usage.totalCalls ? '' : '（埋点上线后统计）' }}</div></div>
            </div>
          </div>

          <div class="card mt">
            <b>系统健康</b>
            <div class="health">
              <div v-for="h in health" :key="h.name" class="lamp">
                <div class="lights">
                  <span class="dot" :style="dotStyle(h.state, '故障', '#F56C6C')"></span>
                  <span class="dot" :style="dotStyle(h.state, '缓慢', '#E6A23C')"></span>
                  <span class="dot" :style="dotStyle(h.state, '正常', '#67C23A')"></span>
                </div>
                <div class="lamp-name">{{ h.name }}</div>
                <div class="sub" :style="{ color: stateColor(h.state) }">{{ h.state }}{{ h.durationMs != null ? ` · ${h.durationMs}ms` : '' }}</div>
                <div class="sub">{{ h.detail }}</div>
              </div>
              <div v-if="!health.length" class="sub">健康检测加载中…</div>
            </div>
          </div>

          <div class="grid2">
            <div class="card">
              <b>近7天 AI 调用</b>
              <div v-if="usage.last7Days?.length" class="bars">
                <div v-for="d in usage.last7Days" :key="d.day" class="bar">
                  <span>{{ d.calls }}</span>
                  <i :style="{ height: barHeight(d.calls) + 'px' }"></i>
                  <span>{{ d.day }}</span>
                </div>
              </div>
              <p v-else class="empty">埋点上线后统计，暂无数据</p>
            </div>
            <div class="card">
              <b>调用场景</b>
              <div v-if="usage.byScene?.length" class="scenes">
                <div v-for="(s, i) in usage.byScene" :key="s.scene" class="scene">
                  <span class="scene-name">{{ sceneLabel(s.scene) }}</span>
                  <span class="scene-bar" :style="{ width: scenePct(s.calls) + '%', background: sceneColors[i % 3] }"></span>
                  <span>{{ s.calls }} 次</span>
                </div>
              </div>
              <p v-else class="empty">埋点上线后统计，暂无数据</p>
            </div>
          </div>

          <div class="card mt">
            <b>需要处理</b>
            <template v-if="parseFailed.length">
              <div v-for="f in parseFailed" :key="f.id" class="alert red">
                <span>⚠️ 简历解析失败：{{ f.filename || '未命名' }}（{{ f.username || '未知用户' }}）</span>
                <button class="btn-o" @click="showError(f)">看原因</button>
              </div>
            </template>
            <p v-else class="empty">暂无需要处理的事项</p>
          </div>

          <div class="card mt">
            <b>最近面试记录</b>
            <div class="table-wrap">
              <table>
                <thead><tr><th>用户</th><th>类型</th><th>状态</th><th>消息</th><th>评分</th><th>时间</th></tr></thead>
                <tbody>
                  <tr v-for="r in records.slice(0, 8)" :key="r.id">
                    <td>{{ r.username || '-' }}</td><td>{{ typeLabel(r.type) }}</td>
                    <td><span class="tag" :class="r.status === 'FINISHED' ? 'green' : 'gray'">{{ r.status === 'FINISHED' ? '已完成' : '进行中' }}</span></td>
                    <td>{{ r.messages }}</td><td>{{ r.score ?? '-' }}</td><td>{{ fmtTime(r.time) }}</td>
                  </tr>
                  <tr v-if="!records.length"><td colspan="6" class="empty">暂无面试记录</td></tr>
                </tbody>
              </table>
            </div>
          </div>
        </template>

        <!-- 用户管理 -->
        <div v-if="tab === 'users'" class="card">
          <div class="toolbar">
            <input v-model="userQuery" placeholder="用户名 / 账号" @keyup.enter="appliedQuery = userQuery" />
            <button class="btn-b" @click="appliedQuery = userQuery">⌕ 搜索</button>
            <button class="btn-o" @click="userQuery = ''; appliedQuery = ''">↺ 重置</button>
          </div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>用户</th><th>角色</th><th>状态</th><th>简历</th><th>面试/消息</th><th>今日AI调用</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="u in filteredUsers" :key="u.id">
                  <td><b>{{ u.username }}</b><div class="sub">{{ u.userAccount }}</div></td>
                  <td><span class="tag" :class="u.role === 'ADMIN' ? 'green' : 'gray'">{{ u.role }}</span></td>
                  <td><span class="tag" :class="u.status === 'DISABLED' ? 'red' : 'green'">{{ u.status === 'DISABLED' ? '已禁用' : '正常' }}</span></td>
                  <td>{{ u.hasResume ? '有' : '无' }}</td>
                  <td>{{ u.interviewCount }} / {{ u.messageCount }}</td>
                  <td>{{ u.todayAiCalls }}</td>
                  <td class="ops">
                    <button class="btn-o" @click="toggleStatus(u)">{{ u.status === 'DISABLED' ? '启用' : '禁用' }}</button>
                    <button class="btn-o" @click="toggleRole(u)">{{ u.role === 'ADMIN' ? '降为用户' : '设管理员' }}</button>
                    <button class="btn-o" @click="resetPassword(u)">重置密码</button>
                    <button class="btn-d" @click="deleteUser(u)">删除</button>
                  </td>
                </tr>
                <tr v-if="!filteredUsers.length"><td colspan="7" class="empty">无结果</td></tr>
              </tbody>
            </table>
          </div>
          <div class="sub right">共 {{ filteredUsers.length }} 条 · 禁用后不能登录，数据保留；删除才清账号</div>
        </div>

        <!-- 知识库管理 -->
        <div v-if="tab === 'docs'" class="card">
          <div class="toolbar">
            <button class="btn-b" @click="phase2('上传文档')">＋ 上传文档</button>
            <input v-model="searchQuery" placeholder="测试检索：输入问题，如 Redis 缓存穿透" class="grow" @keyup.enter="testSearch" />
            <button class="btn-o" :disabled="searching" @click="testSearch">{{ searching ? '检索中…' : '测试检索' }}</button>
          </div>
          <div v-if="searchResults !== null" class="search-result">
            <b>命中 {{ searchResults.length }} 段</b>
            <div v-for="(r, i) in searchResults" :key="i" class="hit">
              <span class="tag green">相似度 {{ r.score != null ? Number(r.score).toFixed(2) : '-' }}</span>
              <span class="sub">{{ r.source || '未知来源' }}</span>
              <p>{{ r.content }}</p>
            </div>
            <p v-if="!searchResults.length" class="empty">没有命中片段</p>
          </div>
          <div v-for="d in docs" :key="d.name" class="doc">
            <span>
              <b>{{ d.name }}</b>
              <span class="tag" :class="d.chunks ? 'green' : 'gray'">{{ d.chunks ? '已入库' : '未聚合到分段' }}</span>
              <div class="sub">{{ d.chunks != null ? d.chunks + ' 段 · ' : '' }}{{ (d.size / 1024).toFixed(1) }} KB</div>
            </span>
            <span class="ops">
              <button class="btn-o" @click="phase2('停用文档')">停用</button>
              <button class="btn-d" @click="phase2('删除文档')">删除</button>
            </span>
          </div>
          <div class="sub right">共 {{ docs.length }} 篇 · 向量库共 {{ totalChunks ?? '-' }} 段</div>
        </div>

        <!-- 提示词配置 -->
        <div v-if="tab === 'prompts'" class="card">
          <div class="tabs">
            <button v-for="p in promptTabs" :key="p.key" :class="promptKey === p.key ? 'btn-b' : 'btn-o'" @click="switchPrompt(p.key)">
              {{ p.label }}{{ versionOf(p.key) ? ' v' + versionOf(p.key) : '' }}
            </button>
          </div>

          <template v-if="promptKey !== 'scoring_rule'">
            <div class="sub mt-sm">{{ currentPromptLabel }}提示词 · v{{ currentPrompt.version }}{{ currentPrompt.updatedBy ? ` · ${currentPrompt.updatedBy} 于 ${fmtTime(currentPrompt.updatedTime)} 修改` : ' · 系统默认' }}</div>
            <textarea v-model="promptText" rows="7"></textarea>
            <div v-if="testResult" class="test-result">试跑结果：{{ testResult }}</div>
          </template>

          <template v-else>
            <div class="scoring">
              <label>完成度权重 <input v-model.number="scoring.completionWeight" type="number" min="0" max="100" /> %</label>
              <label>只答1题最高 <input v-model.number="scoring.singleAnswerCap" type="number" min="0" max="100" /> 分</label>
              <label>期望答题数 <input v-model.number="scoring.expectedAnswers" type="number" min="1" max="30" /> 题</label>
              <label class="check"><input v-model="scoring.noAnswerNoReport" type="checkbox" /> 没答不生成报告</label>
              <p class="sub">算例：AI 质量分 90、只答 1 题 → 最终 {{ scoringExample }} 分（封顶生效，不再少答高分）</p>
            </div>
          </template>

          <div class="toolbar mt">
            <button v-if="promptKey !== 'scoring_rule'" class="btn-o" :disabled="testing" @click="testPrompt">{{ testing ? '试跑中…' : '▶ 试跑一条' }}</button>
            <button class="btn-b" @click="savePrompt">保存</button>
            <button class="btn-o" @click="openHistory">历史版本</button>
            <button class="btn-o" @click="resetPrompt">恢复默认</button>
          </div>
          <div class="warn">保存二次确认 · 修改影响所有用户 · 生成新版本可回滚</div>
        </div>
      </div>
    </main>

    <el-dialog v-model="historyVisible" title="历史版本" width="min(640px, 92vw)" append-to-body>
      <div v-if="!versions.length" class="empty">暂无历史版本（保存一次后生成）</div>
      <div v-for="v in versions" :key="v.id" class="version">
        <div class="row-between">
          <b>v{{ v.version }}</b>
          <span class="sub">{{ v.updatedBy || '-' }} · {{ fmtTime(v.createdTime) }}</span>
          <button class="btn-o" @click="rollback(v)">回滚到此版</button>
        </div>
        <p class="version-content">{{ v.content }}</p>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, unwrap } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const tab = ref('home')
const tabs = [
  { key: 'home', label: '首页' },
  { key: 'users', label: '用户管理' },
  { key: 'docs', label: '知识库管理' },
  { key: 'prompts', label: '提示词配置' }
]
const currentLabel = computed(() => tabs.find(t => t.key === tab.value)?.label || '')

const stats = ref<any>({})
const health = ref<any[]>([])
const parseFailed = ref<any[]>([])
const usage = ref<any>({ byScene: [], last7Days: [] })
const records = ref<any[]>([])
const users = ref<any[]>([])
const docs = ref<any[]>([])
const totalChunks = ref<any>(null)
const prompts = ref<any[]>([])

const todoCount = computed(() => parseFailed.value.length)
const countCards = computed(() => [
  { label: '注册用户', value: stats.value.userCount ?? '-' },
  { label: '面试场次', value: stats.value.interviewCount ?? '-' },
  { label: '报告', value: stats.value.reportCount ?? '-' },
  { label: `知识文档 · ${stats.value.chunkCount ?? '-'} 段`, value: stats.value.documentCount ?? '-' }
])

function fmtTime(t: any) {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 16)
}
function typeLabel(t: string) {
  return ({ TECH: '技术面', HR: 'HR面', PRESSURE: '压力面', RELAY: '轮询制' } as any)[t] || t || '-'
}
function sceneLabel(s: string) {
  return ({ interview_stream: '面试', interview_report: '面试报告', resume_analysis: '简历分析', resume_rewrite: 'AI改写', question_pool: '题库生成', rag_keyword: '关键词提取', prompt_test: '提示词试跑' } as any)[s] || s
}
const sceneColors = ['#141414', '#E6A23C', '#67C23A']
function scenePct(calls: number) {
  const max = Math.max(1, ...usage.value.byScene.map((s: any) => s.calls))
  return Math.max(6, Math.round(calls / max * 46))
}
function barHeight(calls: number) {
  const max = Math.max(1, ...usage.value.last7Days.map((d: any) => d.calls))
  return Math.max(4, Math.round(calls / max * 76))
}
function stateColor(state: string) {
  return state === '正常' ? '#67C23A' : state === '缓慢' ? '#E6A23C' : '#F56C6C'
}
function dotStyle(state: string, mine: string, color: string) {
  const on = state === mine
  return { background: on ? color : '#3A4656', boxShadow: on ? `0 0 10px ${color}` : 'none' }
}
function showError(f: any) {
  ElMessageBox.alert(f.error || '无详细原因记录', `解析失败：${f.filename || ''}`, { confirmButtonText: '知道了' })
}
function phase2(name: string) {
  ElMessageBox.alert(`${name}为二期功能，本版未开放。当前知识文档随应用打包，上传/停用/删除需改服务端存储与向量增删。`, '二期未开放', { confirmButtonText: '知道了' })
}

// 用户管理
const userQuery = ref('')
const appliedQuery = ref('')
const filteredUsers = computed(() => users.value.filter(u =>
  !appliedQuery.value || (u.username + u.userAccount).includes(appliedQuery.value)))

async function confirmAction(message: string, action: () => Promise<any>, done: string) {
  try {
    await ElMessageBox.confirm(message, '确认操作', { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  try {
    await action()
    ElMessage.success(done)
    await load()
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '操作失败') }
}
const toggleStatus = (u: any) => confirmAction(
  u.status === 'DISABLED' ? `启用用户 ${u.username}？` : `禁用用户 ${u.username}？禁用后该用户不能登录，数据保留。`,
  () => unwrap(http.patch(`/admin/users/${u.id}/status`, { status: u.status === 'DISABLED' ? 'ENABLED' : 'DISABLED' })),
  u.status === 'DISABLED' ? '已启用' : '已禁用')
const toggleRole = (u: any) => confirmAction(
  u.role === 'ADMIN' ? `把 ${u.username} 降为普通用户？` : `把 ${u.username} 设为管理员？`,
  () => unwrap(http.patch(`/admin/users/${u.id}/role`, { role: u.role === 'ADMIN' ? 'USER' : 'ADMIN' })), '已更新角色')
const resetPassword = (u: any) => confirmAction(
  `重置 ${u.username} 的密码为 12345678？`,
  () => unwrap(http.post(`/admin/users/${u.id}/reset-password`)), '密码已重置为 12345678')
const deleteUser = (u: any) => confirmAction(
  `删除用户 ${u.username}？账号删除不可恢复。`,
  () => unwrap(http.delete(`/admin/users/${u.id}`)), '已删除用户')

// 知识库
const searchQuery = ref('')
const searching = ref(false)
const searchResults = ref<any[] | null>(null)
async function testSearch() {
  if (!searchQuery.value.trim()) { ElMessage.warning('先输入测试问题'); return }
  searching.value = true
  try {
    searchResults.value = await unwrap(http.post('/admin/documents/search-test', { query: searchQuery.value.trim() }))
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '检索失败') }
  finally { searching.value = false }
}

// 提示词配置
const promptTabs = [
  { key: 'prompt_tech', label: '技术面试' },
  { key: 'prompt_hr', label: 'HR面试' },
  { key: 'prompt_pressure', label: '压力面试' },
  { key: 'prompt_resume_analysis', label: '简历分析' },
  { key: 'scoring_rule', label: '评分规则' }
]
const promptKey = ref('prompt_tech')
const promptText = ref('')
const testResult = ref('')
const testing = ref(false)
const scoring = ref({ completionWeight: 40, singleAnswerCap: 30, expectedAnswers: 9, noAnswerNoReport: true })
const historyVisible = ref(false)
const versions = ref<any[]>([])

const currentPrompt = computed(() => prompts.value.find(p => p.key === promptKey.value) || { version: 1 })
const currentPromptLabel = computed(() => promptTabs.find(p => p.key === promptKey.value)?.label || '')
function versionOf(key: string) { return prompts.value.find(p => p.key === key)?.version }
const scoringExample = computed(() => {
  const w = scoring.value.completionWeight / 100
  const completion = 100 / Math.max(1, scoring.value.expectedAnswers)
  return Math.min(Math.round(90 * (1 - w) + completion * w), scoring.value.singleAnswerCap)
})
function applyPrompt() {
  const p = currentPrompt.value
  if (promptKey.value === 'scoring_rule') {
    try { scoring.value = { ...scoring.value, ...JSON.parse(p.content || '{}') } } catch { /* 用默认 */ }
  } else {
    promptText.value = p.content || ''
  }
  testResult.value = ''
}
function switchPrompt(key: string) { promptKey.value = key; applyPrompt() }

async function savePrompt() {
  const content = promptKey.value === 'scoring_rule' ? JSON.stringify(scoring.value) : promptText.value.trim()
  if (!content) { ElMessage.warning('内容不能为空'); return }
  try {
    await ElMessageBox.confirm('修改将影响所有用户（下一场面试/下次分析生效），确认保存？', '保存确认',
      { confirmButtonText: '确认保存', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  try {
    const updated: any = await unwrap(http.put(`/admin/prompts/${promptKey.value}`, { content }))
    prompts.value = prompts.value.map(p => p.key === promptKey.value ? updated : p)
    ElMessage.success(`已保存为 v${updated.version}`)
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '保存失败') }
}
async function resetPrompt() {
  try {
    await ElMessageBox.confirm('恢复为系统默认？当前内容会保留在历史版本里。', '恢复默认',
      { confirmButtonText: '确认恢复', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  try {
    const updated: any = await unwrap(http.post(`/admin/prompts/${promptKey.value}/reset`))
    prompts.value = prompts.value.map(p => p.key === promptKey.value ? updated : p)
    applyPrompt()
    ElMessage.success(`已恢复默认 v${updated.version}`)
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '恢复失败') }
}
async function openHistory() {
  historyVisible.value = true
  try { versions.value = await unwrap(http.get(`/admin/prompts/${promptKey.value}/versions`)) }
  catch (e) { ElMessage.error(e instanceof Error ? e.message : '加载历史失败') }
}
async function rollback(v: any) {
  try {
    await ElMessageBox.confirm(`回滚到 v${v.version}？会生成一个新版本，历史不丢。`, '回滚确认',
      { confirmButtonText: '确认回滚', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  try {
    const updated: any = await unwrap(http.post(`/admin/prompts/${promptKey.value}/rollback`, { versionId: v.id }))
    prompts.value = prompts.value.map(p => p.key === promptKey.value ? updated : p)
    applyPrompt()
    historyVisible.value = false
    ElMessage.success(`已回滚并保存为 v${updated.version}`)
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '回滚失败') }
}
async function testPrompt() {
  if (!promptText.value.trim()) { ElMessage.warning('提示词为空'); return }
  testing.value = true
  testResult.value = ''
  try {
    testResult.value = await unwrap(http.post('/admin/prompts/test', { content: promptText.value.trim() }))
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '试跑失败') }
  finally { testing.value = false }
}

async function load() {
  const [s, h, t, u, r, us, d, p]: any[] = await Promise.allSettled([
    unwrap(http.get('/admin/stats')),
    unwrap(http.get('/admin/health')),
    unwrap(http.get('/admin/todo')),
    unwrap(http.get('/admin/ai-usage')),
    unwrap(http.get('/admin/records')),
    unwrap(http.get('/admin/users')),
    unwrap(http.get('/admin/documents')),
    unwrap(http.get('/admin/prompts'))
  ])
  stats.value = s.value ?? {}
  health.value = h.value ?? []
  parseFailed.value = t.value?.parseFailed ?? []
  usage.value = u.value ?? { byScene: [], last7Days: [] }
  records.value = r.value ?? []
  users.value = us.value ?? []
  docs.value = d.value?.documents ?? []
  totalChunks.value = d.value?.totalChunks ?? null
  prompts.value = p.value ?? []
  applyPrompt()
}
async function logout() { await auth.logout(); location.href = '/login' }
onMounted(load)
</script>

<style scoped>
.admin { display: flex; min-height: 100vh; background: #F5F7FA; color: #303133; font-family: -apple-system, "PingFang SC", "Microsoft YaHei", sans-serif; }
aside { width: 210px; background: #1F2D3D; color: #BFCBD9; padding: 20px 0; flex-shrink: 0; display: flex; flex-direction: column; }
.brand { color: #fff; font-weight: 800; font-size: 17px; padding: 0 20px 20px; }
nav { display: flex; flex-direction: column; }
nav button, .logout { background: none; border: none; color: #BFCBD9; text-align: left; padding: 13px 20px; font-size: 14px; cursor: pointer; font: inherit; }
nav button:hover { background: #263445; }
nav button.on { background: #141414; color: #fff; }
.badge { background: #F56C6C; color: #fff; border-radius: 9px; padding: 0 7px; font-size: 11px; margin-left: 8px; }
.logout { margin-top: auto; color: #7A8A9A; font-size: 13px; }
main { flex: 1; min-width: 0; }
.top { background: #fff; border-bottom: 1px solid #E6E6E6; padding: 14px 24px; font-size: 13px; display: flex; justify-content: space-between; }
.content { padding: 20px 24px; }
.card { background: #fff; border-radius: 8px; padding: 18px; box-shadow: 0 1px 4px rgba(0,0,0,.05); }
.mt { margin-top: 14px; } .mt-sm { margin-top: 10px; }
.grid4 { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; }
.grid2 { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-top: 14px; }
.num { font-size: 26px; font-weight: 800; }
.num-sm { font-size: 22px; font-weight: 800; }
.sub { font-size: 12px; color: #909399; margin-top: 3px; }
.mini { border: 1px solid #EEE; border-radius: 8px; padding: 14px; }
.row-between { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.health { display: flex; gap: 14px; margin-top: 14px; flex-wrap: wrap; }
.lamp { flex: 1; min-width: 130px; border: 1px solid #EEE; border-radius: 8px; padding: 16px; text-align: center; }
.lights { display: flex; gap: 6px; justify-content: center; background: #1F2D3D; border-radius: 16px; padding: 7px; width: 86px; margin: 0 auto; }
.dot { width: 18px; height: 18px; border-radius: 50%; }
.lamp-name { font-weight: 700; margin-top: 12px; }
.bars { display: flex; align-items: flex-end; gap: 14px; height: 130px; margin-top: 14px; }
.bar { flex: 1; text-align: center; }
.bar i { display: block; background: #141414; border-radius: 3px 3px 0 0; margin-top: 4px; }
.bar span { font-size: 11px; color: #909399; }
.scenes { margin-top: 10px; }
.scene { display: flex; align-items: center; gap: 10px; font-size: 13px; line-height: 2.6; }
.scene-name { width: 84px; }
.scene-bar { display: inline-block; height: 10px; border-radius: 5px; }
.empty { color: #909399; font-size: 13px; padding: 14px 0 4px; }
.alert { display: flex; justify-content: space-between; align-items: center; gap: 8px; border-radius: 6px; padding: 14px; margin-top: 10px; font-size: 13px; }
.alert.red { background: #FEF0F0; }
.btn-b, .btn-o, .btn-d { border-radius: 4px; padding: 7px 16px; font-size: 12px; cursor: pointer; font: inherit; white-space: nowrap; }
.btn-b { background: #141414; color: #fff; border: 1px solid #141414; }
.btn-o { background: #fff; border: 1px solid #DCDFE6; color: #303133; }
.btn-d { background: #fff; color: #F56C6C; border: 1px solid #FBC4C4; }
.btn-b:disabled, .btn-o:disabled { opacity: .55; cursor: default; }
.toolbar { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; }
.toolbar input, .scoring input[type="number"] { border: 1px solid #DCDFE6; border-radius: 4px; padding: 8px 12px; font-size: 13px; font: inherit; }
.toolbar .grow { flex: 1; min-width: 180px; }
.table-wrap { overflow-x: auto; margin-top: 8px; }
table { width: 100%; border-collapse: collapse; font-size: 13px; min-width: 720px; }
th { color: #909399; font-size: 12px; font-weight: 500; }
th, td { text-align: left; padding: 12px 10px; border-top: 1px solid #EEE; }
thead th { border-top: none; }
.ops { display: flex; gap: 6px; flex-wrap: wrap; }
.tag { border-radius: 4px; padding: 2px 8px; font-size: 11px; }
.tag.green { background: #F0F9EB; color: #67C23A; }
.tag.gray { background: #F4F4F5; color: #909399; }
.tag.red { background: #FEF0F0; color: #F56C6C; }
.right { text-align: right; margin-top: 10px; }
.doc { display: flex; justify-content: space-between; align-items: center; gap: 8px; border: 1px solid #EEE; border-radius: 6px; padding: 14px; margin-top: 10px; font-size: 13px; }
.search-result { background: #F0F9EB; border-radius: 6px; padding: 14px; font-size: 13px; margin-top: 12px; }
.hit { margin-top: 10px; }
.hit p { color: #606266; margin: 6px 0 0; line-height: 1.7; }
.tabs { display: flex; gap: 8px; flex-wrap: wrap; }
textarea { width: 100%; box-sizing: border-box; border: 1px solid #DCDFE6; border-radius: 4px; padding: 12px; font-size: 13px; line-height: 1.8; margin-top: 8px; font: inherit; }
.test-result { background: #F5F7FA; border-radius: 6px; padding: 14px; font-size: 13px; margin-top: 12px; line-height: 1.7; }
.scoring { display: grid; gap: 14px; margin-top: 16px; font-size: 14px; }
.scoring input[type="number"] { width: 80px; margin: 0 6px; }
.warn { font-size: 11px; color: #E6A23C; margin-top: 10px; }
.version { border-top: 1px solid #EEE; padding: 12px 0; }
.version-content { color: #606266; font-size: 12px; line-height: 1.7; margin: 8px 0 0; white-space: pre-wrap; word-break: break-all; }
@media (max-width: 900px) {
  .grid4 { grid-template-columns: repeat(2, 1fr); }
  .grid2 { grid-template-columns: 1fr; }
}
@media (max-width: 760px) {
  .admin { flex-direction: column; }
  aside { width: 100%; padding: 12px 0 0; }
  .brand { padding: 0 16px 10px; }
  nav { flex-direction: row; overflow-x: auto; }
  nav button { padding: 10px 14px; white-space: nowrap; }
  .logout { margin: 0; padding: 10px 16px; }
  .content { padding: 14px; }
  .top { padding: 12px 14px; }
}
</style>

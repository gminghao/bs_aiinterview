<template>
  <div class="admin">
    <aside>
      <div class="brand">
        <span class="logo">登</span>
        <span><b>登阶</b><small>管理端 ADMIN</small></span>
      </div>
      <div class="nav-label">系统管理</div>
      <nav>
        <button v-for="t in tabs" :key="t.key" :class="{ on: tab === t.key }" @click="tab = t.key">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path :d="t.icon" /></svg>
          <span>{{ t.label }}</span>
          <span v-if="t.key === 'home' && todoCount" class="menu-badge">{{ todoCount }}</span>
        </button>
      </nav>
      <div class="admin-box">
        <span class="admin-avatar">管</span>
        <span class="admin-info"><b>{{ auth.username || '管理员' }}</b><small>超级管理员 · 管理端</small></span>
        <button class="logout" @click="logout">退出</button>
      </div>
    </aside>

    <main>
      <div class="crumb">
        <span class="crumb-path">登阶 / <b>{{ currentLabel }}</b></span>
        <span class="env"><i></i>生产环境 · {{ todayLabel }}</span>
      </div>

      <div class="content">
        <!-- 首页 -->
        <template v-if="tab === 'home'">
          <div class="page-head">
            <div>
              <h1>首页</h1>
              <p>只看两件事：今天花了多少钱，哪里出了故障。</p>
            </div>
            <button class="btn-o" :disabled="refreshing" @click="refreshData">{{ refreshing ? '刷新中…' : '↻ 刷新数据' }}</button>
          </div>

          <div class="grid4">
            <div class="stat">
              <div class="stat-top"><span>今日 Token 用量</span><span class="pill gray">通义千问</span></div>
              <div class="stat-num">{{ usage.totalCalls ? fmtNum(usage.todayTokens) : '—' }}</div>
              <div class="stat-sub" v-if="usage.totalCalls">
                <template v-if="Number(usage.yesterdayTokens) > 0">较昨日 <span :class="tokenDelta >= 0 ? 'red' : 'green'">{{ tokenDelta >= 0 ? '↑' : '↓' }} {{ Math.abs(tokenDelta).toFixed(1) }}%</span> · 昨日 {{ fmtNum(usage.yesterdayTokens) }}</template>
                <template v-else>昨日 0 · 今日新增</template>
              </div>
              <div class="stat-sub" v-else>埋点上线后统计，暂无数据</div>
              <div class="stat-sub" style="display:flex;gap:6px;align-items:center;margin-top:6px">
                <span>每日上限</span>
                <input v-model.number="tokenLimitInput" type="number" min="0" style="width:110px;padding:3px 6px;border:1px solid #ddd;border-radius:6px" placeholder="0=不限" />
                <button class="btn-o" :disabled="savingLimit" @click="saveTokenLimit">保存</button>
                <span>{{ usage.dailyTokenLimit ? '当前 ' + fmtNum(usage.dailyTokenLimit) : '不限' }}</span>
              </div>
              <div class="stat-sub" v-if="usage.resumeAnalysisUnknownTokens">简历分析 {{ usage.resumeAnalysisUnknownTokens }} 次 token 未计入（模型未返回用量）</div>
            </div>
            <div class="stat">
              <div class="stat-top"><span>今日费用</span><span class="pill gray">预估</span></div>
              <div class="stat-num">—</div>
              <div class="stat-sub">未配置模型单价，暂不估算费用</div>
            </div>
            <div class="stat">
              <div class="stat-top"><span>AI 调用成功率</span></div>
              <div class="stat-num">{{ usage.todaySuccessRate != null ? usage.todaySuccessRate : '—' }}<small v-if="usage.todaySuccessRate != null">%</small></div>
              <div class="stat-sub" v-if="usage.totalCalls">今日共 {{ fmtNum(usage.todayCalls) }} 次 · 失败 <span class="orange">{{ usage.todayFailed ?? 0 }} 次</span></div>
              <div class="stat-sub" v-else>埋点上线后统计，暂无数据</div>
            </div>
            <div class="stat">
              <div class="stat-top"><span>平均响应时间</span></div>
              <div class="stat-num">{{ usage.totalCalls ? (usage.todayAvgMs / 1000).toFixed(2) : '—' }}<small v-if="usage.totalCalls"> 秒</small></div>
              <div class="stat-sub" v-if="usage.totalCalls && usage.yesterdayAvgMs">较昨日 <span :class="usage.todayAvgMs > usage.yesterdayAvgMs ? 'orange' : 'green'">{{ usage.todayAvgMs > usage.yesterdayAvgMs ? '慢' : '快' }} {{ Math.abs((usage.todayAvgMs - usage.yesterdayAvgMs) / 1000).toFixed(2) }} 秒</span></div>
              <div class="stat-sub" v-else-if="usage.totalCalls">今日 AI 调用平均耗时</div>
              <div class="stat-sub" v-else>埋点上线后统计，暂无数据</div>
            </div>
          </div>

          <div class="grid-health">
          <section class="card">
            <div class="card-head">
              <div><h2>系统健康</h2><p>绿灯正常 · 黄灯缓慢 · 红灯故障</p></div>
              <button class="btn-o" @click="loadHealth">重新检测</button>
            </div>
            <div v-for="h in health" :key="h.name" class="health-row">
              <span class="lamp" :class="lampClass(h.state)"></span>
              <div class="health-main">
                <div class="health-name">{{ h.name }} <span class="pill" :class="pillClass(h.state)">{{ healthStateLabel(h) }}</span></div>
                <div class="health-desc">{{ healthDesc(h) }}</div>
              </div>
              <div class="health-ms">
                <b>{{ h.durationMs != null ? h.durationMs + ' ms' : '-' }}</b>
                <span>响应时间</span>
              </div>
            </div>
            <p v-if="!health.length" class="empty">健康检测加载中…</p>
          </section>

          <section class="card">
              <div class="card-head">
                <div><h2>近 7 天用量</h2><p>柱高为当日总量，今天为描边柱</p></div>
                <div class="seg">
                  <button :class="{ on: chartMode === 'tokens' }" @click="chartMode = 'tokens'">Token</button>
                  <button :class="{ on: chartMode === 'calls' }" @click="chartMode = 'calls'">调用</button>
                </div>
              </div>
              <div v-if="weekBars.length" class="bars">
                <div v-for="d in weekBars" :key="d.day" class="bar">
                  <span class="bar-val">{{ fmtShort(d.value) }}</span>
                  <i :class="{ today: d.today }" :style="{ height: d.height + 'px' }"></i>
                  <span class="bar-day" :class="{ today: d.today }">{{ d.label }}</span>
                </div>
              </div>
              <p v-else class="empty">埋点上线后统计，暂无数据</p>
            </section>
          </div>

          <div class="grid-todo">
          <section class="card">
            <div class="card-head">
              <div><h2>需要处理</h2><p>系统规则自动检测，处理完自动消失</p></div>
              <span v-if="todoCount" class="pill red">{{ todoCount }} 项待处理</span><span v-else class="pill green">全部处理完</span>
            </div>
            <div v-for="hu in heavyUsers" :key="hu.username" class="todo">
              <span class="todo-icon red">⚠</span>
              <div class="todo-main">
                <div class="todo-title">用户 {{ hu.username || '未知' }} 今日调用 {{ hu.calls }} 次 <span class="pill red">疑似刷量</span></div>
                <p>消耗 Token 约 {{ fmtNum(hu.tokens) }}。建议先禁用，再核查是否为脚本调用。</p>
                <div class="todo-rule">规则：单用户日调用 &gt; 200 次</div>
                <button class="btn-b" @click="tab = 'users'; userQuery = hu.username || ''; appliedQuery = hu.username || ''">去处理</button>
              </div>
            </div>
            <div v-if="parseFailed.length" class="todo">
              <span class="todo-icon orange">⚠</span>
              <div class="todo-main">
                <div class="todo-title">{{ parseFailed.length }} 份简历解析失败 <span class="pill orange">解析失败</span></div>
                <p>{{ parseFailed.map(f => `${f.filename || '未命名'}（${f.username || '未知用户'}）`).join('、') }}</p>
                <div class="todo-rule">规则：解析失败进入清单</div>
                <button class="btn-o" @click="showError(parseFailed[0])">看原因</button>
              </div>
            </div>
            <p v-if="!todoCount" class="empty">全部处理完，暂无待处理事项</p>
          </section>
          <section class="card">
              <div class="card-head"><div><h2>调用场景占比</h2><p>今日调用按功能拆分</p></div></div>
              <template v-if="usage.byScene?.length">
                <div class="seg-bar">
                  <span v-for="(s, i) in usage.byScene" :key="s.scene" :style="{ width: sceneShare(s) + '%', background: sceneColors[i % 4] }"></span>
                </div>
                <div v-for="(s, i) in usage.byScene" :key="s.scene" class="scene-row">
                  <span class="scene-dot" :style="{ background: sceneColors[i % 4] }"></span>
                  <span class="scene-name">{{ sceneLabel(s.scene) }}</span>
                  <span class="scene-calls">{{ s.calls }} 次</span>
                  <b>{{ sceneShare(s).toFixed(0) }}%</b>
                </div>
              </template>
              <p v-else class="empty">埋点上线后统计，暂无数据</p>
            </section>
          </div>

          <section class="card">
            <div class="card-head"><div><h2>最近面试记录</h2><p>全站最近的面试场次</p></div></div>
            <div class="table-wrap">
              <table>
                <thead><tr><th>用户</th><th>类型</th><th>状态</th><th>消息</th><th>评分</th><th>时间</th></tr></thead>
                <tbody>
                  <tr v-for="r in records.slice(0, 8)" :key="r.id">
                    <td>{{ r.username || '-' }}</td><td>{{ typeLabel(r.type) }}</td>
                    <td><span class="pill" :class="r.status === 'FINISHED' ? 'green' : 'gray'">{{ r.status === 'FINISHED' ? '已完成' : '进行中' }}</span></td>
                    <td>{{ r.messages }}</td><td>{{ r.score ?? '-' }}</td><td>{{ fmtTime(r.time) }}</td>
                  </tr>
                  <tr v-if="!records.length"><td colspan="6" class="empty">暂无面试记录</td></tr>
                </tbody>
              </table>
            </div>
          </section>
        </template>

        <!-- 用户管理 -->
        <template v-if="tab === 'users'">
          <div class="page-head">
            <div>
              <h1>用户管理</h1>
              <p>禁用保留数据，删除才清数据。用量异常的先禁用再核查。</p>
              <span class="pill gray count-pill">共 {{ users.length }} 个用户</span>
            </div>
            <button class="btn-b" @click="openCreateUser">+ 新增用户</button>
          </div>
          <div v-if="showCreateUser" class="modal-mask" @click.self="showCreateUser = false">
            <div class="modal">
              <h3>新增用户</h3>
              <p class="modal-sub">创建后该用户可用账号和初始密码登录。</p>
              <label class="form-label">昵称<input v-model="newUser.username" placeholder="如：张三" /></label>
              <label class="form-label">账号<input v-model="newUser.userAccount" placeholder="登录账号，唯一" autocomplete="off" /></label>
              <label class="form-label">初始密码<input v-model="newUser.password" type="password" placeholder="至少 8 位" autocomplete="new-password" /></label>
              <label class="form-label">角色
                <select v-model="newUser.role">
                  <option value="USER">普通用户</option>
                  <option value="ADMIN">管理员</option>
                </select>
              </label>
              <div class="modal-foot">
                <button class="btn-o" @click="showCreateUser = false">取消</button>
                <button class="btn-b" :disabled="creatingUser" @click="createUser">{{ creatingUser ? '创建中…' : '创建用户' }}</button>
              </div>
            </div>
          </div>
          <section class="card search-card">
            <label>关键词</label>
            <input v-model="userQuery" placeholder="用户名 / 账号" @keyup.enter="appliedQuery = userQuery" />
            <label>状态</label>
            <select v-model="statusFilter">
              <option value="">全部</option><option value="ENABLED">正常</option><option value="DISABLED">已禁用</option>
            </select>
            <button class="btn-b" @click="appliedQuery = userQuery">搜索</button>
            <button class="btn-o" @click="userQuery = ''; appliedQuery = ''; statusFilter = ''">重置</button>
          </section>
          <section class="card table-card">
            <div class="table-wrap">
              <table class="user-table">
                <thead><tr><th>用户</th><th>角色</th><th>状态</th><th>今日用量</th><th>面试/消息</th><th>操作</th></tr></thead>
                <tbody>
                  <tr v-for="u in filteredUsers" :key="u.id">
                    <td data-label="用户"><div class="user-cell">
                      <span class="avatar" :class="{ gray: u.status === 'DISABLED' }">{{ (u.username || '?').slice(0, 1).toUpperCase() }}</span>
                      <span><b>{{ u.username }}</b> <span v-if="u.todayAiCalls > 200" class="pill red">用量异常</span>
                      <span class="user-account">{{ u.userAccount }}</span></span>
                    </div></td>
                    <td data-label="角色"><span class="pill" :class="u.role === 'ADMIN' ? 'black' : 'gray'">{{ u.role === 'ADMIN' ? '管理员' : '普通用户' }}</span></td>
                    <td data-label="状态"><span class="pill" :class="u.status === 'DISABLED' ? 'gray' : 'green'">{{ u.status === 'DISABLED' ? '已禁用' : '正常' }}</span></td>
                    <td data-label="今日用量"><b>{{ u.todayAiCalls }} 次</b> <span class="field-sub">{{ fmtShort(u.todayTokens || 0) }} Token</span>
                      <div class="usage-bar"><i :class="{ red: u.todayAiCalls > 200 }" :style="{ width: usagePct(u) + '%' }"></i></div></td>
                    <td data-label="面试/消息">{{ u.interviewCount }} / {{ u.messageCount }}<span class="field-sub"> · 简历{{ u.hasResume ? '有' : '无' }}</span></td>
                    <td data-label="操作">
                      <span v-if="u.role === 'ADMIN'" class="field-sub">管理员不可操作</span>
                      <span v-else class="ops">
                        <button class="btn-o sm" @click="toggleStatus(u)">{{ u.status === 'DISABLED' ? '启用' : '禁用' }}</button>
                        <button class="btn-o sm" @click="resetPassword(u)">重置密码</button>
                        <button class="btn-d sm" @click="deleteUser(u)">删除</button>
                      </span>
                    </td>
                  </tr>
                  <tr v-if="!filteredUsers.length"><td colspan="6" class="empty">无结果</td></tr>
                </tbody>
              </table>
            </div>
            <div class="pager"><span>显示 {{ filteredUsers.length }} / 共 {{ users.length }} 个用户</span><span class="page-num on">1</span></div>
          </section>
        </template>

        <!-- 知识库管理 -->
        <template v-if="tab === 'docs'">
          <div class="page-head">
            <div>
              <h1>知识库管理</h1>
              <p>面试题与参考资料的向量库。共 {{ docs.length }} 篇 · {{ totalChunks ?? '-' }} 段。</p>
            </div>
            <button class="btn-b" @click="phase2('上传文档')">↑ 上传文档</button>
          </div>
          <section class="card">
            <div class="card-head"><div><h2>测试检索</h2><p>输入一个面试问题，看会命中哪些片段、相似度多少</p></div></div>
            <div class="search-row">
              <input v-model="searchQuery" placeholder="输入测试问题，如：Redis 缓存穿透怎么解决" @keyup.enter="testSearch" />
              <button class="btn-b" :disabled="searching" @click="testSearch">{{ searching ? '检索中…' : '测试检索' }}</button>
            </div>
            <div v-if="searchResults !== null" class="search-result">
              <b>命中 {{ searchResults.length }} 段</b>
              <div v-for="(r, i) in searchResults" :key="i" class="hit">
                <span class="hit-score"><b>{{ r.score != null ? Number(r.score).toFixed(2) : '-' }}</b><small>相似度</small></span>
                <span><b class="hit-source">{{ r.source || '未知来源' }}</b><p>{{ cleanHit(r.content) }}</p></span>
              </div>
              <p v-if="!searchResults.length" class="empty">没有命中片段</p>
            </div>
          </section>
          <div class="doc-grid">
            <section v-for="d in docs" :key="d.name" class="card doc-card">
              <div class="doc-head">
                <span class="md-icon">MD</span>
                <div>
                  <div class="doc-name">{{ d.name }}</div>
                  <div class="field-sub">{{ (d.size / 1024).toFixed(1) }} KB</div>
                </div>
              </div>
              <div class="doc-inner">
                <div><b>{{ d.chunks ?? '—' }}</b><span>切分段数</span></div>
                <div><b>{{ d.chunks ?? '—' }}</b><span>已入库向量</span></div>
                <span class="pill" :class="d.chunks ? 'green' : 'gray'">{{ d.chunks ? '已入库' : '未聚合' }}</span>
              </div>
              <div class="ops">
                <button class="btn-o" @click="phase2('停用文档')">停用</button>
                <button class="btn-d" @click="phase2('删除文档')">删除</button>
              </div>
            </section>
          </div>
        </template>

        <!-- 提示词配置 -->
        <template v-if="tab === 'prompts'">
          <div class="page-head">
            <div>
              <h1>提示词配置</h1>
              <p>改完先试跑一条，确认没问题再保存。保存生成新版本，可随时回滚。</p>
            </div>
          </div>
          <section class="card tab-card">
            <button v-for="p in promptTabs" :key="p.key" :class="{ on: promptKey === p.key }" @click="switchPrompt(p.key)">{{ p.label }}</button>
          </section>

          <div class="prompt-layout">
          <section class="card">
            <span class="version-badge">当前 v{{ currentPrompt.version }}</span>
            <div class="prompt-meta">{{ currentPrompt.updatedBy ? `由 ${currentPrompt.updatedBy} 于 ${fmtPromptTime(currentPrompt.updatedTime)} 修改` : '系统默认' }} · 保存后对所有用户立即生效</div>

            <template v-if="promptKey !== 'scoring_rule'">
              <textarea v-model="promptText" rows="10"></textarea>
              <div v-if="testResult" class="test-result">试跑结果：{{ testResult }}</div>
              <div class="prompt-foot">
                <span class="field-sub">共 {{ promptText.length }} 字</span>
                <span class="ops">
                  <button class="btn-o" @click="resetPrompt">恢复默认</button>
                  <button class="btn-o" :disabled="testing" @click="testPrompt">{{ testing ? '试跑中…' : '▶ 试跑一条' }}</button>
                  <button class="btn-b" @click="savePrompt">保存</button>
                </span>
              </div>
            </template>
            <template v-else>
              <div class="scoring">
                <label>完成度权重 <input v-model.number="scoring.completionWeight" type="number" min="0" max="100" /> %</label>
                <label>只答1题最高 <input v-model.number="scoring.singleAnswerCap" type="number" min="0" max="100" /> 分</label>
                <label>期望答题数 <input v-model.number="scoring.expectedAnswers" type="number" min="1" max="30" /> 题</label>
                <label class="check"><input v-model="scoring.noAnswerNoReport" type="checkbox" /> 没答不生成报告</label>
                <p class="field-sub">算例：AI 质量分 90、只答 1 题 → 最终 {{ scoringExample }} 分（{{ scoringCapped ? '封顶生效，不再少答高分' : '未触发封顶' }}）</p>
              </div>
              <div class="prompt-foot">
                <span class="field-sub">评分规则</span>
                <span class="ops">
                  <button class="btn-o" @click="resetPrompt">恢复默认</button>
                  <button class="btn-b" @click="savePrompt">保存</button>
                </span>
              </div>
            </template>
          </section>

          <section class="card">
            <div class="card-head"><div><h2>历史版本</h2><p>每次保存生成一个版本</p></div></div>
            <div v-for="v in versions" :key="v.id" class="version-row">
              <div>
                <b>v{{ v.version }}</b>
                <span v-if="v.version === currentPrompt.version" class="pill green">生效中</span>
                <div class="field-sub">{{ v.updatedBy || '-' }} · {{ fmtPromptTime(v.createdTime) }}</div>
                <p class="version-content">{{ versionText(v) }}</p>
              </div>
              <button v-if="v.version !== currentPrompt.version" class="btn-o" @click="rollback(v)">回滚到此版</button>
            </div>
            <p v-if="!versions.length" class="empty">暂无历史版本（保存一次后生成）</p>
          </section>
          </div>
        </template>
      </div>
    </main>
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
  { key: 'home', label: '首页', icon: 'M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z' },
  { key: 'users', label: '用户管理', icon: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75' },
  { key: 'docs', label: '知识库管理', icon: 'M4 19.5A2.5 2.5 0 0 1 6.5 17H20V2H6.5A2.5 2.5 0 0 0 4 4.5v15zM4 19.5A2.5 2.5 0 0 0 6.5 22H20v-5' },
  { key: 'prompts', label: '提示词配置', icon: 'M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z' }
]
const currentLabel = computed(() => tabs.find(t => t.key === tab.value)?.label || '')

const stats = ref<any>({})
const health = ref<any[]>([])
const parseFailed = ref<any[]>([])
const usage = ref<any>({ byScene: [], last7Days: [] })
const tokenLimitInput = ref<number>(0)
const savingLimit = ref(false)
async function saveTokenLimit() { savingLimit.value = true; try { const r: any = await unwrap(http.put('/admin/token-limit', { dailyLimit: Number(tokenLimitInput.value) || 0 })); usage.value.dailyTokenLimit = r.dailyTokenLimit; ElMessage.success('每日上限已保存') } catch (e) { ElMessage.error(e instanceof Error ? e.message : '保存失败') } finally { savingLimit.value = false } }
const records = ref<any[]>([])
const users = ref<any[]>([])
const docs = ref<any[]>([])
const totalChunks = ref<any>(null)
const prompts = ref<any[]>([])

const heavyUsers = computed(() => usage.value.heavyUsers ?? [])
const todoCount = computed(() => parseFailed.value.length + heavyUsers.value.length)
const chartMode = ref('tokens')
const statusFilter = ref('')
const todayLabel = new Date().toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', weekday: 'short' })
const tokenDelta = computed(() => {
  const y = Number(usage.value.yesterdayTokens) || 0
  const t = Number(usage.value.todayTokens) || 0
  return y > 0 ? (t - y) / y * 100 : 0
})
const weekBars = computed(() => {
  const rows = usage.value.last7Days ?? []
  if (!rows.length) return []
  const today = new Date()
  const out = []
  for (let i = 6; i >= 0; i--) {
    const d = new Date(today); d.setDate(today.getDate() - i)
    const key = `${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
    const row = rows.find((r: any) => r.day === key)
    out.push({ day: key, label: i === 0 ? '今天' : '周' + '日一二三四五六'[d.getDay()],
      today: i === 0, value: row ? Number(chartMode.value === 'tokens' ? row.tokens : row.calls) : 0 })
  }
  const max = Math.max(1, ...out.map(o => o.value))
  return out.map(o => ({ ...o, height: Math.max(3, Math.round(o.value / max * 150)) }))
})
function fmtNum(n: any) { return Number(n || 0).toLocaleString('en-US') }
function fmtShort(n: any) {
  const v = Number(n || 0)
  if (v >= 1e6) return (v / 1e6).toFixed(2) + 'M'
  if (v >= 1e3) return Math.round(v / 1e3) + 'K'
  return String(v)
}
function lampClass(state: string) { return state === '正常' ? 'green' : state === '缓慢' ? 'orange' : 'red' }
function pillClass(state: string) { return lampClass(state) }
function healthStateLabel(h: any) { return h.state }
function healthDesc(h: any) {
  const desc: any = { '数据库 PostgreSQL': '用户、简历、面试记录', 'Redis 缓存': '会话与限流计数',
    '向量库 pgvector': `知识库检索 · ${stats.value.documentCount ?? '-'} 篇文档`, '文件存储': '简历原件与导出文件' }
  if (h.name?.startsWith('AI 接口')) return (h.detail || '通义千问真实调用') + (h.cached ? ' · 60秒内缓存' : '')
  return desc[h.name] || h.detail || ''
}
function sceneShare(s: any) {
  const total = (usage.value.byScene ?? []).reduce((a: number, x: any) => a + Number(x.calls), 0)
  return total ? Number(s.calls) / total * 100 : 0
}
function usagePct(u: any) {
  const val = (x: any) => Number(x.todayTokens || 0) || Number(x.todayAiCalls || 0)
  const max = Math.max(0, ...users.value.map(val))
  const v = val(u)
  if (!v || !max) return 0
  return Math.min(100, Math.max(4, v / max * 100))
}
async function loadHealth() {
  try { health.value = (await unwrap(http.get('/admin/health', { params: { force: true } }))) ?? []; ElMessage.success('检测完成') }
  catch (e) { ElMessage.error(e instanceof Error ? e.message : '检测失败') }
}

function fmtTime(t: any) {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 16)
}
// 提示词时间后端为 UTC（无时区后缀），按 UTC 解析后转 Asia/Shanghai 显示
function fmtPromptTime(t: any) {
  if (!t) return '-'
  const s = String(t).trim()
  const iso = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(s) ? s : s.replace(' ', 'T') + 'Z'
  const d = new Date(iso)
  if (isNaN(d.getTime())) return fmtTime(t)
  const parts = new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit', hour12: false
  }).formatToParts(d)
  const get = (type: string) => parts.find(p => p.type === type)?.value || ''
  return `${get('year')}-${get('month')}-${get('day')} ${get('hour')}:${get('minute')}`
}
function typeLabel(t: string) {
  return ({ TECH: '技术面', HR: 'HR面', PRESSURE: '压力面', RELAY: '轮询制' } as any)[t] || t || '-'
}
function sceneLabel(s: string) {
  return ({ interview_stream: '面试', interview_report: '面试报告', resume_analysis: '简历分析', resume_rewrite: 'AI改写', question_pool: '题库生成', rag_keyword: '关键词提取', prompt_test: '提示词试跑' } as any)[s] || s
}
const sceneColors = ['#141414', '#5A5A5A', '#9A9A9A', '#D9D9D9']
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
  (!appliedQuery.value || (u.username + u.userAccount).includes(appliedQuery.value)) &&
  (!statusFilter.value || (u.status || 'ENABLED') === statusFilter.value)))

async function confirmAction(message: string, action: () => Promise<any>, done: string, after?: () => void) {
  try {
    await ElMessageBox.confirm(message, '确认操作', { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  try {
    await action()
    after?.()
    ElMessage.success(done)
    await load()
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '操作失败') }
}
const toggleStatus = (u: any) => {
  const target = u.status === 'DISABLED' ? 'ENABLED' : 'DISABLED'
  return confirmAction(
    target === 'ENABLED' ? `启用用户 ${u.username}？` : `禁用用户 ${u.username}？禁用后该用户不能登录，数据保留。`,
    () => unwrap(http.patch(`/admin/users/${u.id}/status`, { status: target })),
    target === 'ENABLED' ? '已启用' : '已禁用',
    () => { u.status = target })
}
async function resetPassword(u: any) {
  try {
    await ElMessageBox.confirm(`重置 ${u.username} 的密码？将生成随机新密码，旧登录立即失效。`, '确认操作', { confirmButtonText: '确认重置', cancelButtonText: '取消', type: 'warning' })
    const data: any = await unwrap(http.post(`/admin/users/${u.id}/reset-password`))
    await ElMessageBox.alert(`新密码：${data.newPassword}\n请告知用户并提醒登录后妥善保管，此密码只显示一次。`, '密码已重置', { confirmButtonText: '知道了' })
  } catch (e: any) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e instanceof Error ? e.message : '操作失败') }
}
const showCreateUser = ref(false)
const creatingUser = ref(false)
const newUser = ref({ username: '', userAccount: '', password: '', role: 'USER' })
function openCreateUser() {
  newUser.value = { username: '', userAccount: '', password: '', role: 'USER' }
  showCreateUser.value = true
}
async function createUser() {
  const f = newUser.value
  if (!f.username.trim()) { ElMessage.warning('请填写昵称'); return }
  if (!f.userAccount.trim()) { ElMessage.warning('请填写账号'); return }
  if (f.password.length < 8) { ElMessage.warning('初始密码至少 8 位'); return }
  creatingUser.value = true
  try {
    await unwrap(http.post('/admin/users', {
      username: f.username.trim(), userAccount: f.userAccount.trim(), password: f.password, role: f.role
    }))
    showCreateUser.value = false
    ElMessage.success('用户已创建')
    await load()
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '创建失败') }
  finally { creatingUser.value = false }
}
const deleteUser = (u: any) => confirmAction(
  `删除用户 ${u.username}？账号删除不可恢复。`,
  () => unwrap(http.delete(`/admin/users/${u.id}`)), '已删除用户')

// 知识库
function cleanHit(content: any) {
  const keys = 'section_title|section_index|distance|load_time|source|type|title|category|file_name|filename|chunk_index|doc_id|id'
  let text = String(content || '')
  // 去掉整行元数据
  text = text.split('\n').filter(line => !new RegExp(`^\\s*(${keys})\\s*[:：]`).test(line)).join('\n')
  // 去掉行首连续的 key: value 元数据前缀
  const prefix = new RegExp(`^\\s*(${keys})\\s*[:：]\\s*\\S+(\\s+|$)`)
  while (prefix.test(text)) text = text.replace(prefix, '')
  // 剥离 Markdown 残留：表格分隔行/表格符号、标题、加粗/斜体、代码、链接、引用、列表、分隔线
  text = text.split('\n').map(line => {
    let l = line.trim()
    if (/^\|?[\s:|-]+\|?$/.test(l) && l.includes('-')) return '' // 表格分隔行 |---|---|
    if (/^(-{3,}|\*{3,}|_{3,})$/.test(l)) return '' // 分隔线
    if (l.includes('|')) l = l.replace(/^\||\|$/g, '').split('|').map(c => c.trim()).filter(Boolean).join(' ')
    l = l.replace(/^#{1,6}\s+/, '') // 标题
      .replace(/^>\s?/, '') // 引用
      .replace(/^([-*+]|\d+[.)])\s+/, '') // 列表
      .replace(/!\[([^\]]*)\]\([^)]*\)/g, '$1') // 图片
      .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1') // 链接
      .replace(/(\*\*|__)(.*?)\1/g, '$2') // 加粗
      .replace(/(\*|_)([^*_]+)\1/g, '$2') // 斜体
      .replace(/~~(.*?)~~/g, '$1') // 删除线
      .replace(/`([^`]*)`/g, '$1') // 行内代码
      .replace(/\|/g, ' ')
    return l
  }).filter(Boolean).join(' ')
  return text.replace(/\s+/g, ' ').trim() || '（无正文）'
}
const searchQuery = ref('')
const searching = ref(false)
const searchResults = ref<any[] | null>(null)
async function testSearch() {
  if (!searchQuery.value.trim()) { ElMessage.warning('先输入测试问题'); return }
  searching.value = true
  try {
    searchResults.value = (await unwrap(http.post('/admin/documents/search-test', { query: searchQuery.value.trim() }))) ?? []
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
const versions = ref<any[]>([])

const currentPrompt = computed(() => prompts.value.find(p => p.key === promptKey.value) || { version: 1 })
const scoringExampleRaw = computed(() => {
  const w = scoring.value.completionWeight / 100
  const completion = 100 / Math.max(1, scoring.value.expectedAnswers)
  return Math.round(90 * (1 - w) + completion * w)
})
const scoringExample = computed(() => Math.min(scoringExampleRaw.value, scoring.value.singleAnswerCap))
const scoringCapped = computed(() => scoringExampleRaw.value > scoring.value.singleAnswerCap)
function applyPrompt() {
  const p = currentPrompt.value
  if (promptKey.value === 'scoring_rule') {
    try { scoring.value = { ...scoring.value, ...JSON.parse(p.content || '{}') } } catch { /* 用默认 */ }
  } else {
    promptText.value = p.content || ''
  }
  testResult.value = ''
}
function switchPrompt(key: string) { promptKey.value = key; applyPrompt(); openHistory() }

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
function versionText(v: any) {
  if (promptKey.value !== 'scoring_rule') return v.content
  try {
    const o = JSON.parse(v.content || '{}')
    const parts: string[] = []
    if (Array.isArray(o.dimensions)) parts.push(o.dimensions.map((d: any) => `${d.name} ${d.weight}`).join(' · '))
    if (o.completionWeight != null) parts.push(`完成度权重 ${o.completionWeight}%`)
    if (o.singleAnswerCap != null) parts.push(`只答1题最高 ${o.singleAnswerCap} 分`)
    if (o.expectedAnswers != null) parts.push(`期望答题数 ${o.expectedAnswers} 题`)
    if (o.noAnswerNoReport != null) parts.push(o.noAnswerNoReport ? '没答不生成报告' : '没答也生成报告')
    if (o.passLine != null) parts.push(`合格线 ${o.passLine}`)
    return parts.length ? parts.join(' · ') : '评分规则（旧版格式）'
  } catch { return v.content }
}
async function openHistory() {
  try { versions.value = (await unwrap(http.get(`/admin/prompts/${promptKey.value}/versions`))) ?? [] }
  catch { versions.value = [] }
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
    openHistory()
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
  // 单项失败时保留旧数据，避免列表被清空（禁用/启用后刷新不丢状态）
  if (s.status === 'fulfilled') stats.value = s.value ?? {}
  if (h.status === 'fulfilled') health.value = h.value ?? []
  if (t.status === 'fulfilled') parseFailed.value = t.value?.parseFailed ?? []
  if (u.status === 'fulfilled') { usage.value = u.value ?? { byScene: [], last7Days: [] }; tokenLimitInput.value = Number(usage.value.dailyTokenLimit) || 0 }
  if (r.status === 'fulfilled') records.value = r.value ?? []
  if (us.status === 'fulfilled') users.value = us.value ?? []
  if (d.status === 'fulfilled') { docs.value = d.value?.documents ?? []; totalChunks.value = d.value?.totalChunks ?? null }
  if (p.status === 'fulfilled') prompts.value = p.value ?? []
  applyPrompt()
  openHistory()
  return [s, h, t, u, r, us, d, p].filter(x => x.status === 'fulfilled').length
}
const refreshing = ref(false)
async function refreshData() {
  if (refreshing.value) return
  refreshing.value = true
  try {
    const ok = await load()
    if (ok) ElMessage.success('数据已刷新')
    else ElMessage.error('刷新失败，请稍后再试')
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '刷新失败') }
  finally { refreshing.value = false }
}
async function logout() { await auth.logout(); location.href = '/login' }
onMounted(load)
</script>
<style scoped>
.admin { display: flex; min-height: 100vh; background: #f4f4f3; color: #171717; font-size: 14px; line-height: 1.55;
  font-family: "PingFang SC", "Microsoft YaHei", -apple-system, sans-serif; }
aside { width: 224px; background: #141414; color: #ededed; padding: 14px 12px; flex-shrink: 0;
  display: flex; flex-direction: column; position: sticky; top: 0; height: 100vh; box-sizing: border-box; }
.brand { display: flex; align-items: center; gap: 10px; padding: 4px 8px 18px; }
.logo { width: 32px; height: 32px; background: #fff; color: #111; border-radius: 7px;
  display: grid; place-items: center; font-size: 17px; font-weight: 800; }
.brand b { font-size: 16px; display: block; line-height: 1.2; }
.brand small { color: #8a8a8a; font-size: 11px; letter-spacing: .14em; }
.nav-label { font-size: 11px; color: #777; letter-spacing: .12em; padding: 2px 12px 8px; }
nav { display: grid; gap: 3px; }
nav button { background: none; border: none; color: #d8d8d8; font: inherit; font-size: 14px;
  display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 6px; cursor: pointer; text-align: left; }
nav button svg { width: 17px; height: 17px; flex-shrink: 0; }
nav button:hover { background: #232323; }
nav button.on { background: #fff; color: #111; font-weight: 700; }
.menu-badge { margin-left: auto; background: #dc2626; color: #fff; min-width: 19px; height: 19px; border-radius: 10px;
  display: grid; place-items: center; font-size: 11.5px; font-weight: 700; padding: 0 5px; }
nav button.on .menu-badge { background: #111; }
.admin-box { margin-top: auto; display: flex; align-items: center; gap: 10px; padding: 14px 8px 4px; border-top: 1px solid #2a2a2a; }
.admin-avatar { width: 28px; height: 28px; border-radius: 50%; background: #fff; color: #111;
  display: grid; place-items: center; font-size: 13px; font-weight: 700; flex-shrink: 0; }
.admin-info { flex: 1; min-width: 0; }
.admin-box b { font-size: 13.5px; display: block; line-height: 1.25; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.admin-box small { color: #8a8a8a; font-size: 11.5px; display: block; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.logout { margin-left: auto; background: none; border: none; color: #8a8a8a; font: inherit; font-size: 12.5px; cursor: pointer; padding: 6px; white-space: nowrap; flex-shrink: 0; }
main { flex: 1; min-width: 0; }
.crumb { height: 58px; box-sizing: border-box; background: #fff; border-bottom: 1px solid #e6e6e3; padding: 0 28px;
  display: flex; justify-content: space-between; align-items: center; position: sticky; top: 0; z-index: 20; font-size: 13.5px; }
.crumb-path { color: #8a8a8a; } .crumb-path b { color: #171717; }
.env { border: 1px solid #d9d9d6; border-radius: 999px; padding: 5px 13px; font-size: 12.5px;
  display: inline-flex; align-items: center; gap: 7px; color: #525252; }
.env i { width: 7px; height: 7px; border-radius: 50%; background: #16a34a; display: inline-block; }
.content { padding: 24px 28px 40px; max-width: 1440px; margin: 0 auto; display: grid; gap: 16px; align-content: start;
  animation: fade .18s ease; }
@keyframes fade { from { opacity: 0; transform: translateY(4px); } }
.page-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; }
.page-head h1 { font-size: 21px; font-weight: 700; margin: 0 0 4px; }
.page-head p { margin: 0; color: #8a8a8a; font-size: 13px; }
.count-pill { margin-top: 10px; display: inline-block; }
.card { background: #fff; border: 1px solid #e6e6e3; border-radius: 8px; padding: 20px; }
.card-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 14px; margin-bottom: 6px; }
.card-head h2 { font-size: 15px; font-weight: 700; margin: 0 0 3px; }
.card-head p { margin: 0; color: #8a8a8a; font-size: 12.5px; }
.grid4 { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }
.grid-health { display: grid; grid-template-columns: 1fr 1.55fr; gap: 16px; align-items: start; }
.grid-todo { display: grid; grid-template-columns: 1.55fr 1fr; gap: 16px; align-items: start; }
.stat { background: #fff; border: 1px solid #e6e6e3; border-radius: 8px; padding: 18px 20px; }
.stat-top { display: flex; justify-content: space-between; align-items: center; color: #8a8a8a; font-size: 13px; }
.stat-num { font-size: 30px; font-weight: 800; margin: 10px 0 6px; font-variant-numeric: tabular-nums; line-height: 1.15; }
.stat-num small { font-size: 15px; font-weight: 600; }
.stat-sub { color: #8a8a8a; font-size: 12.5px; line-height: 1.55; }
.red { color: #dc2626; } .orange { color: #d97706; } .green { color: #16a34a; }
.pill { border-radius: 4px; padding: 2px 8px; font-size: 12px; font-weight: 700; white-space: nowrap; }
.pill.gray { background: #f0f0ee; color: #525252; }
.pill.green { background: #e9f7ee; color: #16a34a; }
.pill.red { background: #fdecec; color: #dc2626; }
.pill.orange { background: #fdf3e0; color: #d97706; }
.pill.black { background: #111; color: #fff; }
.btn-b, .btn-o, .btn-d { height: 36px; box-sizing: border-box; display: inline-flex; align-items: center;
  border-radius: 4px; padding: 0 14px; font-size: 13px; cursor: pointer; font: inherit; white-space: nowrap; background: #fff; }
.btn-b { background: #111; color: #fff; border: 1px solid #111; font-weight: 700; }
.btn-b:hover { background: #333; }
.btn-o { border: 1px solid #d9d9d6; color: #171717; }
.btn-o:hover { border-color: #111; }
.btn-d { color: #dc2626; border: 1px solid #f3c2c2; }
.btn-b.sm, .btn-o.sm, .btn-d.sm { height: 32px; padding: 0 12px; font-size: 12.5px; }
.btn-b:disabled, .btn-o:disabled { opacity: .55; cursor: default; }
.health-row { display: flex; align-items: center; gap: 13px; padding: 13px 2px; border-top: 1px solid #f0f0ee; }
.health-row:first-of-type { border-top: none; }
.lamp { width: 16px; height: 16px; border-radius: 50%; flex-shrink: 0; margin: 0 4px; }
.lamp.green { background: #16a34a; box-shadow: 0 0 0 4px #e9f7ee; }
.lamp.orange { background: #f59e0b; box-shadow: 0 0 0 4px #fdf3e0; animation: pulse 1.6s infinite; }
.lamp.red { background: #dc2626; box-shadow: 0 0 0 4px #fdecec; }
@keyframes pulse { 50% { box-shadow: 0 0 0 7px #fdf3e0; } }
.health-main { flex: 1; min-width: 0; }
.health-name { font-weight: 700; display: flex; align-items: center; gap: 9px; flex-wrap: wrap; }
.health-desc { color: #8a8a8a; font-size: 12.5px; margin-top: 2px; }
.health-ms { text-align: right; }
.health-ms b { font-size: 15px; font-family: ui-monospace, Menlo, monospace; display: block; }
.health-ms span { color: #8a8a8a; font-size: 11.5px; }
.seg { display: flex; border: 1px solid #d9d9d6; border-radius: 4px; overflow: hidden; height: 32px; }
.seg button { border: none; background: #fff; font: inherit; font-size: 13px; padding: 0 16px; cursor: pointer; }
.seg button.on { background: #111; color: #fff; font-weight: 700; }
.bars { display: flex; align-items: flex-end; gap: 14px; height: 196px; margin-top: 10px;
  border-bottom: 1px solid #d9d9d6; padding: 0 4px; }
.bar { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; height: 100%; }
.bar-val { font-size: 11.5px; color: #525252; margin-bottom: 6px; font-family: ui-monospace, Menlo, monospace; }
.bar i { display: block; width: 100%; max-width: 52px; background: #111; border-radius: 4px 4px 0 0;
  min-height: 4px; transition: height .5s ease; }
.bar i:hover { background: #444; }
.bar i.today { background: #fff; border: 2px solid #111; border-bottom: none; box-sizing: border-box; }
.bar-day { font-size: 12px; color: #8a8a8a; margin-top: 8px; transform: translateY(26px); }
.bar-day.today { color: #171717; font-weight: 700; }
.bars { margin-bottom: 28px; }
.seg-bar { display: flex; height: 14px; border-radius: 4px; overflow: hidden; margin: 16px 0 6px; background: #eee; }
.seg-bar span { display: block; height: 100%; }
.scene-row { display: flex; align-items: center; gap: 10px; padding: 11px 2px; border-top: 1px solid #f0f0ee; }
.scene-dot { width: 10px; height: 10px; border-radius: 3px; flex-shrink: 0; }
.scene-name { flex: 1; }
.scene-calls { color: #8a8a8a; min-width: 86px; text-align: right; font-variant-numeric: tabular-nums; }
.scene-row b { min-width: 44px; text-align: right; font-variant-numeric: tabular-nums; }
.todo { display: flex; gap: 13px; padding: 16px 2px; border-top: 1px solid #f0f0ee; }
.todo:first-of-type { border-top: none; }
.todo-icon { width: 36px; height: 36px; border-radius: 8px; display: grid; place-items: center; font-size: 17px; flex-shrink: 0; }
.todo-icon.red { background: #fdecec; color: #dc2626; }
.todo-icon.orange { background: #fdf3e0; color: #d97706; }
.todo-main { flex: 1; min-width: 0; }
.todo-title { font-weight: 700; display: flex; align-items: center; gap: 9px; flex-wrap: wrap; }
.todo-main p { color: #525252; font-size: 13px; line-height: 1.6; margin: 6px 0 4px; }
.todo-rule { color: #8a8a8a; font-size: 12px; margin-bottom: 11px; }
.empty { color: #8a8a8a; font-size: 13px; padding: 10px 0 2px; }
.table-card { padding: 0; overflow: hidden; }
.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; font-size: 13.5px; min-width: 760px; }
th { color: #8a8a8a; font-size: 12.5px; font-weight: 600; background: #fafafa; }
th, td { text-align: left; padding: 14px 16px; border-top: 1px solid #f0f0ee; vertical-align: middle; }
thead th { border-top: none; padding: 12px 16px; }
tbody tr:hover { background: #fbfbfa; }
.pager { display: flex; justify-content: space-between; align-items: center; padding: 13px 16px;
  border-top: 1px solid #f0f0ee; color: #8a8a8a; font-size: 12.5px; }
.page-num { width: 32px; height: 32px; display: grid; place-items: center; border-radius: 4px; }
.page-num.on { background: #111; color: #fff; font-weight: 700; }
.search-card { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; padding: 14px 16px; }
.search-card label { font-size: 13.5px; }
.search-card input { width: 210px; }
.search-card input, .search-card select, .search-row input {
  height: 36px; box-sizing: border-box; border: 1px solid #d9d9d6; border-radius: 4px;
  padding: 0 12px; font-size: 13.5px; font: inherit; background: #fff; outline: none; }
.search-card input:focus, .search-card select:focus, .search-row input:focus, textarea:focus {
  border-color: #111; box-shadow: 0 0 0 3px rgba(17,17,17,.08); }
.search-row { display: flex; gap: 10px; margin-top: 12px; }
.search-row input { flex: 1; min-width: 220px; }
.user-cell { display: flex; align-items: center; gap: 11px; }
.avatar { width: 36px; height: 36px; border-radius: 50%; background: #111; color: #fff;
  display: grid; place-items: center; font-size: 14px; font-weight: 700; flex-shrink: 0; }
.avatar.gray { background: #e7e7e4; color: #8a8a8a; }
.user-account { display: block; color: #8a8a8a; font-size: 12.5px; margin-top: 1px; }
.field-sub { color: #8a8a8a; font-size: 12.5px; }
.usage-bar { width: 110px; height: 6px; background: #efefed; border-radius: 3px; margin-top: 7px; }
.usage-bar i { display: block; height: 100%; background: #111; border-radius: 3px; }
.usage-bar i.red { background: #dc2626; }
.ops { display: inline-flex; gap: 7px; flex-wrap: wrap; }
.doc-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
.doc-card { padding: 18px; }
.doc-head { display: flex; align-items: center; gap: 12px; }
.md-icon { width: 38px; height: 38px; border-radius: 8px; background: #111; color: #fff;
  display: grid; place-items: center; font-weight: 800; font-size: 12.5px; flex-shrink: 0; }
.doc-name { font-weight: 700; word-break: break-all; }
.doc-inner { background: #fafafa; border: 1px solid #f0f0ee; border-radius: 6px; padding: 13px 16px;
  display: flex; align-items: center; gap: 36px; margin: 15px 0; }
.doc-inner b { font-size: 18px; display: block; font-variant-numeric: tabular-nums; }
.doc-inner span { color: #8a8a8a; font-size: 12px; }
.search-result { margin-top: 14px; display: grid; gap: 4px; }
.hit { display: flex; gap: 14px; padding: 13px 2px; border-top: 1px solid #f0f0ee; align-items: flex-start; }
.hit-score { width: 64px; flex-shrink: 0; background: #111; color: #fff; border-radius: 6px;
  text-align: center; padding: 8px 0 6px; }
.hit-score b { font-size: 15px; display: block; line-height: 1.2; }
.hit-score small { font-size: 10.5px; color: #bbb; }
.hit-source { font-size: 13px; }
.hit p { color: #525252; margin: 4px 0 0; line-height: 1.65; font-size: 13px; }
.tab-card { display: flex; gap: 4px; flex-wrap: wrap; padding: 8px; }
.tab-card button { border: none; background: none; font: inherit; font-size: 14px; padding: 9px 18px;
  border-radius: 6px; cursor: pointer; color: #333; }
.tab-card button:hover { background: #f4f4f3; }
.tab-card button.on { background: #111; color: #fff; font-weight: 700; }
.prompt-layout { display: grid; grid-template-columns: 1.7fr 1fr; gap: 16px; align-items: start; }
.version-badge { background: #111; color: #fff; border-radius: 4px; padding: 2px 8px; font-size: 12px; font-weight: 700; }
.prompt-meta { color: #8a8a8a; font-size: 12.5px; margin: 11px 0 13px; }
textarea { width: 100%; box-sizing: border-box; min-height: 330px; background: #fcfcfb;
  border: 1px solid #d9d9d6; border-radius: 4px; padding: 12px; font-size: 13.5px; line-height: 1.7;
  font: inherit; resize: vertical; outline: none; }
.prompt-foot { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-top: 14px; flex-wrap: wrap; }
.test-result { margin-top: 14px; border: 1px solid #e6e6e3; border-radius: 6px; overflow: hidden;
  font-size: 13.5px; line-height: 1.7; }
.scoring { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; font-size: 14px; }
.scoring label { background: #fafafa; border: 1px solid #f0f0ee; border-radius: 8px; padding: 18px; font-weight: 700; }
.scoring input[type="number"] { width: 110px; height: 42px; box-sizing: border-box; margin: 10px 6px 0 0;
  border: 1px solid #d9d9d6; border-radius: 4px; padding: 0 10px; font: inherit; font-size: 17px;
  font-weight: 700; text-align: center; outline: none; }
.scoring .check { display: flex; align-items: center; gap: 9px; }
.version-row { display: flex; justify-content: space-between; gap: 14px; padding: 15px 2px; border-top: 1px solid #f0f0ee; }
.version-row:first-of-type { border-top: none; }
.version-row b { font-family: ui-monospace, Menlo, monospace; margin-right: 8px; }
.version-content { color: #8a8a8a; font-size: 12.5px; line-height: 1.6; margin: 6px 0 0; white-space: pre-wrap; word-break: break-all;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.modal-mask { position: fixed; inset: 0; background: rgba(15,15,15,.48); z-index: 50;
  display: grid; place-items: center; padding: 16px; }
.modal { background: #fff; border-radius: 10px; width: 100%; max-width: 460px; padding: 24px; box-sizing: border-box; }
.modal h3 { font-size: 17px; margin: 0 0 4px; }
.modal-sub { color: #8a8a8a; font-size: 13px; margin: 0 0 16px; }
.form-label { display: block; font-size: 13.5px; font-weight: 600; margin-bottom: 13px; }
.form-label input, .form-label select { display: block; width: 100%; box-sizing: border-box; height: 36px; margin-top: 6px;
  border: 1px solid #d9d9d6; border-radius: 4px; padding: 0 12px; font: inherit; font-size: 13.5px; font-weight: 400;
  background: #fff; outline: none; }
.form-label input:focus, .form-label select:focus { border-color: #111; box-shadow: 0 0 0 3px rgba(17,17,17,.08); }
.modal-foot { display: flex; justify-content: flex-end; gap: 10px; margin-top: 18px; }
@media (max-width: 1180px) {
  .grid4 { grid-template-columns: repeat(2, 1fr); }
  .doc-grid { grid-template-columns: repeat(2, 1fr); }
  .grid-health, .grid-todo, .prompt-layout { grid-template-columns: 1fr; }
}
@media (max-width: 820px) {
  .admin { flex-direction: column; }
  aside { width: 100%; height: auto; position: static; padding: 14px 12px 10px; }
  .nav-label, .admin-box { display: none; }
  nav { display: flex; overflow-x: auto; }
  nav button { white-space: nowrap; }
  .content { padding: 18px 16px 32px; }
  .crumb { padding: 0 16px; }
  .doc-grid, .scoring { grid-template-columns: 1fr; }
  table, tbody, tr, td { display: block; min-width: 0; }
  thead { display: none; }
  td { border-top: none; padding: 8px 16px; }
  td::before { content: attr(data-label); display: block; color: #8a8a8a; font-size: 12px; margin-bottom: 4px; }
  tr { border-top: 1px solid #f0f0ee; padding: 8px 0; }
}
@media (max-width: 480px) {
  .grid4 { gap: 10px; }
  .stat-num { font-size: 22px; }
  .bars { gap: 7px; }
  .search-card input { width: 100%; }
}
</style>

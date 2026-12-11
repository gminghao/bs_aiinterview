<template>
  <el-container class="layout">
    <div v-if="mobileOpen" class="backdrop" @click="mobileOpen = false" />
    <el-aside class="sidebar" :class="{ 'sidebar-open': mobileOpen }" :width="collapsed ? '64px' : '232px'">
      <div class="brand" @click="goHome">
        <span class="brand-mark">AI</span>
        <span v-if="!collapsed" class="brand-name">面试助手</span>
      </div>
      <el-menu :default-active="$route.path" router :collapse="collapsed" class="menu" @select="mobileOpen = false">
        <el-menu-item index="/"><el-icon><House /></el-icon><span>控制中心</span></el-menu-item>
        <el-menu-item index="/resume"><el-icon><Document /></el-icon><span>简历</span></el-menu-item>
        <el-menu-item index="/interview"><el-icon><ChatDotRound /></el-icon><span>模拟面试</span></el-menu-item>
        <el-menu-item index="/topics"><el-icon><List /></el-icon><span>技术点</span></el-menu-item>
        <el-menu-item index="/topics/stats"><el-icon><PieChart /></el-icon><span>技术点统计</span></el-menu-item>
        <el-menu-item index="/mistakes"><el-icon><Notebook /></el-icon><span>错题本</span></el-menu-item>
      </el-menu>
      <div class="sidebar-foot" v-if="!collapsed">
        <p>隐私提示：简历与面试记录保存在服务端数据库，密钥由环境变量管理，不写入前端代码。</p>
      </div>
    </el-aside>
    <el-container class="main">
      <el-header class="topbar">
        <el-button text @click="toggleSidebar" class="collapse-btn" aria-label="打开或收起侧边栏">☰</el-button>
        <span class="topbar-title">从简历到面试，一条清晰的准备线</span>
        <span class="spacer" />
        <span class="user">{{ auth.username || '未登录' }}</span>
        <el-button text type="danger" @click="onLogout">退出</el-button>
      </el-header>
      <el-main class="content"><router-view /></el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { House, Document, ChatDotRound, List, PieChart, Notebook } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const collapsed = ref(false)
const mobileOpen = ref(false)
const isMobile = ref(false)
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

function syncMobile() {
  isMobile.value = window.matchMedia('(max-width: 768px)').matches
  if (!isMobile.value) mobileOpen.value = false
  // 移动端抽屉始终展开文字，桌面端才用图标折叠
  if (isMobile.value) collapsed.value = false
}
function toggleSidebar() {
  if (isMobile.value) mobileOpen.value = !mobileOpen.value
  else collapsed.value = !collapsed.value
}
function goHome() {
  mobileOpen.value = false
  router.push('/')
}
watch(() => route.path, () => { mobileOpen.value = false })
onMounted(() => {
  syncMobile()
  window.addEventListener('resize', syncMobile)
})
onBeforeUnmount(() => window.removeEventListener('resize', syncMobile))

async function onLogout() {
  mobileOpen.value = false
  try {
    await auth.logout()
  } finally {
    // 退出只有一个导航出口：后端接口失败也回登录页，replace 避免后退回到受保护页
    await router.replace('/login')
  }
  ElMessage.success('已退出登录')
}
</script>

<style scoped>
.layout { height: 100vh; height: 100dvh; }
.sidebar { background: var(--lj-surface); border-right: 1px solid var(--lj-border); display: flex; flex-direction: column; overflow: hidden; transition: transform .25s ease, width .25s ease; }
.brand { display: flex; align-items: center; gap: 10px; height: var(--lj-topbar-height); padding: 0 18px; cursor: pointer; flex-shrink: 0; }
.brand-mark { display: inline-flex; align-items: center; justify-content: center; width: 32px; height: 32px; border-radius: 8px; background: var(--lj-accent); color: #fff; font-weight: 700; font-size: 13px; flex-shrink: 0; }
.brand-name { font-size: 16px; font-weight: 700; white-space: nowrap; }
.menu { border-right: none; flex: 1; overflow-y: auto; }
.menu :deep(.el-menu-item.is-active) { background: var(--lj-accent-soft); color: var(--lj-accent); }
.sidebar-foot { padding: 14px 16px; font-size: 12px; color: var(--lj-text-muted); border-top: 1px solid var(--lj-border); }
.main { min-width: 0; }
.topbar { height: var(--lj-topbar-height); background: var(--lj-surface); border-bottom: 1px solid var(--lj-border); display: flex; align-items: center; gap: 12px; padding: 0 20px; }
.topbar-title { font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.spacer { flex: 1; }
.user { color: var(--lj-text-secondary); white-space: nowrap; }
.content { padding: 0; overflow-y: auto; }
.backdrop { display: none; }
@media (max-width: 768px) {
  /* 移动端：侧边栏是抽屉，默认藏在左侧外，点 ☰ 滑入，点遮罩/菜单/切页自动收回 */
  .sidebar {
    position: fixed;
    left: 0;
    top: 0;
    z-index: 1000;
    height: 100vh;
    height: 100dvh;
    width: min(78vw, 280px) !important;
    max-width: 280px;
    transform: translateX(-105%);
    box-shadow: 0 12px 40px rgba(0, 0, 0, .18);
  }
  .sidebar.sidebar-open { transform: translateX(0); }
  .backdrop {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 999;
    background: rgba(15, 23, 42, .45);
  }
  .main { margin-left: 0; width: 100%; }
  .topbar { padding: 0 12px; gap: 8px; }
  .topbar-title { display: none; }
}
</style>

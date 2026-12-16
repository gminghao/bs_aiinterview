<template>
  <div class="layout">
    <header class="topbar">
      <div class="brand" @click="router.push('/')">
        <LogoMark :size="32" />
        <span class="brand-name">登阶</span>
      </div>

      <nav class="top-nav" aria-label="主导航">
        <button
          v-for="item in navItems"
          :key="item.path"
          type="button"
          :class="{ active: isActive(item.path) }"
          :aria-current="isActive(item.path) ? 'page' : undefined"
          @click="router.push(item.path)"
        >
          <svg
            class="nav-icon"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <template v-if="item.icon === 'dashboard'">
              <path d="M4 20 L9.5 20 L9.5 15 L14.5 15 L14.5 10 L20 10" />
              <circle cx="20" cy="5.5" r="2" fill="var(--wp-orange)" stroke="none" />
            </template>

            <template v-else-if="item.icon === 'resume'">
              <path d="M7 3.5h7l4 4V20a1 1 0 0 1-1 1H7a2 2 0 0 1-2-2V5.5a2 2 0 0 1 2-2Z" />
              <path d="M14 3.5V8h4" />
              <path d="M8.5 12h7" />
              <path d="M8.5 16h7" />
            </template>

            <template v-else-if="item.icon === 'interview'">
              <rect x="9" y="3" width="6" height="12" rx="3" />
              <path d="M5.5 11.5a6.5 6.5 0 0 0 13 0" />
              <path d="M12 18v3" />
              <path d="M9 21h6" />
            </template>

            <template v-else-if="item.icon === 'practice'">
              <path d="M12 20h9" />
              <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z" />
            </template>

            <template v-else-if="item.icon === 'review'">
              <path d="M20 12a8 8 0 1 1-2.3-5.6" />
              <path d="M20.5 3.5v4h-4" />
              <path d="M9 12.2 l2.2 2.2 L15.5 10" />
            </template>
          </svg>

          <span>{{ item.label }}</span>
        </button>
      </nav>

      <div class="top-right">
        <span class="user">{{ auth.username || '未登录' }}</span>
        <el-button text type="danger" @click="onLogout">退出</el-button>
      </div>
    </header>

    <main class="content">
      <router-view />
    </main>

    <footer class="foot">
      简历保存在服务端数据库，密钥由环境变量管理，不写入前端代码。
    </footer>

    <nav class="mobile-nav" aria-label="移动端主导航">
      <button
        v-for="item in navItems"
        :key="item.path"
        type="button"
        class="mobile-nav-item"
        :class="{ active: isActive(item.path) }"
        :aria-current="isActive(item.path) ? 'page' : undefined"
        @click="router.push(item.path)"
      >
        <svg
          class="mobile-nav-icon"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <template v-if="item.icon === 'dashboard'">
            <path d="M4 20 L9.5 20 L9.5 15 L14.5 15 L14.5 10 L20 10" />
            <circle cx="20" cy="5.5" r="2" fill="var(--wp-orange)" stroke="none" />
          </template>

          <template v-else-if="item.icon === 'resume'">
            <path d="M7 3.5h7l4 4V20a1 1 0 0 1-1 1H7a2 2 0 0 1-2-2V5.5a2 2 0 0 1 2-2Z" />
            <path d="M14 3.5V8h4" />
            <path d="M8.5 12h7" />
            <path d="M8.5 16h7" />
          </template>

          <template v-else-if="item.icon === 'interview'">
            <rect x="9" y="3" width="6" height="12" rx="3" />
            <path d="M5.5 11.5a6.5 6.5 0 0 0 13 0" />
            <path d="M12 18v3" />
            <path d="M9 21h6" />
          </template>

          <template v-else-if="item.icon === 'practice'">
            <path d="M12 20h9" />
            <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z" />
          </template>

          <template v-else-if="item.icon === 'review'">
            <path d="M20 12a8 8 0 1 1-2.3-5.6" />
            <path d="M20.5 3.5v4h-4" />
            <path d="M9 12.2 l2.2 2.2 L15.5 10" />
          </template>
        </svg>

        <span class="mobile-nav-label">{{ item.label }}</span>
        <span v-if="isActive(item.path)" class="active-dot" />
      </button>
    </nav>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import LogoMark from '@/components/LogoMark.vue'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const navItems = computed(() => [
  { path: '/', label: '工作台', icon: 'dashboard' },
  { path: '/resume', label: '简历', icon: 'resume' },
  { path: '/interview', label: '模拟面试', icon: 'interview' },
  { path: '/practice', label: '练习', icon: 'practice' },
  { path: '/topics', label: '复盘', icon: 'review' },
  ...(auth.role === 'ADMIN' ? [{ path: '/admin', label: '管理', icon: 'review' }] : [])
])

function isActive(path: string) {
  if (path === '/') return route.path === '/'
  if (path === '/topics') {
    return (
      route.path === '/topics' ||
      route.path.startsWith('/topics/') ||
      route.path === '/mistakes' ||
      route.path.startsWith('/mistakes/') ||
      route.path === '/history'
    )
  }
  return route.path === path || route.path.startsWith(`${path}/`)
}

async function onLogout() {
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
.layout {
  min-height: 100vh;
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 100;
  height: var(--lj-topbar-height);
  min-height: var(--lj-topbar-height);
  background: rgb(252 251 248 / 0.92);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--lj-border);
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 0 20px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  flex-shrink: 0;
}

.brand-name {
  font-size: 16px;
  font-weight: 700;
  white-space: nowrap;
}

.top-nav {
  display: flex;
  align-items: center;
  gap: 4px;
  margin: 0 auto;
  background: var(--lj-surface-muted);
  padding: 4px;
  border-radius: 12px;
  overflow-x: auto;
  scrollbar-width: none;
}

.top-nav::-webkit-scrollbar {
  display: none;
}

.top-nav button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  border: none;
  background: none;
  cursor: pointer;
  font: inherit;
  padding: 7px 16px;
  border-radius: 9px;
  font-size: 14px;
  color: var(--lj-text-secondary);
  white-space: nowrap;
  transition:
    background 120ms cubic-bezier(.2, .8, .2, 1),
    color 120ms;
}

.nav-icon {
  width: 19px;
  height: 19px;
  flex-shrink: 0;
}

.top-nav button:hover {
  color: var(--lj-text);
}

.top-nav button.active {
  background: var(--lj-surface);
  color: var(--lj-text);
  font-weight: 600;
  box-shadow: 0 1px 4px rgb(26 26 26 / 0.07);
}

.top-right {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.user {
  color: var(--lj-text-secondary);
  white-space: nowrap;
  font-size: 14px;
}

.content {
  flex: 1;
  min-width: 0;
}

.foot {
  max-width: var(--lj-content-max);
  margin: 0 auto;
  width: 100%;
  padding: 0 24px 28px;
  font-size: 12.5px;
  color: var(--lj-text-muted);
}

.mobile-nav {
  display: none;
}

@media (max-width: 860px) {
  .topbar {
    padding: 0 12px;
    gap: 10px;
  }

  .brand-name {
    display: inline;
  }

  .top-nav {
    display: none;
  }

  .top-right {
    margin-left: auto;
  }

  .user {
    display: inline;
    font-size: 13px;
  }

  .content {
    padding-bottom: calc(68px + env(safe-area-inset-bottom));
  }

  .foot {
    padding: 0 16px 22px;
  }

  .mobile-nav {
    position: fixed;
    z-index: 200;
    left: 0;
    right: 0;
    bottom: 0;
    display: flex;
    align-items: stretch;
    justify-content: space-around;
    height: calc(62px + env(safe-area-inset-bottom));
    padding: 5px 8px calc(5px + env(safe-area-inset-bottom));
    background: rgb(252 251 248 / 0.96);
    backdrop-filter: blur(12px);
    border-top: 1px solid var(--lj-border);
  }

  .mobile-nav-item {
    position: relative;
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 3px;
    border: none;
    background: transparent;
    padding: 2px 0;
    color: #A39D94;
    cursor: pointer;
    font: inherit;
    -webkit-tap-highlight-color: transparent;
  }

  .mobile-nav-item.active {
    color: var(--lj-text);
  }

  .mobile-nav-icon {
    width: 22px;
    height: 22px;
    flex-shrink: 0;
  }

  .mobile-nav-label {
    font-size: 11px;
    line-height: 15px;
    font-weight: 500;
    white-space: nowrap;
  }

  .mobile-nav-item.active .mobile-nav-label {
    font-weight: 700;
  }

  .active-dot {
    position: absolute;
    bottom: 0;
    left: 50%;
    width: 4px;
    height: 4px;
    border-radius: 50%;
    background: var(--wp-orange);
    transform: translateX(-50%);
  }
}
</style>
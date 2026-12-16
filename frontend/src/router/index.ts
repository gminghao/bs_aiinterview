import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import AppLayout from '@/layouts/AppLayout.vue'

const routes: RouteRecordRaw[] = [
  { path: '/home', name: 'home', component: () => import('@/views/Home.vue'), meta: { public: true } },
  { path: '/login', name: 'login', component: () => import('@/views/auth/Login.vue'), meta: { public: true } },
  { path: '/register', name: 'register', component: () => import('@/views/auth/Register.vue'), meta: { public: true } },
  {
    path: '/',
    component: AppLayout,
    children: [
      { path: '', name: 'dashboard', component: () => import('@/views/Dashboard.vue') },
      { path: 'resume', name: 'resume', component: () => import('@/views/Resume.vue') },
      { path: 'interview', name: 'interview', component: () => import('@/views/Interview.vue') },
      { path: 'practice', name: 'practice', component: () => import('@/views/Practice.vue') },
      { path: 'topics', name: 'topics', component: () => import('@/views/Topics.vue') },
      { path: 'topics/stats', name: 'topics-stats', component: () => import('@/views/Stats.vue') },
      { path: 'mistakes', name: 'mistakes', component: () => import('@/views/Mistakes.vue') },
      { path: 'history', name: 'history', component: () => import('@/views/History.vue') },
      
    ]
  },
  { path: '/admin', name: 'admin', component: () => import('@/views/Admin.vue'), meta: { admin: true } },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (!to.meta.public && !auth.isLoggedIn) return to.path === '/' ? { name: 'home' } : { name: 'login' }
  if (to.meta.admin && auth.role !== 'ADMIN') return { name: 'dashboard' }
  if (auth.isLoggedIn && auth.role === 'ADMIN' && !to.meta.admin && to.name !== 'login') return { name: 'admin' }
  if ((to.name === 'login' || to.name === 'register') && auth.isLoggedIn) return { name: 'dashboard' }
  return true
})

export default router

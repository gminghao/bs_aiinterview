import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/auth'

const TOKEN_KEY = 'ai_interview_token'
const USER_KEY = 'ai_interview_user'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const username = ref(localStorage.getItem(USER_KEY) || '')
  const role = ref(localStorage.getItem('ai_interview_role') || '')
  const isLoggedIn = computed(() => !!token.value)

  async function login(userAccount: string, password: string) {
    const vo = await authApi.login({ userAccount, password })
    token.value = vo.token
    username.value = vo.username
    localStorage.setItem(TOKEN_KEY, vo.token)
    localStorage.setItem(USER_KEY, vo.username)
    role.value = (vo as any).role || ''
    localStorage.setItem('ai_interview_role', role.value)
  }

  async function logout() {
    try {
      if (token.value) await authApi.logout()
    } catch {
      // 登出失败也不阻塞本地清理
    } finally {
      token.value = ''
      username.value = ''
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }

  return { role, token, username, isLoggedIn, login, logout }
})

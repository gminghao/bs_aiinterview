import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/auth'
import { useInterviewStore } from '@/stores/interview'
import { abortSse } from '@/composables/sseControl'

const TOKEN_KEY = 'ai_interview_token'
const USER_KEY = 'ai_interview_user'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const username = ref(localStorage.getItem(USER_KEY) || '')
  const role = ref(localStorage.getItem('ai_interview_role') || '')
  const isLoggedIn = computed(() => !!token.value)
  // 会话代次：登录/登出/清会话都递增。旧请求（发起时捕获的代次）返回 401 时
  // 若代次已变，说明已是新账号会话，不得清掉新登录态。
  let sessionGen = 0
  const getSessionGen = () => sessionGen

  async function login(userAccount: string, password: string) {
    const myGen = ++sessionGen
    const vo = await authApi.login({ userAccount, password })
    if (myGen !== sessionGen) throw new Error('登录状态已变更，请重试') // 旧登录响应不回写
    sessionGen++ // 新会话代次：登录前发出的旧请求 401 不再影响本会话
    abortSse()
    useInterviewStore().reset() // 切账号清上一用户题池(内存+localStorage)
    token.value = vo.token
    username.value = vo.username
    localStorage.setItem(TOKEN_KEY, vo.token)
    localStorage.setItem(USER_KEY, vo.username)
    role.value = (vo as any).role || ''
    localStorage.setItem('ai_interview_role', role.value)
  }

  function clearLocal() {
    sessionGen++
    abortSse() // 中止进行中的 SSE，旧流回调作废
    token.value = ''
    username.value = ''
    role.value = ''
    for (const k of [TOKEN_KEY, USER_KEY, 'ai_interview_role', 'pool']) localStorage.removeItem(k)
    useInterviewStore().reset()
  }

  let handling401 = false
  /** 401 单飞处理：带代次时只处理当前会话的 401；先同步清登录态，只提示/跳转一次。 */
  function handleUnauthorized(gen?: number) {
    if (gen !== undefined && gen !== sessionGen) return // 旧会话的 401，不清新账号
    if (handling401) return
    handling401 = true
    clearLocal()
    if (location.pathname !== '/login') location.href = '/login'
    setTimeout(() => { handling401 = false }, 3000)
  }

  async function logout() {
    const had = token.value
    clearLocal() // 先清本地，登出请求失败/401 也不残留旧数据
    if (had) {
      try {
        const { http } = await import('@/api/http')
        await http.post('/user/logout', null, { headers: { Authorization: `Bearer ${had}` }, skipAuthRedirect: true } as any)
      } catch { /* 忽略 */ }
    }
  }

  return { role, token, username, isLoggedIn, login, logout, clearLocal, handleUnauthorized, getSessionGen }
})

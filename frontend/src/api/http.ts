import axios, { type AxiosInstance, type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'
import { isResult } from '@/types/backend'
import { useAuthStore } from '@/stores/auth'

export const http: AxiosInstance = axios.create({
  // 开发期走 Vite 代理 /api -> http://localhost:8123（后端无 CORS）。
  // 生产部署用同域反代，不要在这里写死 localhost。
  baseURL: '/api',
  timeout: 60000
})

http.interceptors.request.use((config) => {
  const auth = useAuthStore()
  ;(config as any).__sessionGen = auth.getSessionGen() // 捕获发起时代次，旧 401 不清新会话
  if (!config.headers.Authorization) {
    const token = auth.token
    if (token) config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

let networkToastAt = 0

http.interceptors.response.use(
  (res) => res,
  (err) => {
    const bodyCode = err.response?.data?.code
    if ((err.response?.status === 401 || bodyCode === 401) && !(err.config as any)?.skipAuthRedirect) {
      useAuthStore().handleUnauthorized((err.config as any)?.__sessionGen)
    } else if (!err.response && Date.now() - networkToastAt > 5000) {
      networkToastAt = Date.now()
      ElMessage.error('网络异常，请检查连接后重试')
    }
    return Promise.reject(err)
  }
)

/**
 * 解包后端返回。两种形态：
 * 1) Result{code:200, data} —— 大部分接口；
 * 2) 裸对象 —— generate-pool / preload-pool 直接返回 QuestionPoolVO。
 * 非 200 时抛错，message 取后端 message。
 */
export async function unwrap<T>(promise: Promise<AxiosResponse<unknown>>): Promise<T> {
  const res = await promise
  const body = res.data
  if (isResult<T>(body)) {
    if (body.code !== 200) {
      if (body.code === 401) useAuthStore().handleUnauthorized((res.config as any)?.__sessionGen)
      throw new Error(body.message || `请求失败（code=${body.code}）`)
    }
    return body.data
  }
  return body as T
}

/** 取 Result 的 message（用于只需确认成功的接口，如 add/clear）。 */
export async function unwrapMessage(promise: Promise<AxiosResponse<unknown>>): Promise<string> {
  const res = await promise
  const body = res.data
  if (isResult<unknown>(body)) {
    if (body.code !== 200) throw new Error(body.message || `请求失败（code=${body.code}）`)
    return body.message
  }
  return '操作成功'
}

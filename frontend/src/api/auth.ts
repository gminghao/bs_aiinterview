import { http, unwrap, unwrapMessage } from './http'
import type { UserLoginVo } from '@/types/backend'

export const authApi = {
  register(data: { username: string; userAccount: string; password: string }) {
    return unwrap<unknown>(http.post('/user/register', data))
  },
  login(data: { userAccount: string; password: string }) {
    return unwrap<UserLoginVo>(http.post('/user/login', data))
  },
  logout() {
    return unwrapMessage(http.post('/user/logout'))
  }
}

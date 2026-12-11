import { http, unwrap, unwrapMessage } from './http'
import type { TopicsListData, TopicsStatsData } from '@/types/backend'

export const topicsApi = {
  list() {
    return unwrap<TopicsListData>(http.get('/interview-topics/list'))
  },
  stats() {
    return unwrap<TopicsStatsData>(http.get('/interview-topics/stats'))
  },
  // 入参是拼接后的字符串（逗号/中文逗号/顿号分隔），不是题目对象数组。
  add(topics: string) {
    return unwrapMessage(http.post('/interview-topics/add', null, { params: { topics } }))
  },
  clear() {
    return unwrapMessage(http.delete('/interview-topics/clear'))
  }
}

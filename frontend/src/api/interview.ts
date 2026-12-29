import { http, unwrap } from './http'
import type { QuestionPoolVO } from '@/types/backend'

export const interviewApi = {
  // 注意：generate-pool / preload-pool 返回裸 QuestionPoolVO，不包 Result。
  // 字段名已核实：resumeFile + questionCount（默认 20）。
  generatePool(resumeFile: File, questionCount = 20) {
    const fd = new FormData()
    fd.append('resumeFile', resumeFile)
    fd.append('questionCount', String(questionCount))
    return unwrap<QuestionPoolVO>(http.post('/interview-chat/generate-pool', fd))
  },
  generatePoolFromCurrent(questionCount = 20) {
    return unwrap<QuestionPoolVO>(http.post('/interview-chat/generate-pool-current', null, { params: { questionCount } }))
  },
  finish() { return unwrap<any>(http.post('/interview-chat/finish')) },
  history() { return unwrap<any[]>(http.get('/interview-chat/history')) },
  historyDetail(chatId: number) { return unwrap<any>(http.get(`/interview-chat/history/${chatId}`)) },
  preloadPool() {
    return unwrap<QuestionPoolVO>(http.post('/interview-chat/preload-pool'))
  }
}

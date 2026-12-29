import { http, unwrap } from './http'
import type { PracticeAnalysis, PracticeJudgeResult, PracticePool, PracticeToMistakeBook } from '@/types/backend'

export const practiceApi = {
  generate(questionCount = 12) {
    return unwrap<PracticePool>(http.post('/practice/pool/generate', null, { params: { questionCount }, timeout: 180000 }))
  },
  current() {
    return unwrap<PracticePool | null>(http.get('/practice/pool/current'))
  },
  attempt(questionId: number, userAnswer: string) {
    return unwrap<PracticeJudgeResult>(http.post('/practice/attempt', { questionId, userAnswer }, { timeout: 120000 }))
  },
  analysis(attemptId: number) {
    return unwrap<PracticeAnalysis>(http.get(`/practice/attempt/${attemptId}/analysis`))
  },
  toMistakeBook(attemptId: number) {
    return unwrap<PracticeToMistakeBook>(http.post(`/practice/attempt/${attemptId}/to-mistake-book`))
  }
}

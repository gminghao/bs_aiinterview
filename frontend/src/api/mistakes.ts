import { http, unwrap, unwrapMessage } from './http'
import type { MistakeBook, MistakeBookDto, PageData } from '@/types/backend'

export const mistakesApi = {
  list(pageNum = 1, pageSize = 10) {
    return unwrap<PageData<MistakeBook>>(http.get('/mistake-book/list', { params: { pageNum, pageSize } }))
  },
  add(questionContent: string) {
    return unwrapMessage(http.post('/mistake-book/add', { questionContent }))
  },
  // DELETE 带 JSON body（MistakeBookDto），需实测 axios 是否正常发出。
  delete(dto: MistakeBookDto) {
    return unwrapMessage(http.delete('/mistake-book/delete', { data: dto }))
  },
  addAnswer(dto: MistakeBookDto, userAnswer: string) {
    return unwrapMessage(http.post('/mistake-book/add-answer', { mistakeBookId: dto.mistakeBookId, userAnswer }))
  }
}

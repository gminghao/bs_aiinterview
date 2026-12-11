import { http, unwrap, unwrapMessage } from './http'
import type { MistakeBook, MistakeBookDto, PageData } from '@/types/backend'

export const mistakesApi = {
  list(pageNum = 1, pageSize = 10) {
    return unwrap<PageData<MistakeBook>>(http.get('/mistake-book/list', { params: { pageNum, pageSize } }))
  },
  add(questionContent: string) {
    return unwrapMessage(http.post('/mistake-book/add', null, { params: { questionContent } }))
  },
  // DELETE 带 JSON body（MistakeBookDto），需实测 axios 是否正常发出。
  delete(dto: MistakeBookDto) {
    return unwrapMessage(http.delete('/mistake-book/delete', { data: dto }))
  },
  // TODO 待核实：userAnswer 未标注注解，疑似当作请求参数绑定。
  // 当前实现同时放进 JSON body 与 query 参数，后端以实测为准再收敛。
  addAnswer(dto: MistakeBookDto, userAnswer: string) {
    return unwrapMessage(
      http.post('/mistake-book/add-answer', dto, { params: { userAnswer } })
    )
  }
}

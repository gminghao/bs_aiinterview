import { http, unwrap } from './http'
import type { ResumeVo } from '@/types/backend'

export const resumeApi = {
  // 字段名已核实：file（multipart，PDF/Markdown）
  create(file: File) {
    const fd = new FormData()
    fd.append('file', file)
    return unwrap<ResumeVo>(http.post('/resume/create', fd))
  },
  check() {
    return unwrap<boolean>(http.get('/resume/check'))
  }
}

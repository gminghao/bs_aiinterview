import { http, unwrap } from './http'
import type { ResumeVo } from '@/types/backend'

export const resumeApi = {
  create(file: File) {
    const fd = new FormData()
    fd.append('file', file)
    return unwrap<ResumeVo>(http.post('/resume/create', fd))
  },
  check() {
    return unwrap<boolean>(http.get('/resume/check'))
  },
  current() {
    return unwrap<ResumeVo | null>(http.get('/resume/current'))
  },
  list() { return unwrap<any[]>(http.get('/resume/list')) },
  activate(id: number) { return unwrap<boolean>(http.post(`/resume/${id}/activate`)) },
  remove(id: number) { return unwrap<boolean>(http.delete(`/resume/${id}`)) },
  rename(id: number, title: string) { return unwrap<boolean>(http.patch(`/resume/${id}`, { title })) },
  markdown() { return unwrap<string | null>(http.get('/resume/markdown')) },
  saveMarkdown(content: string, resumeId?: number) { return unwrap<any>(http.put('/resume/markdown', { content, resumeId })) },
  rewrite(text: string) { return unwrap<string>(http.post('/resume/rewrite', { text })) },
  async fileBlob(): Promise<Blob> {
    const res = await http.get('/resume/file', { responseType: 'blob' })
    return res.data as Blob
  }
}

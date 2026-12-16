// SSE 封装：fetch + ReadableStream。参数走 JSON body（正文不进 URL）。
// 单流锁：新流自动取消旧流（generation 作废旧回调）；连接超时/读超时走 onError；
// 401 带会话代次走统一登录失效处理，旧会话 401 不清新账号。
import { useAuthStore } from '@/stores/auth'
import { beginSse, isCurrentSse, finishSse } from '@/composables/sseControl'

export { abortSse } from '@/composables/sseControl'

export interface SseCallbacks {
  onChunk: (text: string) => void
  onDone: () => void
  onError: (err: Error) => void
}

export async function postSse(url: string, body: Record<string, string>, cb: SseCallbacks): Promise<void> {
  const { ctrl, gen } = beginSse()
  const auth = useAuthStore()
  const sessionGen = auth.getSessionGen()
  const token = localStorage.getItem('ai_interview_token')
  // interviewType 等短枚举仍可走 query，其余正文走 body
  const { interviewType, ...rest } = body as any
  const fullUrl = interviewType ? `${url}?interviewType=${encodeURIComponent(interviewType)}` : url
  let res: Response
  let connectTimedOut = false
  const connectTimer = setTimeout(() => { connectTimedOut = true; ctrl.abort() }, 30000)
  try {
    res = await fetch(fullUrl, {
      method: 'POST',
      signal: ctrl.signal,
      headers: {
        Accept: 'text/event-stream',
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {})
      },
      body: JSON.stringify(rest)
    })
  } catch (e) {
    clearTimeout(connectTimer)
    if (!isCurrentSse(gen)) return // 已被新流/登出接管，旧流不回调
    if ((e as Error)?.name === 'AbortError') {
      // 连接超时必须回调 onError，不能静默挂起（主动取消时 generation 已变，上面已返回）
      if (connectTimedOut) { finishSse(gen); cb.onError(new Error('连接超时，请检查网络后重试')) }
      return
    }
    finishSse(gen)
    cb.onError(new Error('网络异常，请检查连接后重试'))
    return
  }
  clearTimeout(connectTimer)
  if (!isCurrentSse(gen)) return
  if (res.status === 401) {
    auth.handleUnauthorized(sessionGen)
    finishSse(gen)
    cb.onError(new Error('登录已过期，请重新登录'))
    return
  }
  const ctype = res.headers.get('content-type') || ''
  if (!res.ok || ctype.includes('application/json')) {
    // 后端业务错误（限流/token 上限/校验）以 Result JSON 返回
    let msg = `面试流请求失败（HTTP ${res.status}）`
    try { const j = await res.json(); if (j?.message) msg = j.message; if (j?.code === 401) auth.handleUnauthorized(sessionGen) } catch { /* ignore */ }
    if (!isCurrentSse(gen)) return
    finishSse(gen)
    cb.onError(new Error(msg))
    return
  }
  if (!res.body) { finishSse(gen); cb.onError(new Error('面试流请求失败')); return }
  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  // 一个 SSE 事件内多行 data: 按规范以 \n 合并后一次回调，保留原文换行
  const emitEvent = (event: string) => {
    const dataLines: string[] = []
    for (const line of event.split(/\r?\n/)) {
      if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
      else if (line.trim() && !line.startsWith(':') && !/^(event|id|retry):/.test(line)) dataLines.push(line)
    }
    if (!dataLines.length) return
    const data = dataLines.join('\n')
    if (data === '[DONE]') return
    if (isCurrentSse(gen)) cb.onChunk(data)
  }
  try {
    for (;;) {
      let timer: ReturnType<typeof setTimeout> | undefined
      const timeout = new Promise<never>((_, rej) => { timer = setTimeout(() => rej(new Error('面试回复超时，请重试')), 120000) })
      let chunk: ReadableStreamReadResult<Uint8Array>
      try {
        chunk = await Promise.race([reader.read(), timeout])
      } finally {
        clearTimeout(timer)
      }
      if (!isCurrentSse(gen)) return
      if (chunk.done) break
      buffer += decoder.decode(chunk.value, { stream: true })
      let m: RegExpMatchArray | null
      while ((m = buffer.match(/\r?\n\r?\n/)) && m.index !== undefined) {
        const event = buffer.slice(0, m.index)
        buffer = buffer.slice(m.index + m[0].length)
        emitEvent(event)
        if (!isCurrentSse(gen)) return
      }
    }
    if (buffer.trim()) emitEvent(buffer)
    if (!isCurrentSse(gen)) return
    finishSse(gen)
    cb.onDone()
  } catch (e) {
    if (!isCurrentSse(gen)) return
    if ((e as Error)?.name === 'AbortError') return
    ctrl.abort()
    finishSse(gen)
    cb.onError(e instanceof Error ? e : new Error('流式读取中断'))
  }
}

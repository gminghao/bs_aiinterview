// SSE 封装：用 fetch + ReadableStream，不用原生 EventSource。
// 原因：start/continue 都是 POST，且需带 Authorization: Bearer 头，
// EventSource 不支持 POST 与自定义请求头。
// 后端返回 Flux<String>（TEXT_EVENT_STREAM），每条事件是纯文本增量。
// 容错处理：
//  - 行以 "data:" 开头 -> 去前缀后拼接；
//  - "[DONE]" 行忽略；
//  - 无前缀的裸文本行也直接拼接（防止 Spring 序列化形态变化）；
//  - 流正常结束即 onDone；HTTP 非 2xx / 401 时抛错（401 由 http 拦截器外的调用方处理）。
export interface SseCallbacks {
  onChunk: (text: string) => void
  onDone: () => void
  onError: (err: Error) => void
}

export async function postSse(url: string, params: Record<string, string>, cb: SseCallbacks): Promise<void> {
  const token = localStorage.getItem('ai_interview_token')
  const qs = new URLSearchParams(params).toString()
  const fullUrl = qs ? `${url}?${qs}` : url
  let res: Response
  try {
    res = await fetch(fullUrl, {
      method: 'POST',
      headers: {
        Accept: 'text/event-stream',
        ...(token ? { Authorization: `Bearer ${token}` } : {})
      }
    })
  } catch (e) {
    cb.onError(new Error('网络异常：请确认后端已启动（http://localhost:8123）'))
    return
  }
  if (res.status === 401) {
    cb.onError(new Error('登录已过期，请重新登录'))
    return
  }
  if (!res.ok || !res.body) {
    cb.onError(new Error(`面试流请求失败（HTTP ${res.status}）`))
    return
  }
  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  try {
    for (;;) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let idx: number
      // 按 SSE 事件分隔符（空行）切分
      while ((idx = buffer.indexOf('\n\n')) >= 0) {
        const event = buffer.slice(0, idx)
        buffer = buffer.slice(idx + 2)
        for (const line of event.split('\n')) {
          const trimmed = line.trim()
          if (!trimmed) continue
          if (trimmed.startsWith('data:')) {
            const data = trimmed.slice(5).replace(/^ /, '')
            if (data === '[DONE]') continue
            cb.onChunk(data)
          } else if (!trimmed.startsWith(':')) {
            cb.onChunk(trimmed)
          }
        }
      }
    }
    if (buffer.trim()) {
      const tail = buffer.replace(/^data:\s?/, '').trim()
      if (tail && tail !== '[DONE]') cb.onChunk(tail)
    }
    cb.onDone()
  } catch (e) {
    cb.onError(e instanceof Error ? e : new Error('流式读取中断'))
  }
}

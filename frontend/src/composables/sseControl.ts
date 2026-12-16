// SSE 单流控制（独立模块，避免 auth store 与 useSsePost 循环依赖）：
// generation 标识当前流代次，旧流的回调/超时不得写新流；abortSse 供登出/清会话时中止。
let current: AbortController | null = null
let generation = 0

export function beginSse(): { ctrl: AbortController; gen: number } {
  current?.abort()
  const ctrl = new AbortController()
  current = ctrl
  generation++
  return { ctrl, gen: generation }
}

export function isCurrentSse(gen: number): boolean {
  return gen === generation
}

export function finishSse(gen: number) {
  if (gen === generation) current = null
}

export function abortSse() {
  generation++ // 作废旧流回调
  current?.abort()
  current = null
}

import { defineStore } from 'pinia'
import { ref } from 'vue'
import type { QuestionPoolVO } from '@/types/backend'

export interface InterviewMsg { role: 'ai' | 'user'; text: string }

// 题池与面试会话共享状态。messages/streaming 放 store：切页不卸载流，
// 回来仍是同一份完整消息，不截断（修复切页首问截断）。
export const useInterviewStore = defineStore('interview', () => {
  const pool = ref<QuestionPoolVO | null>(JSON.parse(localStorage.getItem('pool') || 'null'))
  const currentIndex = ref(0)
  const started = ref(false)
  const messages = ref<InterviewMsg[]>([])
  const streaming = ref(false)
  const streamError = ref('')

  function setPool(p: QuestionPoolVO) {
    pool.value = p; localStorage.setItem('pool', JSON.stringify(p))
    currentIndex.value = 0
  }
  function reset() {
    localStorage.removeItem('pool')
    pool.value = null
    currentIndex.value = 0
    started.value = false
    messages.value = []
    streaming.value = false
    streamError.value = ''
  }
  return { pool, currentIndex, started, messages, streaming, streamError, setPool, reset }
})

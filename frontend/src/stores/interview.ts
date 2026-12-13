import { defineStore } from 'pinia'
import { ref } from 'vue'
import type { QuestionPoolVO } from '@/types/backend'

// 题池与面试会话的共享状态（页面刷新后丢失，需重新生成/预加载）。
export const useInterviewStore = defineStore('interview', () => {
  const pool = ref<QuestionPoolVO | null>(JSON.parse(localStorage.getItem('pool') || 'null'))
  const currentIndex = ref(0)
  const started = ref(false)

  function setPool(p: QuestionPoolVO) {
    pool.value = p; localStorage.setItem('pool', JSON.stringify(p))
    currentIndex.value = 0
  }
  function reset() {
    pool.value = null
    currentIndex.value = 0
    started.value = false
  }
  return { pool, currentIndex, started, setPool, reset }
})

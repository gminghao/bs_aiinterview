// 后端统一返回体 Result{code, message, data, timestamp}（见 Result.java）。
// 注意：generate-pool / preload-pool 返回裸 QuestionPoolVO，不包 Result，
// http.ts 的 unwrap 会同时处理两种形态。
export interface Result<T> {
  code: number
  message: string
  data: T
  timestamp: number
}

export function isResult<T>(v: unknown): v is Result<T> {
  return typeof v === 'object' && v !== null && 'code' in v && 'data' in v
}

export interface UserLoginVo {
  id: number
  username: string
  userAccount: string
  token: string
}

export interface ResumeVo {
  id?: number
  professionalKnowledge: string
  projectExperience: string
  internshipExperience: string
  originalFilename?: string
  fileType?: string
  fileSize?: number
  parseStatus?: string
  parseError?: string
  hasFile?: boolean
  analysis?: ResumeAnalysis | null
  createTime: string
  updateTime: string
}

export interface QuestionVO {
  content: string
  category: string
  level: string
  keywords: string
}

export interface QuestionPoolVO {
  poolId: string
  totalCount: number
  questions: QuestionVO[]
  categoryStats: Record<string, number>
  levelStats: Record<string, number>
  suggestions: string[]
  generatedAt: string
}

// InterviewTopicsController 已核实：
// list -> { chatId, topics: string[], count: number, username }
// stats -> { totalCount: number, categoryCount: Record<string, number>, topics: string[] }
export interface TopicsListData {
  chatId: string
  topics: string[]
  count: number
  username: string
}

export interface TopicsStatsData {
  totalCount: number
  categoryCount: Record<string, number>
  topics: string[]
}

export interface MistakeBook {
  id: number
  userId: number
  questionContent: string
  userAnswer: string
  source?: string
  practiceQuestionId?: number
  missedPoints?: string
  createdAt?: string
  updatedAt?: string
  createTime?: string
  updateTime?: string
}

export interface MistakeBookDto {
  mistakeBookId?: number
  userId: number
  questionContent: string
}

// MyBatis-Plus Page<T>：records / total / current / size
export interface PageData<T> {
  records: T[]
  total: number
  current: number
  size: number
  pages?: number
}

export interface ResumeCheck { code: string; label: string; status: 'GREEN' | 'YELLOW' | 'RED'; evidence: string }
export interface ResumeAdvice { title: string; description: string; evidence?: string; action?: string }
export interface ResumeAnalysis {
  aiQualityScore?: number
  highlights?: ResumeAdvice[]
  suggestions?: ResumeAdvice[]
  keywords?: string[]
  checks?: ResumeCheck[]
  scores?: { ruleScore: number; aiScore: number | null; overall: number }
}

export interface PracticeLastResult {
  attemptId: number
  correct: boolean
  hitCount: number
  totalPoints: number
  inMistakeBook: boolean
  missedPoints?: string[]
}
export interface PracticeQuestionItem {
  id: number
  seq: number
  content: string
  category: string
  level: string
  keywords: string
  lastResult: PracticeLastResult | null
}
export interface PracticePool {
  poolId: number
  totalCount: number
  questions: PracticeQuestionItem[]
  categoryStats: Record<string, number>
  practiced: number
  correctCount: number
  wrongCount: number
  generatedAt: string
}
export interface PracticeJudgeResult {
  attemptId: number
  correct: boolean
  hitCount: number
  totalPoints: number
  missedPoints: string[]
}
export interface PracticeAnalysis {
  analysis: string
  suggestedAnswer: string
  missedPoints: string[]
}
export interface PracticeToMistakeBook {
  mistakeBookId: number
  alreadyExists: boolean
}

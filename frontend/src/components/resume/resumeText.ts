// 简历解析文本的轻量拆分：后端只给三段纯文本，前端按句/标题拆成卡片结构。
export interface ResumeBlock { title: string; role: string; bullets: string[] }

export function splitSentences(text: string): string[] {
  return (text || '')
    .split(/\n+/)
    .flatMap((line) => line.split(/(?<=[。；;])/))
    .map((s) => s.trim().replace(/[。；;]+$/, '').replace(/^[-*•\d.、)\s]+/, '').trim())
    .filter(Boolean)
}

/** 把「项目名（角色）：描述。描述」拆成块；无标题的句子归入上一块。 */
export function parseBlocks(text: string, fallbackTitle: string): ResumeBlock[] {
  const blocks: ResumeBlock[] = []
  for (const s of splitSentences(text)) {
    const m = s.match(/^([^：:，,。]{2,32}?)(?:[（(]([^）)]{1,20})[）)])?[：:]\s*(.+)$/)
    const heading = s.match(/^#{1,4}\s+(.+)$/)
    if (heading) {
      blocks.push({ title: heading[1].trim(), role: '', bullets: [] })
    } else if (m && !/^(熟悉|了解|掌握|精通|使用|负责|参与|基于)/.test(m[1])) {
      blocks.push({ title: m[1].trim(), role: (m[2] || '').trim(), bullets: [m[3].trim()] })
    } else if (blocks.length) {
      blocks[blocks.length - 1].bullets.push(s)
    } else {
      blocks.push({ title: fallbackTitle, role: '', bullets: [s] })
    }
  }
  return blocks
}

export function tagsIn(text: string, keywords: string[]): string[] {
  const lower = (text || '').toLowerCase()
  return (keywords || []).filter((k) => k && lower.includes(k.toLowerCase()))
}

/** 从 Markdown 原文按标题取某一节（如教育背景），没有返回空串。 */
export function markdownSection(md: string, names: string[]): string {
  const lines = (md || '').split('\n')
  let capture = false
  const out: string[] = []
  for (const line of lines) {
    const h = line.match(/^#{1,4}\s+(.+)$/)
    if (h) { capture = names.some((n) => h[1].includes(n)); continue }
    if (capture && line.trim()) out.push(line.trim().replace(/^[-*]\s+/, ''))
  }
  return out.join('\n')
}

// 安全的有限 Markdown 渲染：先转义 HTML，再只生成固定标签。
// AI 输出不可信，绝不把未转义的原文交给 v-html。
function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

// 把 AI 常输出的 LaTeX 公式转成可读文本：$F_{\text{浮}}=\rho_{\text{液}}gV_{\text{排}}$ -> F浮 = ρ液 g V排
function cleanLatex(text: string): string {
  return text
    .replace(/\$\$?([^$]+)\$\$?/g, '$1')
    .replace(/\\text\{([^}]*)\}/g, '$1')
    .replace(/\\rho/g, 'ρ')
    .replace(/\\times/g, '×')
    .replace(/\\cdot/g, '·')
    .replace(/\\leq?/g, '≤')
    .replace(/\\geq?/g, '≥')
    .replace(/\\neq/g, '≠')
    .replace(/\\approx/g, '≈')
    .replace(/\\rightarrow|\\to/g, '→')
    .replace(/\\frac\{([^}]*)\}\{([^}]*)\}/g, '($1)/($2)')
    .replace(/_\{([^}]*)\}/g, '$1')
    .replace(/\^\{([^}]*)\}/g, '^$1')
    .replace(/\\[a-zA-Z]+/g, '')
    .replace(/[{}]/g, '')
}

export function safeMarkdown(text: string): string {
  const lines = escapeHtml(cleanLatex(text)).split('\n')
  const out: string[] = []
  let inList = false
  for (const raw of lines) {
    const line = raw.trim()
    const heading = line.match(/^#{1,4}\s+(.*)$/)
    const item = line.match(/^[-*]\s+(.*)$/) || line.match(/^\d+[.、)]\s*(.*)$/)
    if (item) {
      if (!inList) { out.push('<ul class="md-list">'); inList = true }
      out.push(`<li>${inline(item[1])}</li>`)
      continue
    }
    if (inList) { out.push('</ul>'); inList = false }
    if (heading) out.push(`<strong class="md-h">${inline(heading[1])}</strong>`)
    else if (line) out.push(inline(raw))
    else out.push('')
  }
  if (inList) out.push('</ul>')
  return out.join('<br>').replace(/(<br>){3,}/g, '<br><br>')
}

function inline(s: string): string {
  return s
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/`([^`]+)`/g, '<code>$1</code>')
}

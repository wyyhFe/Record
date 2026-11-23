/**
 * 展示格式化工具（全站唯一实现，页面不得各写各的）
 */

/** 金额：保留两位小数；千分位可选 */
export function formatAmount(value: number | string | null | undefined, thousands = false): string {
  const num = typeof value === 'string' ? Number(value) : (value ?? 0)
  if (!Number.isFinite(num)) {
    return '0.00'
  }
  const fixed = num.toFixed(2)
  if (!thousands) {
    return fixed
  }
  const [int, dot] = fixed.split('.')
  return `${int.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}.${dot}`
}

/** 记账带符号金额：收入 +、支出 - */
export function formatSignedAmount(value: number | string | null | undefined, type: number): string {
  const text = formatAmount(value)
  return type === 1 ? `+${text}` : `-${text}`
}

const pad = (n: number) => String(n).padStart(2, '0')

/** Date → 'YYYY-MM-DD' */
export function formatDate(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

/** Date → 'YYYY-MM' */
export function formatYearMonth(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}`
}

/** Date → 'YYYY-MM-DD HH:mm' */
export function formatDateTime(date: Date): string {
  return `${formatDate(date)} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 后端时间字符串 → 'MM-DD HH:mm'（同年省略年份，跨年保留） */
export function formatShortDateTime(input: string | undefined | null): string {
  if (!input) {
    return ''
  }
  const date = new Date(input)
  if (Number.isNaN(date.getTime())) {
    return input
  }
  const now = new Date()
  const sameYear = date.getFullYear() === now.getFullYear()
  return sameYear
    ? `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
    : `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 时间字符串 → 'HH:mm'（打卡记录 / 时间线用） */
export function formatTime(input: string | undefined | null): string {
  if (!input) {
    return ''
  }
  const date = new Date(input)
  if (Number.isNaN(date.getTime())) {
    return input.length >= 16 ? input.slice(11, 16) : input
  }
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 'YYYY-MM-DD' → 今天相对描述（今天/昨天/n 天前/日期） */
export function formatRelativeDate(input: string | undefined | null): string {
  if (!input) {
    return ''
  }
  const today = formatDate(new Date())
  if (input === today) {
    return '今天'
  }
  const yesterday = formatDate(new Date(Date.now() - 86400000))
  if (input === yesterday) {
    return '昨天'
  }
  return input
}

const WEEKDAY_LABELS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

/** 'YYYY-MM-DD' → '11月8日'（时间线锚点用） */
export function formatMonthDay(input: string | undefined | null): string {
  if (!input) {
    return ''
  }
  const [, month, day] = input.split('-')
  if (!month || !day) {
    return input
  }
  return `${Number(month)}月${Number(day)}日`
}

/** 'YYYY-MM-DD' → '周五' */
export function formatWeekday(input: string | undefined | null): string {
  if (!input) {
    return ''
  }
  const date = new Date(`${input.slice(0, 10)}T00:00:00`)
  if (Number.isNaN(date.getTime())) {
    return ''
  }
  return WEEKDAY_LABELS[date.getDay()] ?? ''
}

/** 'YYYY-MM-DD' 是否今天 */
export function isToday(input: string | undefined | null): boolean {
  return Boolean(input) && input?.slice(0, 10) === formatDate(new Date())
}

/** 节令文案：日记天气 / 心情等 emoji 直接展示由页面控制，这里统一兜底 */
export function fallbackText(value: string | undefined | null, fallback = '—'): string {
  return value && value.trim() !== '' ? value : fallback
}

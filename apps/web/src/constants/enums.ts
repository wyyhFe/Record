/**
 * 枚举码表（D17 契约）
 *
 * 后端枚举一律 TINYINT 存储、JSON 输出/接收 int code：
 * - 请求体字段、查询参数一律传 code（数字）
 * - 响应里的枚举字段也是 code，用 labelOf() 转中文
 */

export const Visibility = {
  PRIVATE: 1,
  SHARED: 2,
  PUBLIC: 3
} as const

export const VISIBILITY_OPTIONS = [
  { label: '私有', value: Visibility.PRIVATE },
  { label: '共享', value: Visibility.SHARED },
  { label: '公开', value: Visibility.PUBLIC }
] as const

export const LedgerType = {
  INCOME: 1,
  EXPENSE: 2
} as const

export const LEDGER_TYPE_OPTIONS = [
  { label: '收入', value: LedgerType.INCOME },
  { label: '支出', value: LedgerType.EXPENSE }
] as const

export const LedgerTagType = {
  EXPENSE: 1,
  INCOME: 2
} as const

export const TagModule = {
  DIARY: 1,
  LEDGER: 2
} as const

export const MediaType = {
  IMAGE: 1,
  VIDEO: 2,
  AUDIO: 3
} as const

export const LocationSource = {
  CURRENT: 1,
  MANUAL: 2
} as const

export const Gender = {
  UNKNOWN: 0,
  MALE: 1,
  FEMALE: 2
} as const

export const GENDER_OPTIONS = [
  { label: '保密', value: Gender.UNKNOWN },
  { label: '男', value: Gender.MALE },
  { label: '女', value: Gender.FEMALE }
] as const

export const ResourceType = {
  DIARY: 1,
  LEDGER_ENTRY: 2
} as const

export const DevicePlatform = {
  WEB: 1,
  ADMIN: 2,
  ANDROID: 3,
  DESKTOP: 4
} as const

/** 通知业务类型（ReminderBusinessType） */
export const NotificationBusiness = {
  DIARY_DAILY: 1,
  LEDGER_DAILY: 2,
  LEDGER_MONTHLY: 3,
  MEMORIAL_DAY: 4
} as const

/** OAuth 第三方展示名 */
export const OAUTH_PROVIDERS = [
  { provider: 'GITHUB', label: 'GitHub' },
  { provider: 'GOOGLE', label: 'Google' }
] as const

/** 天气选项（写日记用，emoji 图标 + 文案；存储 emoji，预留外接数据源） */
export const WEATHER_OPTIONS = [
  { emoji: '☀️', label: '晴' },
  { emoji: '⛅', label: '多云' },
  { emoji: '☁️', label: '阴' },
  { emoji: '🌧️', label: '小雨' },
  { emoji: '⛈️', label: '雷阵雨' },
  { emoji: '🌦️', label: '阵雨' },
  { emoji: '🌈', label: '彩虹' },
  { emoji: '❄️', label: '雪' },
  { emoji: '🌫️', label: '雾' },
  { emoji: '🌪️', label: '大风' }
] as const

/** 心情选项（写日记用，emoji 图标 + 文案；存储 emoji，预留外接数据源） */
export const MOOD_OPTIONS = [
  { emoji: '😊', label: '开心' },
  { emoji: '😄', label: '大笑' },
  { emoji: '🥰', label: '心动' },
  { emoji: '😌', label: '平静' },
  { emoji: '😢', label: '难过' },
  { emoji: '😤', label: '生气' },
  { emoji: '😴', label: '困倦' },
  { emoji: '🤔', label: '思考' },
  { emoji: '😇', label: '感恩' },
  { emoji: '🎉', label: '兴奋' }
] as const

/** 通用 code → 中文映射查询；未收录时返回原值字符串 */
export function labelOf(
  map: Record<string | number, string>,
  code: number | string | undefined | null
): string {
  if (code === undefined || code === null) {
    return ''
  }
  return map[code] ?? String(code)
}

export const VISIBILITY_LABELS: Record<number, string> = {
  [Visibility.PRIVATE]: '私有',
  [Visibility.SHARED]: '共享',
  [Visibility.PUBLIC]: '公开'
}

export const LEDGER_TYPE_LABELS: Record<number, string> = {
  [LedgerType.INCOME]: '收入',
  [LedgerType.EXPENSE]: '支出'
}

export const GENDER_LABELS: Record<number, string> = {
  [Gender.UNKNOWN]: '保密',
  [Gender.MALE]: '男',
  [Gender.FEMALE]: '女'
}

export const RESOURCE_TYPE_LABELS: Record<number, string> = {
  [ResourceType.DIARY]: '日记',
  [ResourceType.LEDGER_ENTRY]: '记账流水'
}

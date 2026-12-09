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

/** IM 机器人类型（biz_user_notify_setting.webhook_type） */
export const WebhookType = {
  OFF: 0,
  FEISHU: 1,
  DINGTALK: 2,
  WECOM: 3,
  CUSTOM: 4
} as const

export const WEBHOOK_TYPE_OPTIONS = [
  { label: '关闭', value: WebhookType.OFF },
  { label: '飞书', value: WebhookType.FEISHU },
  { label: '钉钉', value: WebhookType.DINGTALK },
  { label: '企业微信', value: WebhookType.WECOM },
  { label: '自定义', value: WebhookType.CUSTOM }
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
  ANDROID: 3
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

/**
 * 腾讯天气文案 → WEATHER_OPTIONS 的 label（写日记自动填充用）。
 * 腾讯返回的天气现象比选项细（如「中雨」「雨夹雪」「霾」），按语义归并到最接近的一项；
 * 认不出（如「沙尘」「冰雹」）返回空串，保持用户手选，不硬塞。
 */
export function mapWeatherText(text?: string): string {
  if (!text) {
    return ''
  }
  const value = text.trim()
  if (!value) {
    return ''
  }
  const exact = WEATHER_OPTIONS.find((option) => option.label === value)
  if (exact) {
    return exact.label
  }
  if (/雷/.test(value)) {
    return '雷阵雨'
  }
  if (/阵雨/.test(value)) {
    return '阵雨'
  }
  if (/雨/.test(value)) {
    // 小雨/中雨/大雨/暴雨/雨夹雪统一归入「小雨」（选项里雨类只有这一档大雨量级不明显）
    return '小雨'
  }
  if (/雪/.test(value)) {
    return '雪'
  }
  if (/雾|霾/.test(value)) {
    return '雾'
  }
  if (/风/.test(value)) {
    return '大风'
  }
  if (/晴/.test(value)) {
    return '晴'
  }
  if (/云/.test(value)) {
    return '多云'
  }
  if (/阴/.test(value)) {
    return '阴'
  }
  return ''
}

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

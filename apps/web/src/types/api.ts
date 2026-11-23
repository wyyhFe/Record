/**
 * 后端契约类型（对应 lifeRecord-server）
 *
 * - ApiResponse 信封：common/model/ApiResponse.java（code=0 成功）
 * - 认证契约：docs/h5-refactor/02-认证契约.md v1.0
 * - Long 一律以字符串序列化（ToStringSerializer），避免 JS 精度丢失
 */

/** 后端统一响应信封 */
export interface ApiResponse<T> {
  code: number
  message: string
  data: T
  timestamp: string
}

/** 分页信封（后端 PageResult：list/pageNum/pageSize） */
export interface Pagination<T> {
  list: T[]
  total: number
  pageNum: number
  pageSize: number
}

/** 登录令牌（AuthTokenVO v2，02-认证契约 §4） */
export interface AuthTokenVO {
  accountId: string
  nickname: string
  avatarPath?: string
  accessToken: string
  refreshToken: string
  /** accessToken 有效期（秒） */
  expiresIn: number
  roles: string[]
  /** 账号是否已设置密码（OAuth-only 账号为 false） */
  hasPassword: boolean
  /** 初始/重置密码首次登录为 true，需引导修改密码 */
  requirePasswordChange: boolean
}

/** 当前账号资料（/auth/me → AccountProfileVO） */
export interface AccountProfile {
  accountId: string
  nickname: string
  avatarPath?: string
  /** 0=未知 1=男 2=女 */
  gender: number
  /** 脱敏手机号，如 138****1234 */
  phone?: string
  identities: IdentityItem[]
  hasPassword: boolean
  timezone: string
}

/** 第三方身份绑定项（GET /auth/identities、DELETE /auth/identities/{provider}） */
export interface IdentityItem {
  id: string
  provider: string
  providerUserId: string
  nickname?: string
  avatarUrl?: string
  boundAt: string
}

/** 登录设备（GET /auth/devices、DELETE /auth/devices/{id}） */
export interface DeviceItem {
  /** 后端 DeviceVO.id 为 Long 且未加 ToStringSerializer，序列化为 number */
  id: number
  /** 1=WEB 2=ADMIN 3=ANDROID 4=DESKTOP */
  platform: number
  platformName: string
  deviceName?: string
  lastIp?: string
  lastLoginAt?: string
  current: boolean
}

/** 通知中心（/notifications） */
export interface NotificationItem {
  id: string
  /** 1=日记提醒 2=记账提醒 3=月报 4=纪念日 */
  businessType: number
  businessDate: string
  targetId: string
  title: string
  content: string
  readFlag: boolean
  createdAt: string
}

/** 找回密码可选方式（POST /auth/password/forgot-options） */
export interface ForgotOption {
  provider: string
  label: string
}

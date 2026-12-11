import { API_BASE_URL } from '@/config/env'
import { request } from '@/api/request'
import { getDeviceId, getDeviceName } from '@/utils/device'
import type { AccountProfile, AuthTokenVO, DeviceItem, ForgotOption, IdentityItem } from '@/types/api'

// ==================== 登录 / 注册 / 会话 ====================

/** 手机号 + 密码注册（注册即登录，seed user 角色） */
export function register(data: { phone: string; password: string; nickname?: string }) {
  return request<AuthTokenVO>({ url: '/auth/register', method: 'POST', data })
}

/** 手机号 + 密码登录 */
export function phoneLogin(data: { phone: string; password: string }) {
  return request<AuthTokenVO>({ url: '/auth/phone-login', method: 'POST', data })
}

/** 刷新令牌（拦截器内部也会调；头携带见 request.ts） */
export function refreshToken(data: { refreshToken: string }) {
  return request<AuthTokenVO>({ url: '/auth/refresh', method: 'POST', data })
}

/** 登出（销毁当前设备会话） */
export function logout() {
  return request<null>({ url: '/auth/logout', method: 'POST' })
}

/** 当前账号档案（含脱敏手机号/绑定身份/时区） */
export function fetchMe() {
  return request<AccountProfile>({ url: '/auth/me', method: 'GET' })
}

// ==================== OAuth（GitHub / Google） ====================

/** 跳转第三方登录（GET 302，浏览器直接导航）；设备标识随 state 带回回调，否则后端只能随机建设备 */
export function navigateToOAuthLogin(provider: string): void {
  const params = new URLSearchParams({
    clientDevice: getDeviceId(),
    clientPlatform: 'WEB',
    clientDeviceName: getDeviceName()
  })
  window.location.href = `${API_BASE_URL}/auth/${provider}/authorize?${params.toString()}`
}

/** 生成绑定授权页 URL（JSON 返回，供页面跳转） */
export function buildBindAuthorizeUrl(provider: string) {
  return request<{ authorizeUrl: string }>({
    url: `/auth/${provider}/bind/authorize`,
    method: 'GET'
  })
}

// ==================== 密码管理 ====================

/** 修改密码（OAuth-only 账号 oldPassword 传空串跳过旧密码校验） */
export function changePassword(data: { oldPassword?: string; newPassword: string }) {
  return request<null>({ url: '/auth/password/change', method: 'PUT', data })
}

/** 找回密码可选用方式（无账号返回空列表，不暴露注册与否） */
export function fetchForgotOptions(phone: string) {
  return request<ForgotOption[]>({ url: '/auth/password/forgot-options', method: 'POST', data: { phone } })
}

/**
 * 发起找回密码：POST /auth/password/forgot 是 302 跳到 OAuth 授权页，
 * fetch 无法跨域读 Location，这里用隐藏表单做真实浏览器导航。
 */
export function navigateToForgotOAuth(phone: string, provider: string): void {
  const form = document.createElement('form')
  form.method = 'POST'
  form.action = `${API_BASE_URL}/auth/password/forgot`
  form.style.display = 'none'

  const phoneInput = document.createElement('input')
  phoneInput.name = 'phone'
  phoneInput.value = phone
  const providerInput = document.createElement('input')
  providerInput.name = 'provider'
  providerInput.value = provider

  form.append(phoneInput, providerInput)
  document.body.append(form)
  form.submit()
  form.remove()
}

/** 用重置票据设置新密码（踢全部会话，需重新登录） */
export function resetPassword(data: { resetToken: string; newPassword: string }) {
  return request<null>({ url: '/auth/password/reset', method: 'POST', data })
}

// ==================== 身份绑定 / 设备管理 ====================

/** 我的第三方绑定列表 */
export function fetchIdentities() {
  return request<IdentityItem[]>({ url: '/auth/identities', method: 'GET' })
}

/** 解绑第三方（守卫：至少保留一种可登录方式，否则 40008） */
export function unbindIdentity(provider: string) {
  return request<null>({ url: `/auth/identities/${provider}`, method: 'DELETE' })
}

/** 在线设备列表（当前设备 current=true） */
export function fetchDevices() {
  return request<DeviceItem[]>({ url: '/auth/devices', method: 'GET' })
}

/** 移除设备（不可移除当前设备） */
export function removeDevice(id: number) {
  return request<null>({ url: `/auth/devices/${id}`, method: 'DELETE' })
}

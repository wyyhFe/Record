import axios, {
  type AxiosError,
  type AxiosInstance,
  type AxiosRequestConfig,
  type AxiosResponse
} from 'axios'

declare module 'axios' {
  interface AxiosRequestConfig {
    /** 跳过全局 loading 进度条（默认 false） */
    skipLoadingBar?: boolean
  }
}

import { API_BASE_URL, AGENT_BASE_URL } from '@/config/env'
import type { ApiResponse, AuthTokenVO } from '@/types/api'
import { getDeviceId, getDeviceName } from '@/utils/device'
import { tokenStorage } from '@/utils/token-storage'
import { loadingBar } from '@/utils/loading-bar'

/** 业务错误：HTTP 200 但 code !== 0 */
export class ApiError extends Error {
  readonly code: number

  constructor(code: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.code = code
  }
}

/** 多端会话头（DeviceContextResolver 契约）：每台浏览器一个会话 */
function deviceHeaders(): Record<string, string> {
  return {
    'X-Client-Device': getDeviceId(),
    'X-Client-Platform': 'WEB',
    'X-Client-Device-Name': getDeviceName()
  }
}

export const http = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000
})

/** AI 域（Python agent）专用实例：baseURL 指向 /agent，复用同一套鉴权/刷新拦截器 */
export const agentHttp = axios.create({
  baseURL: AGENT_BASE_URL,
  timeout: 30000
})

/** 请求拦截：注入 Bearer token + 多端设备头（业务/agent 共用） */
function attachRequestInterceptor(instance: AxiosInstance): void {
  instance.interceptors.request.use((config) => {
    if (!config.skipLoadingBar) {
      loadingBar.start()
    }
    const accessToken = tokenStorage.getAccessToken()
    if (accessToken) {
      config.headers.Authorization = `Bearer ${accessToken}`
    }
    Object.assign(config.headers, deviceHeaders())
    return config
  })
}

/** 单飞刷新：并发 401 只触发一次 refresh，其余等待同一 Promise */
let refreshingPromise: Promise<string> | null = null

async function refreshAccessToken(): Promise<string> {
  const refreshToken = tokenStorage.getRefreshToken()
  if (!refreshToken) {
    throw new Error('missing refresh token')
  }
  // 独立 axios 实例，避免被本模块拦截器再次套 401 逻辑；
  // 必须带 X-Client-Device（后端 refresh 校验 token 内 deviceId 与请求头一致）
  const response = await axios.post<ApiResponse<AuthTokenVO>>(
    `${API_BASE_URL}/auth/refresh`,
    { refreshToken },
    { headers: deviceHeaders() }
  )
  const body = response.data
  if (body.code !== 0 || !body.data?.accessToken) {
    throw new Error(body.message || 'refresh failed')
  }
  tokenStorage.save(body.data.accessToken, body.data.refreshToken)
  return body.data.accessToken
}

async function redirectToLogin(): Promise<void> {
  if (window.location.pathname === '/login') {
    return
  }
  const redirect = encodeURIComponent(window.location.pathname + window.location.search)
  // 用路由跳转而非整页重载：Capacitor 壳内 location.assign 会重建 WebView（丢失 SPA 状态、闪屏），
  // router.push 在 H5 与原生壳内行为一致。动态 import 规避 router↔request 的循环依赖风险。
  const { router } = await import('@/router')
  await router.replace(`/login?redirect=${redirect}`)
}

/** 已触发过静默刷新重试的请求配置集合 */
const retriedConfigs = new WeakSet<object>()

/** 响应拦截：loading 收尾 + 401 单飞刷新重试（重试打回各自实例） */
function attachResponseInterceptor(instance: AxiosInstance): void {
  instance.interceptors.response.use(
    (response: AxiosResponse) => {
      if (!response.config.skipLoadingBar) {
        loadingBar.done()
      }
      return response
    },
    async (error: AxiosError) => {
      const config = error.config
      if (config && !config.skipLoadingBar) {
        loadingBar.done()
      }
      const isUnauthorized = error.response?.status === 401

      if (isUnauthorized && config && !retriedConfigs.has(config)) {
        retriedConfigs.add(config)
        try {
          if (!refreshingPromise) {
            refreshingPromise = refreshAccessToken().finally(() => {
              refreshingPromise = null
            })
          }
          const accessToken = await refreshingPromise
          config.headers.Authorization = `Bearer ${accessToken}`
          return instance.request(config)
        } catch {
          tokenStorage.clear()
          await redirectToLogin()
        }
      }

      return Promise.reject(error)
    }
  )
}

;[http, agentHttp].forEach((instance) => {
  attachRequestInterceptor(instance)
  attachResponseInterceptor(instance)
})

/**
 * 统一请求入口：解包 ApiResponse 信封，业务失败抛 ApiError。
 * 页面层拿到的一律是 data 本体，不感知信封结构。
 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await http.request<ApiResponse<T>>(config)
  const body = response.data
  if (body.code !== 0) {
    throw new ApiError(body.code, body.message)
  }
  return body.data
}

/**
 * AI 域请求入口：走 /agent 前缀（Python agent），同样解包 ApiResponse 信封。
 * agent 侧保持与 Java 一致的 ApiResponse{code,message,data} 契约。
 */
export async function agentRequest<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await agentHttp.request<ApiResponse<T>>(config)
  const body = response.data
  if (body.code !== 0) {
    throw new ApiError(body.code, body.message)
  }
  return body.data
}

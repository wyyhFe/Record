import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { fetchMe, logout as logoutApi, phoneLogin, register } from '@/api/auth'
import type { AuthTokenVO } from '@/types/api'
import { tokenStorage } from '@/utils/token-storage'

/**
 * 认证状态：token 持久化在 tokenStorage，store 镜像登录态与账号档案。
 * PC 端无静默重登层，401 → refresh（request.ts 单飞）→ 失败跳登录页。
 */
export const useAuthStore = defineStore('auth', () => {
  const hasToken = ref(tokenStorage.getAccessToken() !== null)
  const accountId = ref<string | null>(null)
  const nickname = ref<string | null>(null)
  const avatarPath = ref<string | null>(null)
  const roles = ref<string[]>([])
  const hasPassword = ref(true)
  const profileLoaded = ref(false)

  const isLoggedIn = computed(() => hasToken.value)

  /** 登录/注册/OAuth 回调共用的令牌落地（>2 处使用，收敛于此） */
  function applyToken(token: AuthTokenVO): void {
    tokenStorage.save(token.accessToken, token.refreshToken)
    hasToken.value = true
    accountId.value = token.accountId
    nickname.value = token.nickname || null
    avatarPath.value = token.avatarPath ?? null
    roles.value = token.roles ?? []
    hasPassword.value = token.hasPassword
    profileLoaded.value = true
  }

  async function login(phone: string, password: string): Promise<void> {
    applyToken(await phoneLogin({ phone, password }))
  }

  async function signUp(phone: string, password: string, nickname?: string): Promise<void> {
    applyToken(await register({ phone, password, nickname }))
  }

  /** OAuth 回调页令牌落地（后端 query 不带 accountId/hasPassword，档案由 loadProfile 回填） */
  function handleOAuthToken(token: AuthTokenVO): void {
    applyToken(token)
    profileLoaded.value = token.accountId !== ''
  }

  async function loadProfile(): Promise<void> {
    if (profileLoaded.value || !isLoggedIn.value) {
      return
    }
    const profile = await fetchMe()
    accountId.value = profile.accountId
    nickname.value = profile.nickname
    avatarPath.value = profile.avatarPath ?? null
    roles.value = []
    hasPassword.value = profile.hasPassword
    profileLoaded.value = true
  }

  async function logout(): Promise<void> {
    try {
      await logoutApi()
    } finally {
      tokenStorage.clear()
      hasToken.value = false
      accountId.value = null
      nickname.value = null
      avatarPath.value = null
      roles.value = []
      hasPassword.value = true
      profileLoaded.value = false
    }
  }

  return {
    accountId,
    nickname,
    avatarPath,
    roles,
    hasPassword,
    isLoggedIn,
    profile: computed(() => (nickname.value ? { nickname: nickname.value, avatarPath: avatarPath.value } : null)),
    login,
    signUp,
    handleOAuthToken,
    loadProfile,
    logout
  }
})

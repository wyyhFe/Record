const ACCESS_TOKEN_KEY = 'lr:access-token'
const REFRESH_TOKEN_KEY = 'lr:refresh-token'

/**
 * 双 token 本地存储。
 * H5 用 localStorage（同源 HTTPS 下可接受），
 * TODO: 评估 refreshToken 迁移到 HttpOnly Cookie。
 */
export const tokenStorage = {
  getAccessToken(): string | null {
    return localStorage.getItem(ACCESS_TOKEN_KEY)
  },
  getRefreshToken(): string | null {
    return localStorage.getItem(REFRESH_TOKEN_KEY)
  },
  save(accessToken: string, refreshToken: string): void {
    localStorage.setItem(ACCESS_TOKEN_KEY, accessToken)
    localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
  },
  clear(): void {
    localStorage.removeItem(ACCESS_TOKEN_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
  }
}

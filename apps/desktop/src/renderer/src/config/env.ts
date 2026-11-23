/**
 * 后端 API 基础地址。
 * - 开发态（electron-vite dev / vite 预览）：走 renderer dev server 代理，`/api` 相对路径（proxy → http://127.0.0.1:8080）。
 * - 生产态（electron-vite build + 主进程静态服务器）：无反代，直接指向后端地址（同源 CORS 已允许 http://127.0.0.1:*）。
 */
export const API_BASE_URL = import.meta.env.DEV
  ? (import.meta.env.VITE_API_BASE_URL || '/api')
  : (import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8080/api')

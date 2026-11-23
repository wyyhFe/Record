/** 后端 API 基础地址：开发走 vite 代理，生产走 nginx 同源反代 */
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api'

/** 后端 API 基础地址：开发走 vite 代理，生产走 nginx 同源反代 */
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api'

/** AI 域（Python agent）基础地址：域分割后 AI 能力由 /agent/* 提供，与业务 /api/* 分离 */
export const AGENT_BASE_URL = import.meta.env.VITE_AGENT_BASE_URL || '/agent'

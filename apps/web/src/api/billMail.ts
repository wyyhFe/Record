/**
 * 账单邮箱 API（/bill-mail）：QQ 邮箱监听配置、导入记录、填码导入。
 * Long 一律字符串（后端 ToStringSerializer）。
 */
import { request } from '@/api/request'
import type { Pagination } from '@/types/api'

/** 邮箱监听配置（GET/POST /bill-mail/config → BillMailConfigVO） */
export interface BillMailConfig {
  id: string
  email: string
  /** 授权码尾 4 位提示，如 "****abcd"；未取到为 null */
  authCodeHint?: string | null
  enabled: boolean
  lastCheckAt?: string | null
  lastError?: string | null
}

/** 导入记录状态 */
export type BillMailRecordStatus = 'PENDING_CODE' | 'IMPORTED' | 'FAILED' | 'DISMISSED'

/** 导入记录（GET /bill-mail/records → BillMailRecordVO） */
export interface BillMailRecord {
  id: string
  subject?: string
  fromAddr?: string
  attachmentName?: string
  /** 账单区间起始，如 2026-01-01 */
  periodStart?: string
  periodEnd?: string
  status: BillMailRecordStatus
  importedCount?: number
  errorMessage?: string | null
  receivedAt?: string
  /** zip 附件是否仍可导入（超保留期被清理后为 false） */
  zipAvailable: boolean
}

/** 导入结果（POST /bill-mail/records/{id}/import → BillMailImportResultVO） */
export interface BillMailImportResult {
  recordId: string
  status: string
  importedCount: number
  skippedRows: number
  /** 解析失败的行（最多 20 条） */
  failedRows: string[]
  bookId?: string
  bookName?: string
}

export interface SaveBillMailConfigPayload {
  email: string
  /** 创建必填；更新留空沿用旧授权码 */
  authCode?: string
  enabled?: boolean
}

/** 查询邮箱监听配置；未配置返回 null */
export function fetchBillMailConfig() {
  return request<BillMailConfig | null>({ url: '/bill-mail/config', method: 'GET' })
}

/** 保存邮箱监听配置（服务端会先做一次 IMAP 连通校验） */
export function saveBillMailConfig(data: SaveBillMailConfigPayload) {
  return request<BillMailConfig>({ url: '/bill-mail/config', method: 'POST', data })
}

/** 分页查询导入记录；status 不传查全部 */
export function fetchBillMailRecords(params: { current?: number; size?: number; status?: string }) {
  const query = new URLSearchParams()
  if (params.current) query.set('current', String(params.current))
  if (params.size) query.set('size', String(params.size))
  if (params.status) query.set('status', params.status)
  const qs = query.toString()
  return request<Pagination<BillMailRecord>>({
    url: `/bill-mail/records${qs ? `?${qs}` : ''}`,
    method: 'GET'
  })
}

/** 填解压码并导入账单（bookId 不传 = 默认第一个账本） */
export function importBillMailRecord(id: string, data: { password: string; bookId?: string }) {
  return request<BillMailImportResult>({
    url: `/bill-mail/records/${id}/import`,
    method: 'POST',
    data
  })
}

/** 忽略一封待导入邮件 */
export function dismissBillMailRecord(id: string) {
  return request<null>({ url: `/bill-mail/records/${id}/dismiss`, method: 'POST' })
}

/** 手动检查邮箱一次，返回新增记录数 */
export function checkBillMailNow() {
  return request<number>({ url: '/bill-mail/check-now', method: 'POST' })
}

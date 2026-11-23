import { request } from '@/api/request'
import type { Pagination } from '@/types/api'
import type { LedgerBook } from '@/types/domain'

/** 账本列表 */
export function fetchBooks(params?: { current?: number; size?: number }) {
  const query = new URLSearchParams()
  if (params?.current) query.set('current', String(params.current))
  if (params?.size) query.set('size', String(params.size))
  const qs = query.toString()
  return request<Pagination<LedgerBook>>({ url: `/books/list${qs ? `?${qs}` : ''}`, method: 'GET' })
}

/** 创建账本 */
export function createBook(data: { name: string; description?: string }) {
  return request<LedgerBook>({ url: '/books/create', method: 'POST', data })
}

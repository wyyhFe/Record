import { request } from '@/api/request'
import type { Id, LedgerEntryPayload } from '@/types/domain'

/** 新增记账流水 */
export function createLedgerEntry(data: LedgerEntryPayload) {
  return request<null>({ url: '/ledger/entries/create', method: 'POST', data })
}

/** 更新记账流水 */
export function updateLedgerEntry(id: Id, data: LedgerEntryPayload) {
  return request<null>({ url: `/ledger/entries/update/${id}`, method: 'PUT', data })
}

/** 删除记账流水（进回收站） */
export function deleteLedgerEntry(id: Id) {
  return request<null>({ url: `/ledger/entries/delete/${id}`, method: 'DELETE' })
}

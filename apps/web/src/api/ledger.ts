import { request } from '@/api/request'
import type { Pagination } from '@/types/api'
import type { Id, LedgerEntry, LedgerYearStatistics, PeriodStatistics } from '@/types/domain'

/** 区间统计（周/月/年共用）；type 1=收入 2=支出 */
export function fetchPeriodStatistics(params: {
  startDate: string
  endDate: string
  type?: number
  bookId?: Id
}) {
  const query = new URLSearchParams({ startDate: params.startDate, endDate: params.endDate })
  if (params.type) query.set('type', String(params.type))
  if (params.bookId) query.set('bookId', params.bookId)
  return request<PeriodStatistics>({
    url: `/ledger/statistics/period?${query.toString()}`,
    method: 'GET'
  })
}

/** 某年某月账单明细 */
export function fetchMonthLedger(year: number, month: number, bookId?: Id) {
  const query = `year=${year}&month=${month}${bookId ? `&bookId=${bookId}` : ''}`
  return request<Pagination<LedgerEntry>>({ url: `/ledger/entries/month?${query}`, method: 'GET' })
}

/** 年度标签统计 */
export function fetchYearStatistics(year: number, bookId?: Id) {
  const query = `year=${year}${bookId ? `&bookId=${bookId}` : ''}`
  return request<LedgerYearStatistics>({ url: `/ledger/statistics/year?${query}`, method: 'GET' })
}

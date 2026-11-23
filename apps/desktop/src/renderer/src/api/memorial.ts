import { request } from '@/api/request'
import type { Pagination } from '@/types/api'
import type { Id, MemorialDay, MemorialDayPayload } from '@/types/domain'

/** 纪念日列表 */
export function fetchMemorialDays(page = 1, size = 20) {
  return request<Pagination<MemorialDay>>({
    url: `/memorial-days/list?current=${page}&size=${size}`,
    method: 'GET'
  })
}

/** 创建纪念日 */
export function createMemorialDay(data: MemorialDayPayload) {
  return request<MemorialDay>({ url: '/memorial-days/create', method: 'POST', data })
}

/** 更新纪念日 */
export function updateMemorialDay(id: Id, data: MemorialDayPayload) {
  return request<MemorialDay>({ url: `/memorial-days/update/${id}`, method: 'PUT', data })
}

/** 删除纪念日 */
export function deleteMemorialDay(id: Id) {
  return request<null>({ url: `/memorial-days/delete/${id}`, method: 'DELETE' })
}

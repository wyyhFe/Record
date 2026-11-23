import { request } from '@/api/request'
import type { RecycleBinItem } from '@/types/domain'

/** 回收站列表（resourceType 1=日记 2=记账流水） */
export function fetchRecycleBinList() {
  return request<RecycleBinItem[]>({ url: '/recycle-bin/list', method: 'GET' })
}

/** 恢复 */
export function restoreRecycleBinItem(recycleId: string, resourceId: string) {
  return request<null>({
    url: `/recycle-bin/restore/${recycleId}?resourceId=${resourceId}`,
    method: 'POST'
  })
}

/** 彻底删除 */
export function forceDeleteRecycleBinItem(recycleId: string, resourceId: string) {
  return request<null>({
    url: `/recycle-bin/force-delete/${recycleId}?resourceId=${resourceId}`,
    method: 'DELETE'
  })
}

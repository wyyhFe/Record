import { request } from '@/api/request'
import type { RecycleBinItem } from '@/types/domain'

/** 回收站列表（targetType 1=日记 2=文章） */
export function fetchRecycleBinList() {
  return request<RecycleBinItem[]>({ url: '/recycle-bin/list', method: 'GET' })
}

/** 恢复 */
export function restoreRecycleBinItem(recycleId: string, targetId: string) {
  return request<null>({
    url: `/recycle-bin/restore/${recycleId}?targetId=${targetId}`,
    method: 'POST'
  })
}

/** 彻底删除 */
export function forceDeleteRecycleBinItem(recycleId: string, targetId: string) {
  return request<null>({
    url: `/recycle-bin/force-delete/${recycleId}?targetId=${targetId}`,
    method: 'DELETE'
  })
}

import { request } from '@/api/request'
import type { CreateCheckinTaskPayload } from '@/types/domain'

/** 创建打卡任务 */
export function createCheckinTask(data: CreateCheckinTaskPayload) {
  return request<null>({ url: '/checkin/tasks/create', method: 'POST', data })
}

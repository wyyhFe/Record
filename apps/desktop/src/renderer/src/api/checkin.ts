import { request } from '@/api/request'
import type { Pagination } from '@/types/api'
import type {
  CheckinDayDetail,
  CheckinSubmitPayload,
  CheckinTag,
  CheckinTask,
  CheckinUpdatePayload,
  HeatmapData,
  Id,
  Medal
} from '@/types/domain'

/** 打卡任务列表 */
export function fetchCheckinTasks() {
  return request<Pagination<CheckinTask>>({ url: '/checkin/tasks/list', method: 'GET' })
}

/** 删除打卡任务 */
export function deleteCheckinTask(taskId: Id) {
  return request<null>({ url: `/checkin/tasks/delete/${taskId}`, method: 'DELETE' })
}

/** 完成打卡 */
export function submitCheckin(taskId: Id, data?: CheckinSubmitPayload) {
  return request<null>({ url: `/checkin/records/check/${taskId}`, method: 'POST', data })
}

/** 编辑打卡记录（备注/心情/标签/附件） */
export function updateCheckinRecord(recordId: Id, data: CheckinUpdatePayload) {
  return request<null>({ url: `/checkin/records/update/${recordId}`, method: 'PUT', data })
}

/** 某日打卡（按任务分组，旧版） */
export function fetchCheckinDayDetail(date: string) {
  return request<CheckinTask[]>({
    url: `/checkin/day-detail?date=${encodeURIComponent(date)}`,
    method: 'GET'
  })
}

/** 某日打卡时间线 */
export function fetchCheckinDayTimeline(date: string) {
  return request<CheckinDayDetail>({
    url: `/checkin/day/timeline?date=${encodeURIComponent(date)}`,
    method: 'GET'
  })
}

/** 热力图（月维度） */
export function fetchCheckinHeatmap(year: number, month: number) {
  return request<HeatmapData>({ url: `/checkin/heatmap?year=${year}&month=${month}`, method: 'GET' })
}

/** 打卡标签列表 */
export function fetchCheckinTags() {
  return request<CheckinTag[]>({ url: '/checkin/tags', method: 'GET' })
}

/** 创建自定义打卡标签 */
export function createCheckinTag(data: { name: string; icon?: string }) {
  return request<CheckinTag>({ url: '/checkin/tags', method: 'POST', data })
}

/** 删除打卡标签 */
export function deleteCheckinTag(id: Id) {
  return request<null>({ url: `/checkin/tags/${id}`, method: 'DELETE' })
}

/** 勋章列表 */
export function fetchMedals() {
  return request<Medal[]>({ url: '/checkin/medals', method: 'GET' })
}

/** 补卡 */
export function mendCheckin(taskId: Id, mendDate: string) {
  return request<null>({ url: '/checkin/records/mend', method: 'POST', data: { taskId, mendDate } })
}

/** 当月剩余补卡次数 */
export function fetchMendRemaining() {
  return request<number>({ url: '/checkin/mend-remaining', method: 'GET' })
}

import { request } from '@/api/request'
import type { NotificationItem } from '@/types/api'

/** 通知列表（unreadOnly=true 只看未读；limit 默认 20 上限 100） */
export function fetchNotifications(params?: { unreadOnly?: boolean; limit?: number }) {
  const query = new URLSearchParams()
  if (params?.unreadOnly) query.set('unreadOnly', 'true')
  if (params?.limit) query.set('limit', String(params.limit))
  return request<NotificationItem[]>({
    url: `/notifications${query.size > 0 ? `?${query.toString()}` : ''}`,
    method: 'GET'
  })
}

/** 未读数（tabbar 角标） */
export function fetchUnreadCount() {
  return request<number>({ url: '/notifications/unread-count', method: 'GET' })
}

/** 标记已读 */
export function markNotificationRead(id: string) {
  return request<null>({ url: `/notifications/${id}/read`, method: 'PUT' })
}

/** 全部已读 */
export function markAllNotificationsRead() {
  return request<null>({ url: '/notifications/read-all', method: 'PUT' })
}

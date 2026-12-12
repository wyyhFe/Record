import { request } from '@/api/request'
import type { ReminderSetting } from '@/types/domain'

/** 提醒设置（日记 / 纪念日两个开关，站内信） */
export function fetchReminderSettings() {
  return request<ReminderSetting>({ url: '/reminders/settings', method: 'GET' })
}

/** 保存提醒设置 */
export function saveReminderSettings(data: ReminderSetting) {
  return request<ReminderSetting>({ url: '/reminders/settings', method: 'PUT', data })
}

/** 手动触发日记提醒（调试/演示用） */
export function triggerDiaryReminder() {
  return request<null>({ url: '/reminders/trigger/diary', method: 'POST' })
}

/** 手动触发纪念日提醒 */
export function triggerMemorialReminder() {
  return request<null>({ url: '/reminders/trigger/memorial', method: 'POST' })
}

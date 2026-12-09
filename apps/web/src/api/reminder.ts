import { request } from '@/api/request'
import type { NotifySetting, ReminderSetting } from '@/types/domain'

/** 提醒设置（v2 四开关，站内信） */
export function fetchReminderSettings() {
  return request<ReminderSetting>({ url: '/reminders/settings', method: 'GET' })
}

/** 保存提醒设置 */
export function saveReminderSettings(data: ReminderSetting) {
  return request<ReminderSetting>({ url: '/reminders/settings', method: 'PUT', data })
}

/** 投递设置（IM 机器人 webhook） */
export function fetchNotifySetting() {
  return request<NotifySetting>({ url: '/reminders/notify-setting', method: 'GET' })
}

/** 保存投递设置 */
export function saveNotifySetting(data: NotifySetting) {
  return request<NotifySetting>({ url: '/reminders/notify-setting', method: 'PUT', data })
}

/** 发送测试消息到已配置的 webhook */
export function testNotifySetting() {
  return request<boolean>({ url: '/reminders/notify-setting/test', method: 'POST' })
}

/** 手动触发日记提醒（调试/演示用） */
export function triggerDiaryReminder() {
  return request<null>({ url: '/reminders/trigger/diary', method: 'POST' })
}

/** 手动触发记账提醒 */
export function triggerLedgerReminder() {
  return request<null>({ url: '/reminders/trigger/ledger', method: 'POST' })
}

/** 手动触发月报提醒 */
export function triggerMonthlyReminder() {
  return request<null>({ url: '/reminders/trigger/monthly', method: 'POST' })
}

/** 手动触发纪念日提醒 */
export function triggerMemorialReminder() {
  return request<null>({ url: '/reminders/trigger/memorial', method: 'POST' })
}

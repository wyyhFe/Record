import { request } from '@/api/request'
import type { CalendarDayDetail, CalendarSummaryResult } from '@/types/domain'

/** 今年有日记的天数（首页） */
export function fetchYearlyDiaryCount() {
  return request<number>({ url: '/calendar/yearly-diary-count', method: 'GET' })
}

/** 近 N 天日历摘要（首页时间轴） */
export function fetchCalendarSummaryRecent(days = 7) {
  return request<CalendarSummaryResult>({ url: `/calendar/summary-recent?days=${days}`, method: 'GET' })
}

/** 某天聚合详情（日记+打卡+纪念日） */
export function fetchCalendarDayDetail(date: string) {
  return request<CalendarDayDetail>({
    url: `/calendar/day-detail?date=${encodeURIComponent(date)}`,
    method: 'GET'
  })
}

/** 那年今日 */
export function fetchOnThisDay(date: string) {
  return request<CalendarDayDetail>({
    url: `/memories/on-this-day?date=${encodeURIComponent(date)}`,
    method: 'GET'
  })
}

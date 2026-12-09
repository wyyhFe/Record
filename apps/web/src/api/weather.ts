import { request } from '@/api/request'
import type { WeatherNow } from '@/types/domain'

/** 当前天气实况（写日记定位后自动填充；后端按 adcode 缓存 30 分钟） */
export function fetchCurrentWeather(adcode: string) {
  return request<WeatherNow>({
    url: '/weather/current',
    method: 'GET',
    params: { adcode }
  })
}

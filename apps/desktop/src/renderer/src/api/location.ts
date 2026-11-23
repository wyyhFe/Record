import { request } from '@/api/request'
import type { DiaryLocationInput } from '@/types/domain'

/** 逆地理编码：经纬度 → 结构化地址（写日记"当前位置"用） */
export function reverseGeocode(latitude: number, longitude: number) {
  return request<DiaryLocationInput>({
    url: '/locations/reverse-geocode',
    method: 'POST',
    data: { latitude, longitude }
  })
}

import { request } from '@/api/request'
import type { DiaryLocationInput } from '@/types/domain'

/** 逆地理编码结果（LocationVO）：在定位入参基础上多返回 adcode，供天气接口直接使用 */
export interface ReverseGeocodeResult extends DiaryLocationInput {
  /** 行政区划代码（如 440305），天气查询入参 */
  adcode?: string
}

/** 逆地理编码：经纬度 → 结构化地址（写日记"当前位置"用） */
export function reverseGeocode(latitude: number, longitude: number) {
  return request<ReverseGeocodeResult>({
    url: '/locations/reverse-geocode',
    method: 'POST',
    data: { latitude, longitude }
  })
}

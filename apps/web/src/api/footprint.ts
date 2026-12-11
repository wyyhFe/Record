import { request } from '@/api/request'
import type {
  DiaryFootprint,
  FootprintContentType,
  FootprintDetail,
  Id
} from '@/types/domain'

export interface FootprintQuery {
  startDate?: string
  endDate?: string
  province?: string
  city?: string
  contentType?: FootprintContentType
}

function buildQuery(params: Record<string, string | undefined>): string {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value) {
      query.set(key, value)
    }
  })
  const suffix = query.toString()
  return suffix ? `?${suffix}` : ''
}

/**
 * 足迹地图数据：统计 + 筛选分面 + 点位。
 * 地图标记、底部列表、统计都吃这一份，保证三处口径一致。
 */
export function fetchFootprint(params: FootprintQuery = {}) {
  const suffix = buildQuery({
    startDate: params.startDate,
    endDate: params.endDate,
    province: params.province,
    city: params.city,
    contentType: params.contentType === 'ALL' ? undefined : params.contentType
  })
  return request<DiaryFootprint>({ url: `/diaries/footprint${suffix}`, method: 'GET' })
}

/** 相册弹窗按需数据：正文摘要 + 全部图片（只在自己账号的日记里取） */
export function fetchFootprintDetails(ids: Id[]) {
  const value = ids.map((id) => String(id)).join(',')
  return request<FootprintDetail[]>({
    url: `/diaries/footprint/details?ids=${encodeURIComponent(value)}`,
    method: 'GET'
  })
}
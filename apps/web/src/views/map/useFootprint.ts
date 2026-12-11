import { computed, reactive, ref, watch } from 'vue'
import { fetchFootprint } from '@/api/footprint'
import type { DiaryFootprint, FootprintContentType, FootprintPoint } from '@/types/domain'
import { displayLatLng } from '@/utils/coord'

export type FootprintMode = 'diary' | 'place'
export type TimePreset = 'all' | 'thisYear' | 'lastYear' | 'custom'
/** 地点筛选：只去过一次 / 多次 / 常去 */
export type PlaceStreak = 'all' | 'once' | 'multi' | 'frequent'

/** 上了地图的点：坐标已按来源转成腾讯底图口径（GCJ-02） */
export interface MapPoint extends FootprintPoint {
  key: string
  /** 展示用纬度（不是库里的原值） */
  lat: number
  /** 展示用经度（不是库里的原值） */
  lng: number
}

/** 归一化后的地点（同 placeKey 的日记合成一个） */
export interface FootprintPlace {
  key: string
  name: string
  city?: string
  province?: string
  district?: string
  count: number
  firstDate?: string
  lastDate?: string
  coverImage?: string
  lat: number
  lng: number
  points: MapPoint[]
}

export interface FootprintFiltersState {
  preset: TimePreset
  range: [string, string] | null
  province: string
  city: string
  contentType: FootprintContentType
  streak: PlaceStreak
}

const FREQUENT_THRESHOLD = 3

function defaultFilters(): FootprintFiltersState {
  return {
    preset: 'all',
    range: null,
    province: '',
    city: '',
    contentType: 'ALL',
    streak: 'all'
  }
}

/** 时间预设 → 查询区间（今年/去年按自然年算） */
function rangeOf(filters: FootprintFiltersState): { startDate?: string; endDate?: string } {
  const now = new Date()
  const year = now.getFullYear()
  if (filters.preset === 'thisYear') {
    return { startDate: `${year}-01-01`, endDate: `${year}-12-31` }
  }
  if (filters.preset === 'lastYear') {
    return { startDate: `${year - 1}-01-01`, endDate: `${year - 1}-12-31` }
  }
  if (filters.preset === 'custom' && filters.range) {
    return { startDate: filters.range[0], endDate: filters.range[1] }
  }
  return {}
}

function placeNameOf(point: FootprintPoint): string {
  return point.locationName || point.district || point.city || point.address || '未命名地点'
}

export function useFootprint() {
  const data = ref<DiaryFootprint | null>(null)
  const loading = ref(false)
  const error = ref('')
  const filters = reactive<FootprintFiltersState>(defaultFilters())

  // 请求序号：筛选切换很快时，旧响应回来得晚会覆盖新结果
  let sequence = 0

  async function load(): Promise<void> {
    const current = ++sequence
    loading.value = true
    error.value = ''
    try {
      const range = rangeOf(filters)
      const result = await fetchFootprint({
        ...range,
        province: filters.province || undefined,
        city: filters.city || undefined,
        contentType: filters.contentType
      })
      if (current !== sequence) {
        return
      }
      data.value = result
    } catch (err) {
      if (current !== sequence) {
        return
      }
      error.value = err instanceof Error ? err.message : '足迹数据加载失败'
      data.value = null
    } finally {
      if (current === sequence) {
        loading.value = false
      }
    }
  }

  watch(filters, load, { deep: true, immediate: true })

  function resetFilters(): void {
    Object.assign(filters, defaultFilters())
  }

  /** 有坐标的日记，坐标已转成地图口径 */
  const points = computed<MapPoint[]>(() =>
    (data.value?.points ?? []).map((point) => {
      const { lat, lng } = displayLatLng(point)
      return { ...point, key: String(point.id), lat, lng }
    })
  )

  /** 地点聚合：同一个 placeKey 合成一个地点，位置取成员均值 */
  const places = computed<FootprintPlace[]>(() => {
    const buckets = new Map<string, FootprintPlace>()
    points.value.forEach((point) => {
      const key = point.placeKey || point.key
      const existed = buckets.get(key)
      if (existed) {
        existed.points.push(point)
        const size = existed.points.length
        existed.lat = (existed.lat * (size - 1) + point.lat) / size
        existed.lng = (existed.lng * (size - 1) + point.lng) / size
        if (point.recordDate && (!existed.lastDate || point.recordDate > existed.lastDate)) {
          existed.lastDate = point.recordDate
        }
        if (point.recordDate && (!existed.firstDate || point.recordDate < existed.firstDate)) {
          existed.firstDate = point.recordDate
        }
        existed.coverImage = existed.coverImage || point.coverImage || undefined
        return
      }
      buckets.set(key, {
        key,
        name: placeNameOf(point),
        city: point.city,
        province: point.province,
        district: point.district,
        count: 0,
        firstDate: point.recordDate,
        lastDate: point.recordDate,
        coverImage: point.coverImage || undefined,
        lat: point.lat,
        lng: point.lng,
        points: [point]
      })
    })

    return Array.from(buckets.values())
      .map((place) => ({ ...place, count: place.points.length }))
      .sort((a, b) => {
        if (a.lastDate === b.lastDate) {
          return b.count - a.count
        }
        return (b.lastDate ?? '').localeCompare(a.lastDate ?? '')
      })
  })

  /** 地点视图筛选：只去过一次 / 去过多次 / 常去 */
  const visiblePlaces = computed<FootprintPlace[]>(() => {
    if (filters.streak === 'once') {
      return places.value.filter((place) => place.count === 1)
    }
    if (filters.streak === 'multi') {
      return places.value.filter((place) => place.count >= 2)
    }
    if (filters.streak === 'frequent') {
      return places.value.filter((place) => place.count >= FREQUENT_THRESHOLD)
    }
    return places.value
  })

  return {
    data,
    loading,
    error,
    filters,
    points,
    places,
    visiblePlaces,
    load,
    resetFilters
  }
}
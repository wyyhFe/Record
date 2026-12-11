<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  loadTencentMap,
  type TMapHeatLayer,
  type TMapInstance,
  type TMapMarkerLayer,
  type TMapSdk
} from '@/utils/tencent-map'
import { ossThumb } from '@/utils/oss'
import {
  clusterIconUrl,
  clusterPoints,
  createDomMarkerClass,
  gridSizeForZoom,
  type ClusterGroup,
  type DomMarker
} from '../markers'
import type { FootprintPlace, MapPoint } from '../useFootprint'

defineOptions({ name: 'MapCanvas' })

const props = defineProps<{
  points: MapPoint[]
  places: FootprintPlace[]
  mode: 'diary' | 'place'
  selectedKey?: string
  heatOn: boolean
}>()

const emit = defineEmits<{
  (event: 'select-diary', id: string): void
  (event: 'select-place', key: string): void
  (event: 'open-album', keys: string[]): void
}>()

const DEFAULT_CENTER = { lat: 34.0, lng: 108.0, zoom: 4 }
/** 单点标记上限：手机端 DOM 覆盖物太多会掉帧，超过就再聚合一级 */
const MAX_SINGLE_MARKERS = 120
/** 热力图聚合网格（度）：只影响热力显示，不改动原始点位 */
const HEAT_CELL = 0.01

const containerRef = ref<HTMLElement | null>(null)
const mapError = ref('')

let sdk: TMapSdk | null = null
let map: TMapInstance | null = null
let clusterLayer: TMapMarkerLayer | null = null
let heatLayer: TMapHeatLayer | null = null
let domMarkerCtor: ReturnType<typeof createDomMarkerClass> | null = null
let domMarkers: Array<{ key: string; marker: DomMarker }> = []
let clusterGroups = new Map<string, ClusterGroup<MapPoint>>()
let hasFitted = false
let lastSignature = ''
let idleTimer: number | undefined

interface AlbumGroup {
  key: string
  label: string
  lat: number
  lng: number
  points: MapPoint[]
  covers: string[]
}

function inView(lat: number, lng: number): boolean {
  if (!map) {
    return true
  }
  const bounds = map.getBounds()
  const southWest = bounds.getSouthWest()
  const northEast = bounds.getNorthEast()
  return lat >= southWest.lat && lat <= northEast.lat && lng >= southWest.lng && lng <= northEast.lng
}

function clearOverlays(): void {
  domMarkers.forEach((item) => item.marker.destroy())
  domMarkers = []
  clusterLayer?.destroy()
  clusterLayer = null
  heatLayer?.remove()
  heatLayer = null
  clusterGroups = new Map()
}

/** 同一 placeKey 的多篇日记合成一个相册集，最多露 3 张图 */
function groupByPlace(
  singles: ClusterGroup<MapPoint>[]
): { plainPoints: MapPoint[]; albums: AlbumGroup[] } {
  const buckets = new Map<string, MapPoint[]>()
  singles.forEach((group) => {
    const point = group.items[0]
    const key = point.placeKey || `diary:${point.key}`
    const list = buckets.get(key)
    if (list) {
      list.push(point)
      return
    }
    buckets.set(key, [point])
  })

  const plainPoints: MapPoint[] = []
  const albums: AlbumGroup[] = []
  buckets.forEach((items, key) => {
    if (items.length === 1) {
      plainPoints.push(items[0])
      return
    }
    const covers: string[] = []
    items.some((point) => {
      ;(point.images ?? []).forEach((path) => {
        const cover = ossThumb(path, 200)
        if (covers.length < 3 && !covers.includes(cover)) {
          covers.push(cover)
        }
      })
      return covers.length >= 3
    })
    const lat = items.reduce((sum, point) => sum + point.lat, 0) / items.length
    const lng = items.reduce((sum, point) => sum + point.lng, 0) / items.length
    albums.push({
      key: `album:${key}`,
      label: items[0].locationName || items[0].city || '同一地点',
      lat,
      lng,
      points: items,
      covers
    })
  })
  return { plainPoints, albums }
}

function renderDiaryMarkers(): void {
  const TMap = sdk
  const mapInstance = map
  const MarkerCtor = domMarkerCtor
  if (!TMap || !mapInstance || !MarkerCtor) {
    return
  }

  const visible = props.points.filter((point) => inView(point.lat, point.lng))
  let zoom = Math.round(mapInstance.getZoom())
  let groups = clusterPoints(visible, zoom)
  while (groups.filter((group) => group.count === 1).length > MAX_SINGLE_MARKERS && zoom > 3) {
    zoom -= 1
    groups = clusterPoints(visible, zoom)
  }

  const clusters = groups.filter((group) => group.count > 1)
  const singles = groups.filter((group) => group.count === 1)

  if (clusters.length) {
    const styles: Record<string, unknown> = {}
    clusters.forEach((group) => {
      const styleId = `count-${group.count}`
      if (!styles[styleId]) {
        styles[styleId] = new TMap.MarkerStyle({
          src: clusterIconUrl(group.count),
          width: 40,
          height: 40,
          anchor: { x: 20, y: 20 }
        })
      }
      clusterGroups.set(group.key, group)
    })

    const layer = new TMap.MultiMarker({
      map: mapInstance,
      styles,
      geometries: clusters.map((group) => ({
        id: group.key,
        styleId: `count-${group.count}`,
        position: new TMap.LatLng(group.lat, group.lng)
      }))
    })
    clusterLayer = layer

    layer.on('click', (event) => {
      const key = event.geometry?.id
      const group = key ? clusterGroups.get(key) : undefined
      if (!group) {
        return
      }
      const bounds = new TMap.LatLngBounds()
      group.items.forEach((item) => bounds.extend(new TMap.LatLng(item.lat, item.lng)))
      mapInstance.fitBounds(bounds, { padding: 60 })
    })
  }

  const { plainPoints, albums } = groupByPlace(singles)

  albums.forEach((album) => {
    const marker = new MarkerCtor({
      map: mapInstance,
      position: new TMap.LatLng(album.lat, album.lng),
      payload: {
        kind: 'album',
        key: album.key,
        label: `${album.label} · ${album.points.length} 篇`,
        covers: album.covers,
        count: album.points.length,
        onClick: () => emit('open-album', album.points.map((point) => point.key))
      }
    })
    marker.setSelected(album.points.some((point) => point.key === props.selectedKey))
    domMarkers.push({ key: album.key, marker })
  })

  plainPoints.forEach((point) => {
    const marker = new MarkerCtor({
      map: mapInstance,
      position: new TMap.LatLng(point.lat, point.lng),
      payload: {
        kind: 'diary',
        key: point.key,
        label: point.title || '日记',
        coverUrl: point.coverImage ? ossThumb(point.coverImage, 120) : undefined,
        onClick: () => emit('select-diary', point.key)
      }
    })
    marker.setSelected(point.key === props.selectedKey)
    domMarkers.push({ key: point.key, marker })
  })
}

function renderPlaceMarkers(): void {
  const TMap = sdk
  const mapInstance = map
  const MarkerCtor = domMarkerCtor
  if (!TMap || !mapInstance || !MarkerCtor) {
    return
  }

  props.places
    .filter((place) => inView(place.lat, place.lng))
    .forEach((place) => {
      const marker = new MarkerCtor({
        map: mapInstance,
        position: new TMap.LatLng(place.lat, place.lng),
        payload: {
          kind: 'place',
          key: place.key,
          label: place.name,
          coverUrl: place.coverImage ? ossThumb(place.coverImage, 200) : undefined,
          count: place.count,
          onClick: () => emit('select-place', place.key)
        }
      })
      marker.setSelected(place.key === props.selectedKey)
      domMarkers.push({ key: place.key, marker })
    })
}

/** 热力图：按 HEAT_CELL 聚合后喂给 SDK，避免把几千个原始点丢给渲染层 */
function renderHeat(): void {
  const TMap = sdk
  const mapInstance = map
  if (!TMap || !mapInstance || !props.points.length) {
    return
  }
  const buckets = new Map<string, { lat: number; lng: number; count: number }>()
  props.points.forEach((point) => {
    const key = `${Math.floor(point.lat / HEAT_CELL)}|${Math.floor(point.lng / HEAT_CELL)}`
    const existed = buckets.get(key)
    if (existed) {
      existed.count += 1
      return
    }
    buckets.set(key, { lat: point.lat, lng: point.lng, count: 1 })
  })

  const heatPoints = Array.from(buckets.values())
  const maxCount = heatPoints.reduce((max, point) => Math.max(max, point.count), 1)
  heatLayer = new TMap.visualization.Heat({
    radius: 30,
    opacity: 0.85,
    min: 0,
    // max 必须大于 min，否则 SDK 会报「Heat.max 应大于 Heat.min」
    max: Math.max(maxCount, 2),
    gradientColor: {
      0.2: '#4f46e5',
      0.5: '#8b5cf6',
      0.8: '#ec4899',
      1: '#f59e0b'
    }
  }).addTo(mapInstance)
  heatLayer.setData(heatPoints)
}

function fitToPoints(): void {
  const TMap = sdk
  const mapInstance = map
  if (!TMap || !mapInstance || !props.points.length) {
    return
  }
  if (props.points.length === 1) {
    mapInstance.setCenter(new TMap.LatLng(props.points[0].lat, props.points[0].lng))
    mapInstance.setZoom(14)
    return
  }
  const bounds = new TMap.LatLngBounds()
  props.points.forEach((point) => bounds.extend(new TMap.LatLng(point.lat, point.lng)))
  mapInstance.fitBounds(bounds, { padding: 60 })
}

function renderSignature(): string {
  if (!map) {
    return ''
  }
  const zoom = Math.round(map.getZoom())
  const visibleDiaries = props.points.filter((point) => inView(point.lat, point.lng)).length
  return [props.mode, props.heatOn ? 'heat' : 'marker', gridSizeForZoom(zoom), props.points.length, visibleDiaries].join('|')
}

function render(options: { fit?: boolean; force?: boolean } = {}): void {
  if (!map) {
    return
  }
  const signature = renderSignature()
  if (!options.force && signature === lastSignature) {
    return
  }
  lastSignature = signature
  clearOverlays()
  if (props.heatOn) {
    renderHeat()
    return
  }
  if (props.mode === 'place') {
    renderPlaceMarkers()
  } else {
    renderDiaryMarkers()
  }
  if (options.fit && !hasFitted && props.points.length) {
    hasFitted = true
    fitToPoints()
    scheduleRender()
  }
}

function scheduleRender(): void {
  window.clearTimeout(idleTimer)
  idleTimer = window.setTimeout(() => render(), 150)
}

function applySelection(): void {
  domMarkers.forEach(({ key, marker }) => marker.setSelected(key === props.selectedKey))
}

/** 定位到单个坐标（列表/地点点击时用） */
function focusOn(lat: number, lng: number, zoom = 15): void {
  const TMap = sdk
  if (!TMap || !map) {
    return
  }
  map.setCenter(new TMap.LatLng(lat, lng))
  map.setZoom(zoom)
}

function focusPoints(list: MapPoint[]): void {
  const TMap = sdk
  if (!TMap || !map || !list.length) {
    return
  }
  if (list.length === 1) {
    focusOn(list[0].lat, list[0].lng, 14)
    return
  }
  const bounds = new TMap.LatLngBounds()
  list.forEach((point) => bounds.extend(new TMap.LatLng(point.lat, point.lng)))
  map.fitBounds(bounds, { padding: 60 })
}

defineExpose({ focusOn, focusPoints })

async function init(): Promise<void> {
  mapError.value = ''
  try {
    const TMap = await loadTencentMap()
    sdk = TMap
    const container = containerRef.value
    if (!container) {
      return
    }
    domMarkerCtor = createDomMarkerClass(TMap)
    const mapInstance = new TMap.Map(container, {
      center: new TMap.LatLng(DEFAULT_CENTER.lat, DEFAULT_CENTER.lng),
      zoom: DEFAULT_CENTER.zoom
    })
    map = mapInstance
    mapInstance.on('idle', scheduleRender)
    mapInstance.on('zoom_changed', scheduleRender)
    render({ fit: true, force: true })
  } catch (err) {
    mapError.value = err instanceof Error ? err.message : '地图加载失败'
  }
}

onMounted(init)

watch(
  () => [props.points, props.mode, props.heatOn],
  () => render({ fit: true, force: true })
)

watch(() => props.selectedKey, applySelection)

onBeforeUnmount(() => {
  window.clearTimeout(idleTimer)
  clearOverlays()
  map?.off('idle', scheduleRender)
  map?.off('zoom_changed', scheduleRender)
  map?.destroy()
  map = null
  sdk = null
  domMarkerCtor = null
})
</script>

<template>
  <div class="map-canvas">
    <div ref="containerRef" class="map-canvas__inner" />
    <div v-if="mapError" class="map-canvas__error">{{ mapError }}</div>
  </div>
</template>

<style scoped>
.map-canvas {
  position: absolute;
  inset: 0;
}

.map-canvas__inner {
  width: 100%;
  height: 100%;
}

.map-canvas__error {
  position: absolute;
  inset: auto 16px 50% 16px;
  padding: 14px 16px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--color-ink-2);
  text-align: center;
  background: rgb(255 255 255 / 94%);
  border-radius: var(--radius-medium);
  box-shadow: var(--shadow-card, 0 8px 24px rgb(0 0 0 / 10%));
}
</style>
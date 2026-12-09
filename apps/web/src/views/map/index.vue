<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { showFailToast } from 'vant'

import { fetchDiaryMapPoints } from '@/api/diary'
import { ApiError } from '@/api/request'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import type { DiaryMapPoint } from '@/types/domain'
import { formatMonthDay } from '@/utils/format'
import { ossUrl } from '@/utils/oss'
import { loadTencentMap, type TMapInfoWindow, type TMapInstance } from '@/utils/tencent-map'

const router = useRouter()

const mapEl = ref<HTMLElement | null>(null)
const loading = ref(true)
const failed = ref(false)
const points = shallowRef<DiaryMapPoint[]>([])

/** SDK 实例与弹窗（非响应式，避免 Vue 代理破坏 SDK 内部状态） */
let mapInstance: TMapInstance | null = null
let infoWindow: TMapInfoWindow | null = null

/** 弹窗 HTML：标题 + 日期 + 地点 + 封面（内容由后端字段拼，需转义防 XSS） */
function buildPopupHtml(point: DiaryMapPoint): string {
  const escape = (value: string): string =>
    value.replace(/[&<>"']/g, (char) => {
      const map: Record<string, string> = {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }
      return map[char] ?? char
    })

  const cover = point.coverImage
    ? `<img src="${escape(ossUrl(point.coverImage))}" alt="" style="width:100%;height:88px;object-fit:cover;border-radius:8px 8px 0 0" />`
    : ''
  const title = escape(point.title || '未命名日记')
  const meta = [formatMonthDay(point.recordDate), point.locationName || point.city]
    .filter(Boolean)
    .map((item) => escape(String(item)))
    .join(' · ')

  return `<div data-diary-id="${point.id}" style="width:180px;background:#fff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,.15);cursor:pointer">
    ${cover}
    <div style="padding:8px 10px">
      <p style="margin:0;font-size:13px;font-weight:600;color:#222;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${title}</p>
      <p style="margin:4px 0 0;font-size:11px;color:#888;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${meta}</p>
    </div>
  </div>`
}

/**
 * 弹窗点击跳详情：SDK 把 content 插入自己的 DOM，无法直接绑事件，
 * 用容器上的事件委托（`data-diary-id`）统一处理。
 */
function onMapContainerClick(event: MouseEvent): void {
  const target = event.target
  if (!(target instanceof Element)) {
    return
  }
  const card = target.closest<HTMLElement>('[data-diary-id]')
  const id = card?.dataset.diaryId
  if (id) {
    router.push(`/diary/detail/${id}`)
  }
}

async function init(): Promise<void> {
  loading.value = true
  failed.value = false
  try {
    const [TMap, data] = await Promise.all([loadTencentMap(), fetchDiaryMapPoints()])
    points.value = data
    await Promise.resolve()

    const container = mapEl.value
    if (!container) {
      return
    }
    // 默认中心：中国地理中心；有点位时按范围自适应
    const map = new TMap.Map(container, {
      center: new TMap.LatLng(34.0, 108.0),
      zoom: 4
    })
    mapInstance = map

    if (data.length === 0) {
      return
    }

    const markerLayer = new TMap.MultiMarker({
      map,
      geometries: data.map((point) => ({
        id: String(point.id),
        position: new TMap.LatLng(point.latitude, point.longitude)
      }))
    })

    infoWindow = new TMap.InfoWindow({
      map,
      options: {
        position: new TMap.LatLng(data[0].latitude, data[0].longitude),
        content: '',
        offset: { x: 0, y: -10 }
      }
    })
    infoWindow.close()

    markerLayer.on('click', (event) => {
      const id = event.geometry?.id
      const point = data.find((item) => String(item.id) === id)
      if (!point || !infoWindow) {
        return
      }
      // 复用同一个弹窗：setContent + setPosition 后 open，避免每次点击新建实例泄漏
      infoWindow.setContent(buildPopupHtml(point))
      infoWindow.setPosition(new TMap.LatLng(point.latitude, point.longitude))
      infoWindow.open()
    })

    // 事件委托：弹窗内容由 SDK 插入自己的 DOM，无法直接绑事件
    container.addEventListener('click', onMapContainerClick)

    // 按点位范围自适应缩放
    if (data.length > 1) {
      const bounds = new TMap.LatLngBounds()
      data.forEach((point) => bounds.extend(new TMap.LatLng(point.latitude, point.longitude)))
      map.fitBounds(bounds, { padding: 60 })
    } else {
      map.setCenter(new TMap.LatLng(data[0].latitude, data[0].longitude))
      map.setZoom(13)
    }
  } catch (error) {
    failed.value = true
    showFailToast(error instanceof ApiError ? error.message : '地图加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(init)

onBeforeUnmount(() => {
  mapEl.value?.removeEventListener('click', onMapContainerClick)
  infoWindow?.close()
  infoWindow = null
  mapInstance?.destroy()
  mapInstance = null
})
</script>

<template>
  <div class="page-shell--flat flex h-screen flex-col">
    <AppNavbar title="我的足迹" />

    <div class="relative flex-1">
      <div ref="mapEl" class="h-full w-full" />

      <div v-if="loading" class="map-mask">
        <van-loading size="24px">地图加载中…</van-loading>
      </div>

      <div v-else-if="failed" class="map-mask">
        <EmptyState
          type="error"
          emoji="🗺️"
          title="地图加载失败"
          description="请检查网络或地图 Key 配置"
          action-text="重试"
          @action="init"
        />
      </div>

      <div v-else-if="points.length === 0" class="map-mask">
        <EmptyState
          emoji="📍"
          title="还没有带位置的日记"
          description="写日记时点「当前位置」，就能在地图上留下足迹"
          action-text="去写日记"
          @action="router.push('/diary/edit')"
        />
      </div>

      <p v-else class="map-hint">共 {{ points.length }} 条足迹</p>
    </div>
  </div>
</template>

<style scoped>
.map-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-page);
}

.map-hint {
  position: absolute;
  left: 50%;
  bottom: 20px;
  transform: translateX(-50%);
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.55);
  font-size: 12px;
  color: #fff;
  white-space: nowrap;
}
</style>

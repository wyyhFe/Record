<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppNavbar from '@/components/ui/AppNavbar.vue'
import MapCanvas from './components/MapCanvas.vue'
import MapSheet from './components/MapSheet.vue'
import PhotoViewer from './components/PhotoViewer.vue'
import { useFootprint, type MapPoint } from './useFootprint'

defineOptions({ name: 'MapPage' })

const router = useRouter()
const { data, loading, error, filters, points, places, visiblePlaces, load, resetFilters } =
  useFootprint()

/** 地图视图：日记 / 地点（面板是切换入口，地图负责呈现） */
const viewMode = ref<'diary' | 'place'>('diary')
const heatOn = ref(false)
const selectedKey = ref('')

const mapRef = ref<InstanceType<typeof MapCanvas> | null>(null)
const sheetRef = ref<InstanceType<typeof MapSheet> | null>(null)

/** 相册弹窗：同一地点的多篇日记、单篇缩略图共用 */
const photoVisible = ref(false)
const photoPoints = ref<MapPoint[]>([])
const photoLabel = ref('')

const stats = computed(
  () => data.value?.stats ?? { locatedCount: 0, cityCount: 0, placeCount: 0, filteredCount: 0 }
)
const provinces = computed(() => data.value?.provinces ?? [])
const cities = computed(() => data.value?.cities ?? [])
const truncated = computed(() => Boolean(data.value?.truncated))

/** 地图上点日记：选中后由面板自己展开并滚到该行 */
function onMapSelectDiary(key: string): void {
  selectedKey.value = key
}

/** 地图上点地点：直接打开地点档案 */
function onMapSelectPlace(key: string): void {
  selectedKey.value = key
  sheetRef.value?.openPlace(key)
}

/** 地图上点相册集：整组日记进查看器 */
function onOpenAlbum(keys: string[]): void {
  const matched = points.value.filter((point) => keys.includes(point.key))
  if (!matched.length) {
    return
  }
  photoPoints.value = matched
  photoLabel.value = matched[0].locationName || matched[0].city || '同一地点的相册'
  photoVisible.value = true
}

/** 列表点日记：地图跟过去 */
function onListSelectDiary(key: string): void {
  selectedKey.value = key
  const point = points.value.find((item) => item.key === key)
  if (point) {
    mapRef.value?.focusOn(point.lat, point.lng, 15)
  }
}

function onFocusPlace(key: string): void {
  selectedKey.value = key
  const place = places.value.find((item) => item.key === key)
  if (place) {
    mapRef.value?.focusOn(place.lat, place.lng, 15)
  }
}

function onFocusCity(name: string): void {
  selectedKey.value = ''
  mapRef.value?.focusPoints(points.value.filter((point) => point.city === name))
}

/** 缩略图：只展示这一篇的相册 */
function openPhoto(key: string): void {
  const point = points.value.find((item) => item.key === key)
  if (!point) {
    return
  }
  photoPoints.value = [point]
  photoLabel.value = ''
  photoVisible.value = true
}

function openDiary(key: string): void {
  photoVisible.value = false
  router.push(`/diary/detail/${key}`)
}
</script>

<template>
  <div class="page-shell--flat flex h-screen flex-col">
    <AppNavbar title="我的足迹" />

    <div class="relative flex-1 overflow-hidden">
      <div class="map-region">
      <MapCanvas
        ref="mapRef"
        :points="points"
        :places="visiblePlaces"
        :mode="viewMode"
        :selected-key="selectedKey"
        :heat-on="heatOn"
        @select-diary="onMapSelectDiary"
        @select-place="onMapSelectPlace"
        @open-album="onOpenAlbum"
      />
      </div>

      <MapSheet
        ref="sheetRef"
        v-model:mode="viewMode"
        v-model:heat-on="heatOn"
        v-model:preset="filters.preset"
        v-model:range="filters.range"
        v-model:province="filters.province"
        v-model:city="filters.city"
        v-model:content-type="filters.contentType"
        v-model:streak="filters.streak"
        :points="points"
        :places="visiblePlaces"
        :cities="cities"
        :provinces="provinces"
        :stats="stats"
        :truncated="truncated"
        :loading="loading"
        :error="error"
        :selected-key="selectedKey"
        @select-diary="onListSelectDiary"
        @open-photo="openPhoto"
        @focus-place="onFocusPlace"
        @focus-city="onFocusCity"
        @retry="load"
        @reset="resetFilters"
      />

      <PhotoViewer
        v-model="photoVisible"
        :points="photoPoints"
        :place-label="photoLabel"
        @open-diary="openDiary"
      />
    </div>
  </div>
</template>
<style scoped>
/* 地图让出底部面板收起时的高度：既保证腾讯 logo/版权可见，也不让标记被面板压住 */
.map-region {
  position: absolute;
  inset: 0 0 34vh;
}
</style>

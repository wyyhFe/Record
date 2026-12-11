<script setup lang="ts">
import { computed } from 'vue'
import { ossThumb } from '@/utils/oss'
import type { FootprintPlace, MapPoint } from '../useFootprint'

defineOptions({ name: 'SheetArchive' })

const props = defineProps<{
  kind: 'place' | 'city'
  /** 地点 key 或城市名 */
  archiveKey: string
  places: FootprintPlace[]
  points: MapPoint[]
}>()

const emit = defineEmits<{
  (event: 'back'): void
  (event: 'open-photo', key: string): void
  (event: 'select-diary', key: string): void
  (event: 'open-place', key: string): void
}>()

const place = computed<FootprintPlace | null>(() =>
  props.kind === 'place' ? (props.places.find((item) => item.key === props.archiveKey) ?? null) : null
)

const cityName = computed(() => (props.kind === 'city' ? props.archiveKey : ''))

const cityPoints = computed(() =>
  cityName.value ? props.points.filter((point) => point.city === cityName.value) : []
)
const cityPlaces = computed(() =>
  cityName.value ? props.places.filter((item) => item.city === cityName.value) : []
)

const archivePoints = computed(() => (place.value ? place.value.points : cityPoints.value))
const title = computed(() => (place.value ? place.value.name : `${cityName.value} · 城市记忆`))

const firstDate = computed(() => {
  const dates = archivePoints.value.map((point) => point.recordDate).filter((item): item is string => Boolean(item))
  return dates.sort()[0] ?? ''
})
const lastDate = computed(() => {
  const dates = archivePoints.value.map((point) => point.recordDate).filter((item): item is string => Boolean(item))
  return dates.sort().reverse()[0] ?? ''
})

/** 图片墙：每个点位最多带回 4 张，这里再限制总量 */
const images = computed(() =>
  archivePoints.value
    .flatMap((point) => point.images ?? [])
    .slice(0, 9)
    .map((path) => ossThumb(path, 320))
)

const statItems = computed(() => {
  if (place.value) {
    return [
      { value: String(place.value.count), label: '篇日记' },
      { value: place.value.firstDate || '—', label: '首次记录' },
      { value: place.value.lastDate || '—', label: '最近记录' }
    ]
  }
  return [
    { value: String(cityPoints.value.length), label: '篇日记' },
    { value: String(cityPlaces.value.length), label: '个地点' },
    { value: lastDate.value || '—', label: '最近记录' }
  ]
})

const subMeta = computed(() =>
  place.value
    ? [place.value.province, place.value.city, place.value.district].filter(Boolean).join(' / ')
    : `${cityPlaces.value.length} 个地点`
)
</script>

<template>
  <div class="arc">
    <header class="arc__head">
      <button type="button" class="arc__back" aria-label="返回" @click="emit('back')">←</button>
      <div class="arc__title">{{ title }}</div>
    </header>

    <div class="arc__stats">
      <div v-for="item in statItems" :key="item.label">
        <b>{{ item.value }}</b>
        <span>{{ item.label }}</span>
      </div>
    </div>
    <p class="arc__meta">{{ subMeta }} · 首次 {{ firstDate || '—' }}</p>

    <div v-if="images.length" class="arc__wall">
      <img v-for="image in images" :key="image" :src="image" alt="" loading="lazy" />
    </div>

    <template v-if="kind === 'city' && cityPlaces.length">
      <div class="arc__group">地点 · {{ cityPlaces.length }}</div>
      <button
        v-for="item in cityPlaces"
        :key="item.key"
        type="button"
        class="arc__place"
        @click="emit('open-place', item.key)"
      >
        <span class="arc__place-name">{{ item.name }}</span>
        <span class="arc__place-meta">{{ item.count }} 篇 · {{ item.lastDate }}</span>
      </button>
    </template>

    <div class="arc__group">日记 · {{ archivePoints.length }}</div>
    <button
      v-for="point in archivePoints"
      :key="point.key"
      type="button"
      class="arc__diary"
      @click="emit('select-diary', point.key)"
    >
      <span class="arc__thumb" @click.stop="emit('open-photo', point.key)">
        <img v-if="point.coverImage" :src="ossThumb(point.coverImage, 160)" alt="" loading="lazy" />
        <i v-else>{{ (point.title || '日').slice(0, 1) }}</i>
      </span>
      <span class="arc__diary-body">
        <span class="arc__diary-title">{{ point.title || '未命名日记' }}</span>
        <span class="arc__diary-meta">{{ point.recordDate }} · {{ point.locationName || point.city }}</span>
      </span>
    </button>
  </div>
</template>

<style scoped>
.arc {
  padding: 0 16px 20px;
}

.arc__head {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 10px;
}

.arc__back {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  font-size: 14px;
  color: var(--color-ink-2);
  cursor: pointer;
  background: var(--color-surface-soft);
  border: 0;
  border-radius: 50%;
}

.arc__title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--color-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.arc__stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.arc__stats b {
  display: block;
  font-size: 13px;
  white-space: nowrap;
  color: var(--color-ink);
}

.arc__stats span {
  font-size: 10.5px;
  color: var(--color-ink-3);
}

.arc__meta {
  margin: 6px 0 0;
  font-size: 11px;
  color: var(--color-ink-3);
}

.arc__wall {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 6px;
  margin-top: 10px;
}

.arc__wall img {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: var(--radius-tiny);
}

.arc__group {
  margin: 14px 0 6px;
  font-size: 11px;
  font-weight: 600;
  color: var(--color-ink-3);
}

.arc__place,
.arc__diary {
  display: flex;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 8px 0;
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-bottom: 1px solid var(--color-line);
}

.arc__place-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: 12.5px;
  color: var(--color-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.arc__place-meta {
  font-size: 10.5px;
  color: var(--color-ink-3);
}

.arc__thumb {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 38px;
  height: 38px;
  overflow: hidden;
  font-size: 13px;
  font-style: normal;
  color: var(--color-primary);
  background: var(--color-primary-soft);
  border-radius: var(--radius-small);
}

.arc__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.arc__thumb i {
  font-style: normal;
}

.arc__diary-body {
  flex: 1;
  min-width: 0;
}

.arc__diary-title {
  display: block;
  overflow: hidden;
  font-size: 12.5px;
  color: var(--color-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.arc__diary-meta {
  display: block;
  margin-top: 3px;
  overflow: hidden;
  font-size: 10.5px;
  color: var(--color-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
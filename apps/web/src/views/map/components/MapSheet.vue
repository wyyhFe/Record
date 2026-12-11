<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ossThumb } from '@/utils/oss'
import EmptyState from '@/components/ui/EmptyState.vue'
import FilterPopup from './FilterPopup.vue'
import SheetArchive from './SheetArchive.vue'
import type { FootprintCity, FootprintContentType, FootprintStats } from '@/types/domain'
import type { FootprintPlace, MapPoint, PlaceStreak, TimePreset } from '../useFootprint'

defineOptions({ name: 'MapSheet' })

const props = defineProps<{
  points: MapPoint[]
  places: FootprintPlace[]
  cities: FootprintCity[]
  provinces: string[]
  stats: FootprintStats
  truncated: boolean
  loading: boolean
  error: string
  selectedKey?: string
}>()

const emit = defineEmits<{
  (event: 'select-diary', key: string): void
  (event: 'open-photo', key: string): void
  (event: 'focus-place', key: string): void
  (event: 'focus-city', name: string): void
  (event: 'retry'): void
  (event: 'reset'): void
}>()

const mode = defineModel<'diary' | 'place'>('mode', { required: true })
const heatOn = defineModel<boolean>('heatOn', { required: true })
const preset = defineModel<TimePreset>('preset', { required: true })
const range = defineModel<[string, string] | null>('range', { required: true })
const province = defineModel<string>('province', { required: true })
const city = defineModel<string>('city', { required: true })
const contentType = defineModel<FootprintContentType>('contentType', { required: true })
const streak = defineModel<PlaceStreak>('streak', { required: true })

const expanded = ref(false)
const filterShown = ref(false)
const archive = ref<{ kind: 'place' | 'city'; key: string } | null>(null)
const bodyRef = ref<HTMLElement | null>(null)

const topCities = computed(() => props.cities.slice(0, 6))
const statsText = computed(() => {
  const { cityCount, placeCount, filteredCount } = props.stats
  return `足迹 ${filteredCount} 篇 · ${cityCount} 城 · ${placeCount} 地点`
})

function toggleExpanded(): void {
  expanded.value = !expanded.value
}

function openPlace(key: string): void {
  archive.value = { kind: 'place', key }
  expanded.value = true
  emit('focus-place', key)
}

function openCity(name: string): void {
  archive.value = { kind: 'city', key: name }
  expanded.value = true
  emit('focus-city', name)
}

/** 地图上点标记：展开面板并滚到对应行 */
async function focusKey(key: string): Promise<void> {
  expanded.value = true
  await nextTick()
  const target = bodyRef.value?.querySelector<HTMLElement>(`[data-key="${key.replace(/"/g, '\\"')}"]`)
  target?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
}

watch(
  () => props.selectedKey,
  (key) => {
    if (key && !archive.value) {
      void focusKey(key)
    }
  }
)

defineExpose({ focusKey, openPlace, collapse: () => (expanded.value = false) })
</script>

<template>
  <section class="sheet" :class="{ 'is-expanded': expanded }">
    <header class="sheet__head" @click="toggleExpanded">
      <div class="sheet__grip">
        <span class="sheet__handle" />
        <van-icon :name="expanded ? 'arrow-down' : 'arrow-up'" size="11" color="#b3b8c2" />
      </div>
      <div class="sheet__row">
        <p class="sheet__stats">{{ statsText }}</p>
        <div class="sheet__tools" @click.stop>
          <button type="button" class="sheet__tool" @click="filterShown = true">筛选</button>
          <label class="sheet__tool sheet__heat">
            热力
            <van-switch v-model="heatOn" size="15px" />
          </label>
        </div>
      </div>
      <div v-if="topCities.length" class="sheet__cities" @click.stop>
        <button
          v-for="item in topCities"
          :key="item.name"
          type="button"
          class="sheet__city"
          @click="openCity(item.name)"
        >
          {{ item.name }}
          <em>{{ item.count }}</em>
        </button>
      </div>
      <div class="sheet__modes" @click.stop>
        <button
          type="button"
          :class="{ 'is-active': mode === 'diary' }"
          @click="mode = 'diary'"
        >
          日记
        </button>
        <button
          type="button"
          :class="{ 'is-active': mode === 'place' }"
          @click="mode = 'place'"
        >
          地点
        </button>
        <span v-if="truncated" class="sheet__truncated">仅显示最近 2000 篇</span>
      </div>
    </header>

    <div ref="bodyRef" class="sheet__body">
      <SheetArchive
        v-if="archive"
        :kind="archive.kind"
        :archive-key="archive.key"
        :places="places"
        :points="points"
        @back="archive = null"
        @open-photo="emit('open-photo', $event)"
        @select-diary="emit('select-diary', $event)"
        @open-place="openPlace"
      />

      <template v-else>
        <van-loading v-if="loading" class="sheet__loading" size="20px">加载中…</van-loading>
        <EmptyState
          v-else-if="error"
          type="error"
          emoji="🗺️"
          title="足迹加载失败"
          :description="error"
          action-text="重试"
          @action="emit('retry')"
        />
        <template v-else-if="mode === 'place'">
          <button
            v-for="item in places"
            :key="item.key"
            type="button"
            class="row"
            :class="{ 'is-active': item.key === selectedKey }"
            :data-key="item.key"
            @click="openPlace(item.key)"
          >
            <span class="row__thumb">
              <img v-if="item.coverImage" :src="ossThumb(item.coverImage, 160)" alt="" loading="lazy" />
              <i v-else>{{ item.name.slice(0, 1) }}</i>
            </span>
            <span class="row__body">
              <span class="row__title">{{ item.name }}</span>
              <span class="row__meta">{{ item.city }} · {{ item.count }} 篇 · {{ item.lastDate }}</span>
            </span>
          </button>
          <p v-if="!places.length" class="sheet__empty">当前条件下没有地点</p>
        </template>

        <template v-else>
          <button
            v-for="point in points"
            :key="point.key"
            type="button"
            class="row"
            :class="{ 'is-active': point.key === selectedKey }"
            :data-key="point.key"
            @click="emit('select-diary', point.key)"
          >
            <span class="row__thumb" @click.stop="emit('open-photo', point.key)">
              <img v-if="point.coverImage" :src="ossThumb(point.coverImage, 160)" alt="" loading="lazy" />
              <i v-else>{{ (point.title || '日').slice(0, 1) }}</i>
            </span>
            <span class="row__body">
              <span class="row__title">{{ point.title || '未命名日记' }}</span>
              <span class="row__meta">
                {{ point.recordDate }} · {{ point.locationName || point.city }}
              </span>
            </span>
            <span v-if="point.imageCount" class="row__badge">{{ point.imageCount }} 图</span>
          </button>
          <p v-if="!points.length" class="sheet__empty">当前条件下没有足迹</p>
        </template>
      </template>
    </div>

    <FilterPopup
      v-model:show="filterShown"
      v-model:preset="preset"
      v-model:range="range"
      v-model:province="province"
      v-model:city="city"
      v-model:content-type="contentType"
      v-model:streak="streak"
      :provinces="provinces"
      :cities="cities"
      :place-mode="mode === 'place'"
      @reset="emit('reset')"
    />
  </section>
</template>

<style scoped>
.sheet {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  /* 地图内部面板 z-index 到 1000，面板要压在它上面 */
  z-index: 1200;
  display: flex;
  flex-direction: column;
  height: 34vh;
  padding-bottom: env(safe-area-inset-bottom);
  background: var(--color-surface);
  border-radius: var(--radius-large) var(--radius-large) 0 0;
  box-shadow: 0 -8px 30px rgb(26 26 34 / 14%);
  transition: height 0.22s ease;
}

.sheet.is-expanded {
  height: 84vh;
}

.sheet__head {
  flex: 0 0 auto;
  padding: 6px 16px 10px;
}

.sheet__grip {
  display: flex;
  gap: 5px;
  align-items: center;
  justify-content: center;
}

.sheet__handle {
  display: block;
  width: 36px;
  height: 4px;
  margin: 0 auto 8px;
  background: var(--color-line-strong);
  border-radius: 999px;
}

.sheet__row {
  display: flex;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
}

.sheet__stats {
  flex: 1;
  min-width: 0;
  margin: 0;
  overflow: hidden;
  font-size: 11.5px;
  color: var(--color-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sheet__tools {
  display: flex;
  gap: 8px;
  align-items: center;
}

.sheet__tool {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  padding: 4px 10px;
  font-size: 11.5px;
  color: var(--color-ink-2);
  cursor: pointer;
  background: var(--color-surface-soft);
  border: 0;
  border-radius: 999px;
}

.sheet__cities {
  display: flex;
  gap: 6px;
  padding: 8px 0 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.sheet__cities::-webkit-scrollbar {
  display: none;
}

.sheet__city {
  display: inline-flex;
  flex: 0 0 auto;
  gap: 4px;
  align-items: center;
  padding: 3px 9px;
  font-size: 11px;
  color: var(--color-ink-2);
  cursor: pointer;
  background: var(--color-surface-soft);
  border: 0;
  border-radius: 999px;
}

.sheet__city em {
  font-size: 10px;
  font-style: normal;
  color: var(--color-ink-3);
}

.sheet__modes {
  display: flex;
  gap: 6px;
  align-items: center;
  padding-top: 8px;
}

.sheet__modes button {
  padding: 5px 14px;
  font-size: 12px;
  color: var(--color-ink-2);
  cursor: pointer;
  background: var(--color-surface-soft);
  border: 0;
  border-radius: 999px;
}

.sheet__modes button.is-active {
  color: var(--color-primary);
  background: var(--color-primary-soft);
  font-weight: 600;
}

.sheet__truncated {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--color-ink-4);
}

.sheet__body {
  flex: 1;
  padding: 0 16px;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
}

.sheet__loading {
  padding: 24px 0;
}

.sheet__empty {
  padding: 26px 0;
  font-size: 12px;
  color: var(--color-ink-3);
  text-align: center;
}

.row {
  display: flex;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 9px 0;
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-bottom: 1px solid var(--color-line);
}

.row.is-active .row__title {
  color: var(--color-primary);
}

.row__thumb {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 40px;
  height: 40px;
  overflow: hidden;
  font-size: 13px;
  color: var(--color-primary);
  background: var(--color-primary-soft);
  border-radius: var(--radius-small);
}

.row__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.row__thumb i {
  font-style: normal;
}

.row__body {
  flex: 1;
  min-width: 0;
}

.row__title {
  display: block;
  overflow: hidden;
  font-size: 12.5px;
  font-weight: 550;
  color: var(--color-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row__meta {
  display: block;
  margin-top: 3px;
  overflow: hidden;
  font-size: 10.5px;
  color: var(--color-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row__badge {
  flex: 0 0 auto;
  font-size: 10px;
  color: var(--color-ink-3);
}
</style>
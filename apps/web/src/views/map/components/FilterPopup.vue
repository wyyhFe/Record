<script setup lang="ts">
import { computed, watch } from 'vue'
import type { FootprintCity, FootprintContentType } from '@/types/domain'
import type { FootprintFiltersState, PlaceStreak, TimePreset } from '../useFootprint'

defineOptions({ name: 'FilterPopup' })

const props = defineProps<{
  provinces: string[]
  cities: FootprintCity[]
  placeMode: boolean
}>()

const show = defineModel<boolean>('show', { required: true })
const preset = defineModel<TimePreset>('preset', { required: true })
const range = defineModel<[string, string] | null>('range', { required: true })
const province = defineModel<string>('province', { required: true })
const city = defineModel<string>('city', { required: true })
const contentType = defineModel<FootprintContentType>('contentType', { required: true })
const streak = defineModel<PlaceStreak>('streak', { required: true })

const emit = defineEmits<{ (event: 'reset'): void }>()

const TIME_OPTIONS: Array<{ label: string; value: TimePreset }> = [
  { label: '全部时间', value: 'all' },
  { label: '今年', value: 'thisYear' },
  { label: '去年', value: 'lastYear' },
  { label: '自定义', value: 'custom' }
]
const CONTENT_OPTIONS: Array<{ label: string; value: FootprintContentType }> = [
  { label: '全部内容', value: 'ALL' },
  { label: '有图片', value: 'IMAGE' },
  { label: '有视频', value: 'VIDEO' }
]
const STREAK_OPTIONS: Array<{ label: string; value: PlaceStreak }> = [
  { label: '全部地点', value: 'all' },
  { label: '只去过一次', value: 'once' },
  { label: '去过多次', value: 'multi' },
  { label: '常去地点', value: 'frequent' }
]

const cityOptions = computed(() =>
  province.value ? props.cities.filter((item) => item.province === province.value) : props.cities
)

// 省市是级联的：换了省份后，原来的城市可能已不在选项里
watch(province, () => {
  if (city.value && !cityOptions.value.some((item) => item.name === city.value)) {
    city.value = ''
  }
})

function pickPreset(value: TimePreset): void {
  preset.value = value
  if (value !== 'custom') {
    range.value = null
  }
}

function onRangeChange(side: 0 | 1, event: Event): void {
  const value = (event.target as HTMLInputElement).value
  const next = range.value ? [...range.value] : ['', '']
  next[side] = value
  range.value = next[0] && next[1] ? [next[0], next[1]] : null
}

const filtersState = computed<FootprintFiltersState>(() => ({
  preset: preset.value,
  range: range.value,
  province: province.value,
  city: city.value,
  contentType: contentType.value,
  streak: streak.value
}))
</script>

<template>
  <van-popup
    v-model:show="show"
    position="bottom"
    round
    closeable
    :style="{ maxHeight: '80%' }"
    teleport="body"
  >
    <div class="flt">
      <div class="flt__head">
        <span class="flt__title">筛选</span>
      </div>

      <div class="flt__body">
        <section class="flt__section">
          <h4>时间</h4>
          <div class="flt__chips">
            <button
              v-for="item in TIME_OPTIONS"
              :key="item.value"
              type="button"
              class="flt__chip"
              :class="{ 'is-active': filtersState.preset === item.value }"
              @click="pickPreset(item.value)"
            >
              {{ item.label }}
            </button>
          </div>
          <div v-if="filtersState.preset === 'custom'" class="flt__range">
            <input type="date" :value="range?.[0] ?? ''" @change="onRangeChange(0, $event)" />
            <span>至</span>
            <input type="date" :value="range?.[1] ?? ''" @change="onRangeChange(1, $event)" />
          </div>
        </section>

        <section v-if="provinces.length" class="flt__section">
          <h4>省份</h4>
          <div class="flt__chips">
            <button
              type="button"
              class="flt__chip"
              :class="{ 'is-active': !filtersState.province }"
              @click="province = ''"
            >
              不限
            </button>
            <button
              v-for="item in provinces"
              :key="item"
              type="button"
              class="flt__chip"
              :class="{ 'is-active': filtersState.province === item }"
              @click="province = item"
            >
              {{ item }}
            </button>
          </div>
        </section>

        <section v-if="cityOptions.length" class="flt__section">
          <h4>城市</h4>
          <div class="flt__chips">
            <button
              type="button"
              class="flt__chip"
              :class="{ 'is-active': !filtersState.city }"
              @click="city = ''"
            >
              不限
            </button>
            <button
              v-for="item in cityOptions"
              :key="item.name"
              type="button"
              class="flt__chip"
              :class="{ 'is-active': filtersState.city === item.name }"
              @click="city = item.name"
            >
              {{ item.name }}（{{ item.count }}）
            </button>
          </div>
        </section>

        <section class="flt__section">
          <h4>内容</h4>
          <div class="flt__chips">
            <button
              v-for="item in CONTENT_OPTIONS"
              :key="item.value"
              type="button"
              class="flt__chip"
              :class="{ 'is-active': filtersState.contentType === item.value }"
              @click="contentType = item.value"
            >
              {{ item.label }}
            </button>
          </div>
        </section>

        <section v-if="placeMode" class="flt__section">
          <h4>地点</h4>
          <div class="flt__chips">
            <button
              v-for="item in STREAK_OPTIONS"
              :key="item.value"
              type="button"
              class="flt__chip"
              :class="{ 'is-active': filtersState.streak === item.value }"
              @click="streak = item.value"
            >
              {{ item.label }}
            </button>
          </div>
        </section>
      </div>

      <footer class="flt__foot">
        <button type="button" class="flt__reset" @click="emit('reset')">重置</button>
        <button type="button" class="flt__done" @click="show = false">完成</button>
      </footer>
    </div>
  </van-popup>
</template>

<style scoped>
.flt {
  display: flex;
  flex-direction: column;
  max-height: 80vh;
}

.flt__head {
  padding: 16px 20px 4px;
}

.flt__title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-ink);
}

.flt__body {
  flex: 1;
  padding: 4px 20px 12px;
  overflow-y: auto;
}

.flt__section {
  margin-top: 14px;
}

.flt__section h4 {
  margin: 0 0 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-ink-3);
}

.flt__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.flt__chip {
  padding: 6px 12px;
  font-size: 12.5px;
  color: var(--color-ink-2);
  cursor: pointer;
  background: var(--color-surface-soft);
  border: 1px solid transparent;
  border-radius: 999px;
}

.flt__chip.is-active {
  color: var(--color-primary);
  background: var(--color-primary-soft);
  border-color: rgb(79 70 229 / 35%);
}

.flt__range {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-top: 10px;
  font-size: 12px;
  color: var(--color-ink-3);
}

.flt__range input {
  flex: 1;
  padding: 7px 10px;
  font-size: 12.5px;
  color: var(--color-ink);
  background: var(--color-surface-soft);
  border: 1px solid var(--color-line);
  border-radius: var(--radius-small);
}

.flt__foot {
  display: flex;
  gap: 10px;
  padding: 12px 20px calc(env(safe-area-inset-bottom) + 14px);
  border-top: 1px solid var(--color-line);
}

.flt__reset,
.flt__done {
  flex: 1;
  padding: 11px;
  font-size: 13.5px;
  cursor: pointer;
  border-radius: var(--radius-medium);
}

.flt__reset {
  color: var(--color-ink-2);
  background: var(--color-surface-soft);
  border: 0;
}

.flt__done {
  font-weight: 600;
  color: #fff;
  background: var(--color-primary);
  border: 0;
}
</style>
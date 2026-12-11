<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { fetchFootprintDetails } from '@/api/footprint'
import { ossUrl } from '@/utils/oss'
import { markdownExcerpt } from '@/utils/markdown-text'
import type { FootprintDetail } from '@/types/domain'
import type { MapPoint } from '../useFootprint'

defineOptions({ name: 'PhotoViewer' })

const props = defineProps<{
  points: MapPoint[]
  /** 相册标题（地点名），单篇时为空 */
  placeLabel?: string
}>()

const visible = defineModel<boolean>({ required: true })

const emit = defineEmits<{
  (event: 'open-diary', key: string): void
}>()

const details = ref<Record<string, FootprintDetail>>({})
const loading = ref(false)
const activeIndex = ref(0)

/** 打开时按 id 拉正文摘要与全量图片；失败就退回点位上自带的图 */
async function loadDetails(): Promise<void> {
  if (!props.points.length) {
    details.value = {}
    return
  }
  loading.value = true
  try {
    const list = await fetchFootprintDetails(props.points.map((point) => point.key))
    const map: Record<string, FootprintDetail> = {}
    list.forEach((item) => {
      map[String(item.id)] = item
    })
    details.value = map
  } catch {
    details.value = {}
  } finally {
    loading.value = false
  }
}

watch(visible, (open) => {
  if (!open) {
    return
  }
  activeIndex.value = 0
  loadDetails()
})

/** 每张图挂回所属日记，滑动时下面的信息跟着换 */
const entries = computed(() =>
  props.points.flatMap((point) => {
    const paths = details.value[point.key]?.images ?? point.images ?? []
    const list = paths.length ? paths : [point.coverImage].filter((item): item is string => Boolean(item))
    return list.map((path) => ({ url: ossUrl(path as string), point }))
  })
)

const currentPoint = computed(
  () => entries.value[activeIndex.value]?.point ?? props.points[0]
)
const currentExcerpt = computed(() =>
  markdownExcerpt(details.value[currentPoint.value?.key ?? '']?.excerpt ?? '', 160)
)
const subtitle = computed(() =>
  [
    currentPoint.value?.recordDate,
    currentPoint.value?.locationName || currentPoint.value?.city
  ]
    .filter(Boolean)
    .join(' · ')
)
const title = computed(
  () => props.placeLabel || currentPoint.value?.title || '日记相册'
)

function onSwipeChange(index: number): void {
  activeIndex.value = index
}

function close(): void {
  visible.value = false
}

function openDiary(): void {
  if (currentPoint.value) {
    emit('open-diary', currentPoint.value.key)
  }
}
</script>

<template>
  <van-popup
    v-model:show="visible"
    position="bottom"
    :style="{ height: '100%' }"
    :close-on-click-overlay="false"
    teleport="body"
  >
    <div class="pv">
      <header class="pv__bar">
        <button type="button" class="pv__close" aria-label="关闭" @click="close">✕</button>
        <span class="pv__title">{{ title }}</span>
        <span v-if="entries.length > 1" class="pv__counter">
          {{ activeIndex + 1 }} / {{ entries.length }}
        </span>
      </header>

      <div v-if="loading" class="pv__loading">
        <van-loading color="#fff">加载中…</van-loading>
      </div>

      <template v-else-if="entries.length">
        <van-swipe class="pv__swipe" :loop="false" @change="onSwipeChange">
          <van-swipe-item v-for="entry in entries" :key="entry.url">
            <img class="pv__image" :src="entry.url" alt="" />
          </van-swipe-item>
        </van-swipe>

        <footer class="pv__info">
          <div class="pv__info-title">{{ currentPoint?.title || '未命名日记' }}</div>
          <div class="pv__info-meta">{{ subtitle }}</div>
          <p class="pv__info-excerpt">{{ currentExcerpt || '正文还没写内容。' }}</p>
          <button type="button" class="pv__detail" @click="openDiary">查看日记详情</button>
        </footer>
      </template>

      <div v-else class="pv__loading">
        <span class="pv__empty">这篇日记还没有图片</span>
        <button v-if="currentPoint" type="button" class="pv__detail" @click="openDiary">
          查看日记详情
        </button>
      </div>
    </div>
  </van-popup>
</template>

<style scoped>
.pv {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #0b0e14;
}

.pv__bar {
  display: flex;
  flex: 0 0 auto;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  padding: calc(env(safe-area-inset-top) + 12px) 16px 12px;
  color: #fff;
}

.pv__close {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  font-size: 15px;
  color: rgb(255 255 255 / 80%);
  cursor: pointer;
  background: rgb(255 255 255 / 10%);
  border: 0;
  border-radius: 50%;
}

.pv__title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv__counter {
  font-size: 11.5px;
  color: rgb(255 255 255 / 55%);
  font-variant-numeric: tabular-nums;
}

.pv__loading {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 16px;
  align-items: center;
  justify-content: center;
  color: rgb(255 255 255 / 55%);
  font-size: 12px;
}

.pv__empty {
  font-size: 13px;
}

.pv__swipe {
  flex: 1;
  min-height: 0;
}

.pv__image {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.pv__info {
  flex: 0 0 auto;
  padding: 14px 18px calc(env(safe-area-inset-bottom) + 16px);
  color: #fff;
  background: rgb(11 14 20 / 92%);
  border-top: 1px solid rgb(255 255 255 / 8%);
}

.pv__info-title {
  font-size: 14px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv__info-meta {
  margin-top: 4px;
  font-size: 11.5px;
  color: rgb(255 255 255 / 45%);
}

.pv__info-excerpt {
  display: -webkit-box;
  margin: 8px 0 0;
  overflow: hidden;
  font-size: 12.5px;
  line-height: 1.7;
  color: rgb(255 255 255 / 65%);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.pv__detail {
  margin-top: 12px;
  padding: 8px 14px;
  font-size: 12.5px;
  color: #d9d5ff;
  cursor: pointer;
  background: rgb(79 70 229 / 22%);
  border: 1px solid rgb(79 70 229 / 35%);
  border-radius: 999px;
}
</style>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchDiaryList } from '@/api/diary'
import EmptyState from '@/components/ui/EmptyState.vue'
import SkeletonDiaryList from '@/components/ui/SkeletonDiaryList.vue'
import LoadMoreList from '@/components/ui/LoadMoreList.vue'
import ScrollTopFab from '@/components/ui/ScrollTopFab.vue'
import { usePaging } from '@/composables/usePaging'
import { Visibility, VISIBILITY_LABELS } from '@/constants/enums'
import type { DiaryItem } from '@/types/domain'
import { formatMonthDay, formatWeekday, isToday } from '@/utils/format'
import { ossThumb } from '@/utils/oss'

const router = useRouter()

const keyword = ref('')
const searchOpen = ref(false)
const visibility = ref<number | undefined>(undefined)

const segments = [
  { label: '全部', value: 0 },
  { label: '公开', value: Visibility.PUBLIC },
  { label: '共享', value: Visibility.SHARED },
  { label: '私密', value: Visibility.PRIVATE }
]

const { items, loading, finished, error, refreshing, loadMore, refresh, reset } = usePaging<DiaryItem>(
  (page, size) =>
    fetchDiaryList({
      current: page,
      size,
      keyword: keyword.value.trim() || undefined,
      visibility: visibility.value
    })
)

function onSegmentChange(value: number): void {
  visibility.value = value === 0 ? undefined : value
  reset()
}

function onSearch(value: string): void {
  keyword.value = value
  reset()
}

function closeSearch(): void {
  if (keyword.value) {
    keyword.value = ''
    reset()
  }
  searchOpen.value = false
}

/** 按记录日期分组，供时间线渲染（后端已按日期倒序） */
const timeline = computed(() => {
  const order: string[] = []
  const map = new Map<string, DiaryItem[]>()
  for (const item of items.value) {
    const key = item.recordDate?.slice(0, 10) ?? ''
    let list = map.get(key)
    if (!list) {
      list = []
      map.set(key, list)
      order.push(key)
    }
    list.push(item)
  }
  return order.map((date) => ({
    date,
    label: `${isToday(date) ? '今天 · ' : ''}${formatMonthDay(date)}`,
    weekday: formatWeekday(date),
    today: isToday(date)
  }))
})

function itemsOf(date: string): DiaryItem[] {
  return items.value.filter((item) => (item.recordDate?.slice(0, 10) ?? '') === date)
}

function visibilityTagClass(value: number): string {
  return value === Visibility.PRIVATE ? 'd-tag d-tag--pri' : 'd-tag d-tag--pub'
}

function imageHeightClass(count: number): string {
  if (count <= 1) return "h-40"
  if (count === 2) return "h-28"
  return "h-24"
}

function previewOf(item: DiaryItem): string {
  return item.content?.replace(/\s+/g, ' ').trim() ?? ''
}
</script>

<template>
  <div class="page-shell">
    <header class="mb-4 flex items-center justify-between">
      <div>
        <h1 class="text-display font-extrabold tracking-tight text-ink">日记</h1>
        <p class="mt-1 text-caption text-ink-3">共 {{ items.length }} 篇 · 好好收藏</p>
      </div>
      <div class="flex items-center gap-2">
        <button type="button" class="ic" aria-label="搜索" @click="searchOpen = !searchOpen">
          <svg viewBox="0 0 24 24">
            <circle cx="11" cy="11" r="7" />
            <path d="M21 21l-4.3-4.3" />
          </svg>
        </button>
      </div>
    </header>

    <van-search
      v-if="searchOpen"
      :model-value="keyword"
      class="mb-3 !bg-transparent !p-0"
      placeholder="搜索标题或内容"
      shape="round"
      autofocus
      @update:model-value="keyword = $event"
      @search="onSearch"
      @cancel="closeSearch"
    />

    <div class="seg mb-4">
      <button
        v-for="segment in segments"
        :key="segment.value"
        type="button"
        class="s"
        :class="{ on: (visibility ?? 0) === segment.value }"
        @click="onSegmentChange(segment.value)"
      >
        {{ segment.label }}
      </button>
    </div>

    <LoadMoreList
      :loading="loading"
      :finished="finished"
      :error="error"
      :refreshing="refreshing"
      :empty="items.length === 0"
      @load="loadMore"
      @refresh="refresh"
    >
      <SkeletonDiaryList v-if="loading && items.length === 0" />
      <div v-else class="timeline">
        <div class="tl-line"></div>

        <section v-for="group in timeline" :key="group.date" class="tl-group">
          <div class="tl-anchor">
            <span :class="group.today ? 'dot dot--today' : 'dot'"></span>
            <span class="date">{{ group.label }}</span>
            <span class="wk">{{ group.weekday }}</span>
          </div>

          <div class="tl-cards">
            <article
              v-for="item in itemsOf(group.date)"
              :key="item.id"
              class="d-card pressable"
              @click="router.push(`/diary/detail/${item.id}`)"
            >
              <div class="flex items-center gap-2">
                <h2 v-if="item.title" class="min-w-0 flex-1 truncate text-title font-bold text-ink">
                  {{ item.title }}
                </h2>
                <span v-else class="min-w-0 flex-1 truncate text-title font-bold text-ink">
                  {{ VISIBILITY_LABELS[item.visibility] ?? '日记' }}
                </span>
                <span :class="visibilityTagClass(item.visibility)">
                  {{ VISIBILITY_LABELS[item.visibility] ?? '私密' }}
                </span>
              </div>

              <p class="mt-2 text-body leading-relaxed text-ink-2 ellipsis-2">{{ previewOf(item) }}</p>

              <div v-if="item.mediaPaths.length > 0" class="mt-2.5 flex gap-1.5">
                <img
                  v-for="media in item.mediaPaths.slice(0, 3)"
                  :key="media"
                  :src="ossThumb(media, 480)"
                  :class='[imageHeightClass(item.mediaPaths.length), "flex-1 rounded-medium object-cover"]'
                  alt=""
                  loading="lazy"
                  decoding="async"
                />
              </div>

              <div class="mt-3 flex items-center">
                <div class="flex items-center gap-1.5 text-body text-ink-2">
                  <span v-if="item.weather">{{ item.weather }}</span>
                  <span v-if="item.mood">{{ item.mood }}</span>
                </div>
                <div class="ml-auto flex items-center gap-3.5 text-caption text-ink-3">
                  <span class="flex items-center gap-1">
                    <svg viewBox="0 0 24 24" class="act-ic">
                      <path d="M12 21C7 16.5 3 13 3 9a4.5 4.5 0 0 1 9-1 4.5 4.5 0 0 1 9 1c0 4-4 7.5-9 12z" />
                    </svg>
                    {{ item.likeCount }}
                  </span>
                  <span class="flex items-center gap-1">
                    <svg viewBox="0 0 24 24" class="act-ic">
                      <path d="M21 11.5a8.5 8.5 0 0 1-12.6 7.4L3 21l2.1-5.4A8.5 8.5 0 1 1 21 11.5z" />
                    </svg>
                    {{ item.commentCount }}
                  </span>
                </div>
              </div>
            </article>
          </div>
        </section>
      </div>

      <template #empty>
        <EmptyState
          emoji="📔"
          title="还没有日记"
          description="从今天开始，记录生活里的小事"
          action-text="写第一篇"
          @action="router.push('/diary/edit')"
        />
      </template>
    </LoadMoreList>

    <!-- 右下角回到顶部 -->
    <ScrollTopFab />
  </div>
</template>

<style scoped>
.ic {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  cursor: pointer;
}

.ic svg {
  width: 19px;
  height: 19px;
  fill: none;
  stroke: var(--color-ink-2);
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

/* 分段控件 */
.seg {
  display: inline-flex;
  width: max-content;
  padding: 3px;
  background: #eef0f4;
  border-radius: 16px;
}

.seg .s {
  padding: 7px 16px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-3);
  background: transparent;
  border: none;
  border-radius: 13px;
  cursor: pointer;
  transition:
    background 150ms,
    color 150ms;
}

.seg .s.on {
  color: #fff;
  background: var(--color-primary);
  box-shadow: 0 2px 8px rgb(79 70 229 / 25%);
}

/* 时间线 */
.timeline {
  position: relative;
  padding-left: 26px;
}

.tl-line {
  position: absolute;
  top: 8px;
  bottom: 0;
  left: 8px;
  width: 2px;
  background: #e4e7ee;
}

.tl-group {
  position: relative;
  margin-bottom: 16px;
}

.tl-anchor {
  position: relative;
  left: -26px;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.tl-anchor .dot {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  width: 18px;
  height: 18px;
  background: #b9bfeb;
  border: 5px solid #e8eaf6;
  border-radius: 50%;
  box-sizing: border-box;
}

.tl-anchor .dot--today {
  background: var(--color-primary);
  border-color: #e9eafb;
  box-shadow: 0 0 0 3px #dadcfb;
}

.tl-anchor .date {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-ink);
}

.tl-anchor .wk {
  font-size: 12px;
  font-weight: 500;
  color: var(--color-ink-3);
}

.tl-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* 日记卡 */
.d-card {
  padding: 16px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 5%);
}

.d-tag {
  flex-shrink: 0;
  padding: 3px 9px;
  font-size: 10px;
  font-weight: 700;
  border-radius: 7px;
}

.d-tag--pub {
  color: var(--color-success);
  background: #e7f6ef;
}

.d-tag--pri {
  color: var(--color-primary);
  background: #eef0ff;
}

.act-ic {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentcolor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}
</style>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchDiaryHall } from '@/api/diary'
import EmptyState from '@/components/ui/EmptyState.vue'
import LoadMoreList from '@/components/ui/LoadMoreList.vue'
import ScrollTopFab from '@/components/ui/ScrollTopFab.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import SegTabs from '@/components/ui/SegTabs.vue'
import { usePaging } from '@/composables/usePaging'
import type { DiaryItem } from '@/types/domain'
import { formatRelativeDate } from '@/utils/format'
import { ossThumb } from '@/utils/oss'

const router = useRouter()

const tabs = [
  { label: '推荐', value: 'recommend' },
  { label: '最新', value: 'latest' },
  { label: '关注', value: 'follow' }
] as const
const activeTab = ref<string>('recommend')
const showSearch = ref(false)
const keyword = ref('')

const paging = usePaging<DiaryItem>((page, size) => fetchDiaryHall({ current: page, size }))

onMounted(() => paging.loadMore())
</script>

<template>
  <div class="page-shell--flat">
    <header class="mb-3">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-display font-bold text-ink">大厅</h1>
          <p class="mt-1 text-caption text-ink-3">看看大家记录的生活</p>
        </div>
        <button type="button" class="topbtn" aria-label="搜索" @click="showSearch = !showSearch">
          <LineIcon name="search" :size="20" />
        </button>
      </div>
    </header>

    <div v-if="showSearch" class="searchbar">
      <LineIcon name="search" :size="16" />
      <input v-model="keyword" type="text" placeholder="搜索日记、用户、标签…" />
    </div>

    <SegTabs v-model="activeTab" :options="[...tabs]" />

    <LoadMoreList
      :loading="paging.loading.value"
      :finished="paging.finished.value"
      :error="paging.error.value"
      :refreshing="paging.refreshing.value"
      :empty="paging.items.value.length === 0"
      @load="paging.loadMore"
      @refresh="paging.refresh"
    >
      <SkeletonList v-if="paging.loading.value && paging.items.value.length === 0" variant="image" :icon="false" :value="false" />
      <template #empty>
        <EmptyState
          emoji="🌍"
          title="暂时还没有公开日记"
          description="写下你的第一篇公开日记吧"
        />
      </template>

      <div class="mt-3 flex flex-col gap-3">
        <article
          v-for="diary in paging.items.value"
          :key="diary.id"
          class="card card--hover"
          @click="router.push(`/diary/detail/${diary.id}`)"
        >
          <div class="flex items-center gap-2.5">
            <van-image
              round
              width="36"
              height="36"
              lazy-load
              :src="ossThumb(diary.authorAvatar, 160) || ''"
              fit="cover"
            >
              <template #error>
                <div
                  class="flex h-9 w-9 items-center justify-center rounded-full bg-primary-soft text-meta text-primary"
                >
                  {{ (diary.authorNickname || '?').slice(0, 1) }}
                </div>
              </template>
            </van-image>
            <div class="min-w-0 flex-1">
              <p class="truncate text-body font-bold text-ink">{{ diary.authorNickname || '匿名用户' }}</p>
              <p class="mt-0.5 text-meta text-ink-3">{{ formatRelativeDate(diary.recordDate) }}</p>
            </div>
            <LineIcon name="more" :size="18" />
          </div>

          <p class="mt-2.5 text-body font-semibold text-ink">{{ diary.title }}</p>
          <p class="mt-1 text-caption text-ink-2 ellipsis-2">{{ diary.content }}</p>

          <div v-if="diary.mediaPaths.length > 0" class="mt-2.5 flex gap-1.5">
            <img
              v-for="path in diary.mediaPaths.slice(0, 3)"
              :key="path"
              :src="ossThumb(path, 480)"
              alt=""
              class="h-20 flex-1 rounded-small object-cover"
              loading="lazy"
              decoding="async"
            />
          </div>

          <div class="mt-2.5 flex items-center gap-4 text-meta text-ink-3">
            <span class="flex items-center gap-1">
              <LineIcon name="heartFill" :size="16" />
              {{ diary.likeCount }}
            </span>
            <span class="flex items-center gap-1">
              <LineIcon name="comment" :size="16" />
              {{ diary.commentCount }}
            </span>
            <span class="ml-auto flex items-center gap-1">
              <LineIcon name="send" :size="15" />
              分享
            </span>
          </div>
        </article>
      </div>
    </LoadMoreList>

    <!-- 右下角回到顶部 -->
    <ScrollTopFab />
  </div>
</template>

<style scoped>
.topbtn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  color: var(--color-ink-2);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  box-shadow: 0 2px 10px rgb(26 26 34 / 5%);
  cursor: pointer;
}

.searchbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  padding: 10px 14px;
  color: var(--color-ink-4);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 20px;
}

.searchbar input {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  color: var(--color-ink);
  background: none;
  border: none;
  outline: none;
}

.searchbar input::placeholder {
  color: var(--color-ink-4);
}
</style>

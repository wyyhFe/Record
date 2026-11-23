<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchDiaryHall } from '@/api/diary'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import type { DiaryItem } from '@/types/domain'
import { usePaging } from '@/composables/usePaging'
import { formatRelativeDate } from '@/utils/format'
import { ossUrl } from '@/utils/oss'

const router = useRouter()

const tabs = [
  { label: '推荐', value: 'recommend' },
  { label: '最新', value: 'latest' },
  { label: '关注', value: 'follow' }
]

const activeTab = ref<string>('recommend')
const showSearch = ref(false)
const keyword = ref('')

const paging = usePaging<DiaryItem>((page, size) => fetchDiaryHall({ current: page, size }))

onMounted(() => paging.loadMore())
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'大厅'" sub="看看大家记录的生活">
      <el-button plain @click="showSearch = !showSearch">🔍 搜索</el-button>
    </AppPageHead>

    <div v-if="showSearch" class="searchbar">
      <el-input v-model="keyword" placeholder="搜索日记、用户、标签…" :prefix-icon="'Search'" />
    </div>

    <el-segmented
      :model-value="activeTab"
      :options="tabs.map((s) => ({ label: s.label, value: s.value }))"
      class="mb-4"
      @change="(v: any) => (activeTab = String(v))"
    />

    <AppEmpty v-if="paging.loading.value && paging.items.value.length === 0" text="加载中…" icon="⏳" />
    <AppEmpty v-else-if="paging.items.value.length === 0" text="暂时还没有公开日记，写下你的第一篇公开日记吧" icon="📢" />

    <div v-else class="grid grid-c3 gap-3">
      <AppCard
        v-for="diary in paging.items.value"
        :key="diary.id"
        class="flex flex-col"
        @click="router.push(`/diary/detail/${diary.id}`)"
      >
        <div class="flex items-center gap-2.5">
          <AppTintBox tone="indigo">{{ (diary.authorNickname || '?').slice(0, 1) }}</AppTintBox>
          <div class="min-w-0 flex-1">
            <p class="truncate text-body font-bold text-ink">{{ diary.authorNickname || '匿名用户' }}</p>
            <p class="mt-0.5 text-meta text-ink-3">{{ formatRelativeDate(diary.recordDate) }}</p>
          </div>
          <span class="text-meta text-ink-4">•••</span>
        </div>

        <p class="mt-2.5 text-body font-semibold text-ink">{{ diary.title }}</p>
        <p class="mt-1 text-caption text-ink-2 ellipsis-2">{{ diary.content }}</p>

        <div v-if="diary.mediaPaths.length > 0" class="mt-2.5 flex gap-1.5">
          <img
            v-for="path in diary.mediaPaths.slice(0, 3)"
            :key="path"
            :src="ossUrl(path)"
            alt=""
            class="h-20 flex-1 rounded-small object-cover"
          />
        </div>

        <div class="mt-2.5 flex items-center gap-4 text-meta text-ink-3">
          <span class="flex items-center gap-1">❤ {{ diary.likeCount }}</span>
          <span class="flex items-center gap-1">💬 {{ diary.commentCount }}</span>
          <span class="ml-auto flex items-center gap-1">↗ 分享</span>
        </div>
      </AppCard>
    </div>

    <p v-if="paging.finished.value && paging.items.value.length > 0" class="py-6 text-center text-meta text-ink-3">
      没有更多了
    </p>
  </div>
</template>

<style scoped>
.searchbar {
  margin-bottom: 12px;
}
</style>

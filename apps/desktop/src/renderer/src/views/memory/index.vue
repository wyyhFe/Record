<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { fetchOnThisDay } from '@/api/calendar'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import type { CalendarDayDetail } from '@/types/domain'
import { formatDate, formatMonthDay } from '@/utils/format'
import { ossUrl } from '@/utils/oss'
import { ElMessage } from 'element-plus'

const today = formatDate(new Date())
const date = ref(today)
const detail = ref<CalendarDayDetail | null>(null)
const loading = ref(false)

const yearDiff = computed(() => {
  if (!detail.value) {
    return 0
  }
  const now = new Date()
  const d = new Date(`${date.value}T00:00:00`)
  return now.getFullYear() - d.getFullYear()
})

async function load(): Promise<void> {
  loading.value = true
  try {
    detail.value = await fetchOnThisDay(date.value)
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function changeDay(offset: number): void {
  const d = new Date(`${date.value}T00:00:00`)
  d.setDate(d.getDate() + offset)
  date.value = formatDate(d)
  void load()
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'那年今日'" :sub="`${formatMonthDay(date)} · 回望过去，遇见自己`">
      <el-button plain @click="changeDay(-1)">‹ 前一天</el-button>
      <el-button plain @click="changeDay(1)">后一天 ›</el-button>
    </AppPageHead>

    <AppEmpty v-if="loading" text="加载中…" icon="⏳" />
    <AppEmpty v-else-if="!detail || detail.diaries.length === 0" text="这一天还没有回忆，记录得越多，回望越丰富" icon="📜" />

    <template v-else>
      <!-- 那年今日 banner -->
      <AppCard variant="hero" class="mb-4">
        <p class="text-[20px] font-extrabold">{{ yearDiff }} 年前的今天</p>
        <p class="mt-1.5 text-meta text-white/80">
          {{ formatMonthDay(date) }} · 一共留下 {{ detail.diaries.length }} 篇回忆
        </p>
        <AppTintBox tone="indigo" class="mt-3 inline-block">📸 点击查看全部回忆</AppTintBox>
      </AppCard>

      <div class="grid grid-c3 gap-3">
        <AppCard v-for="diary in detail.diaries" :key="diary.id" class="overflow-hidden" padding="none">
          <div v-if="diary.mediaPaths.length > 0" class="flex h-36 gap-1">
            <img
              v-for="path in diary.mediaPaths.slice(0, 3)"
              :key="path"
              :src="ossUrl(path)"
              alt=""
              class="min-w-0 flex-1 object-cover"
            />
          </div>
          <div class="p-4">
            <div class="flex items-center justify-between">
              <span class="chip chip--primary">{{ diary.ageLabel || diary.recordDate }}</span>
              <span class="text-meta text-ink-3">{{ diary.recordDate }}</span>
            </div>
            <p class="mt-2 text-body font-semibold text-ink">{{ diary.title }}</p>
            <p class="mt-1 text-caption text-ink-2 ellipsis-2">{{ diary.content }}</p>
          </div>
        </AppCard>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast } from 'vant'

import { fetchOnThisDay } from '@/api/calendar'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import type { CalendarDayDetail } from '@/types/domain'
import { formatDate, formatMonthDay } from '@/utils/format'
import { ossThumb } from '@/utils/oss'

const today = formatDate(new Date())
const date = ref(today)
const detail = ref<CalendarDayDetail | null>(null)
const loading = ref(false)
const showPicker = ref(false)
const pickerValue = ref<string[]>(date.value.split('-'))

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
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function onDateConfirm(): void {
  date.value = pickerValue.value.join('-')
  showPicker.value = false
  void load()
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="那年今日">
      <template #right>
        <AppButton size="small" variant="soft" @click="showPicker = true">切换日期</AppButton>
      </template>
    </AppNavbar>

    <van-loading v-if="loading" class="py-16" vertical>加载中…</van-loading>

    <EmptyState
      v-else-if="!detail || detail.diaries.length === 0"
      emoji="🕰️"
      title="这一天还没有回忆"
      description="记录得越多，回望越丰富"
    />

    <template v-else>
      <!-- 那年今日 banner -->
      <div class="card--hero mt-3">
        <p class="text-[20px] font-extrabold">{{ yearDiff }} 年前的今天</p>
        <p class="mt-1.5 text-meta text-white/80">
          {{ formatMonthDay(date) }} · 一共留下 {{ detail.diaries.length }} 篇回忆
        </p>
        <span class="mt-3 inline-block rounded-[10px] bg-white/20 px-3 py-1.5 text-meta font-bold">
          📸 点击查看全部回忆
        </span>
      </div>

      <div class="mt-3 flex flex-col gap-3 pb-8">
        <article
          v-for="diary in detail.diaries"
          :key="diary.id"
          class="card overflow-hidden"
        >
          <div v-if="diary.mediaPaths.length > 0" class="flex h-36 gap-1">
            <img
              v-for="path in diary.mediaPaths.slice(0, 3)"
              :key="path"
              :src="ossThumb(path, 480)"
              alt=""
              class="min-w-0 flex-1 object-cover"
              loading="lazy"
              decoding="async"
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
        </article>
      </div>
    </template>

    <van-popup v-model:show="showPicker" position="bottom" round>
      <van-date-picker
        v-model="pickerValue"
        title="选择日期"
        :min-date="new Date(2015, 0, 1)"
        :max-date="new Date(2100, 11, 31)"
        @confirm="onDateConfirm"
        @cancel="showPicker = false"
      />
    </van-popup>
  </div>
</template>

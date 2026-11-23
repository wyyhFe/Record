<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast } from 'vant'
import { useRoute } from 'vue-router'

import { fetchCheckinDayTimeline } from '@/api/checkin'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { CheckinDayDetail } from '@/types/domain'
import { formatDate, formatWeekday } from '@/utils/format'

const route = useRoute()

const today = formatDate(new Date())
const date = ref(typeof route.query.date === 'string' ? route.query.date : today)
const detail = ref<CheckinDayDetail | null>(null)
const loading = ref(false)
const showPicker = ref(false)
const pickerValue = ref<string[]>(date.value.split('-'))

const dateLabel = computed(() => {
  const [, m, d] = date.value.split('-').map(Number)
  return `${m} 月 ${d} 日 · ${formatWeekday(date.value)}`
})

async function load(): Promise<void> {
  loading.value = true
  try {
    detail.value = await fetchCheckinDayTimeline(date.value)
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
    <AppNavbar title="打卡记录" />

    <div class="mt-3 flex items-center justify-between">
      <div>
        <h2 class="text-headline font-extrabold text-ink">{{ dateLabel }}</h2>
        <p v-if="detail" class="mt-1 text-caption text-ink-3">
          当日打卡 {{ detail.totalCount }} 次 · 覆盖 {{ detail.taskCount }} 个任务
        </p>
      </div>
      <AppButton variant="soft" size="small" @click="showPicker = true">切换日期</AppButton>
    </div>

    <van-loading v-if="loading" class="py-16" vertical>加载中…</van-loading>

    <EmptyState
      v-else-if="!detail || detail.records.length === 0"
      emoji="📅"
      title="这一天没有打卡记录"
    />

    <div v-else class="mt-3 flex flex-col gap-3 pb-8">
      <article v-for="record in detail.records" :key="record.id" class="card">
        <div class="flex items-start justify-between gap-3">
          <div class="min-w-0">
            <div class="flex items-center gap-2">
              <span class="tint-box tint-box--ok">
                <LineIcon name="check" :size="18" />
              </span>
              <p class="text-body font-semibold text-ink">{{ record.taskName }}</p>
            </div>
            <p class="mt-2 pl-8 text-meta text-ink-3">
              {{ record.checkedAt.slice(11, 16) }}
              <span v-if="record.remark"> · {{ record.remark }}</span>
            </p>
            <div v-if="record.tagNames && record.tagNames.length > 0" class="mt-2 flex flex-wrap gap-1 pl-8">
              <span
                v-for="tag in record.tagNames"
                :key="tag"
                class="rounded-full bg-primary-soft px-2 py-0.5 text-meta text-primary"
              >
                {{ tag }}
              </span>
            </div>
          </div>
          <span v-if="record.isMend" class="chip shrink-0 text-warning">补卡</span>
        </div>
      </article>
    </div>

    <van-popup v-model:show="showPicker" position="bottom" round>
      <van-date-picker
        v-model="pickerValue"
        title="选择日期"
        :min-date="new Date(2020, 0, 1)"
        :max-date="new Date()"
        @confirm="onDateConfirm"
        @cancel="showPicker = false"
      />
    </van-popup>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { fetchCheckinDayTimeline } from '@/api/checkin'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppSectionRow from '@/components/ui/AppSectionRow.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import type { CheckinDayDetail } from '@/types/domain'
import { formatDate, formatWeekday } from '@/utils/format'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()

const today = formatDate(new Date())
const date = ref(typeof route.query.date === 'string' ? route.query.date : today)
const detail = ref<CheckinDayDetail | null>(null)
const loading = ref(false)

const dateLabel = computed(() => {
  const [, m, d] = date.value.split('-').map(Number)
  return `${m} 月 ${d} 日 · ${formatWeekday(date.value)}`
})

async function load(): Promise<void> {
  loading.value = true
  try {
    detail.value = await fetchCheckinDayTimeline(date.value)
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
    <AppPageHead :title="'打卡记录'" :sub="dateLabel">
      <el-button plain @click="changeDay(-1)">‹ 前一天</el-button>
      <el-button plain @click="changeDay(1)">后一天 ›</el-button>
      <el-button type="primary" @click="router.push('/checkin')">返回打卡</el-button>
    </AppPageHead>

    <AppCard>
      <AppSectionRow title="">
        <div>
          <p class="text-headline font-bold text-ink">{{ dateLabel }}</p>
          <p v-if="detail" class="mt-1 text-caption text-ink-3">
            当日打卡 {{ detail.totalCount }} 次 · 覆盖 {{ detail.taskCount }} 个任务
          </p>
        </div>
        <el-tag type="primary" size="small">当天记录</el-tag>
      </AppSectionRow>

      <AppEmpty v-if="loading" text="加载中…" icon="⏳" />
      <AppEmpty v-else-if="!detail || detail.records.length === 0" text="这一天没有打卡记录" icon="🗓️" />

      <div v-else class="flex flex-col gap-3">
        <article v-for="record in detail.records" :key="record.id" class="rec">
          <div class="flex items-start justify-between gap-3">
            <div class="min-w-0">
              <div class="flex items-center gap-2">
                <AppTintBox tone="green">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="h-[18px] w-[18px]">
                    <path d="M20 6L9 17l-5-5" />
                  </svg>
                </AppTintBox>
                <p class="text-body font-semibold text-ink">{{ record.taskName }}</p>
              </div>
              <p class="mt-2 pl-8 text-meta text-ink-3">
                {{ record.checkedAt.slice(11, 16) }}
                <span v-if="record.remark"> · {{ record.remark }}</span>
              </p>
              <div v-if="record.tagNames && record.tagNames.length > 0" class="mt-2 flex flex-wrap gap-1 pl-8">
                <span v-for="tag in record.tagNames" :key="tag" class="chip chip--primary">{{ tag }}</span>
              </div>
            </div>
            <span v-if="record.isMend" class="chip shrink-0 text-warning">补卡</span>
          </div>
        </article>
      </div>
    </AppCard>
  </div>
</template>

<style scoped>
.rec {
  padding: 14px 16px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 12px;
}
</style>

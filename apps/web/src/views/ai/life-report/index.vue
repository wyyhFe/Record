<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showFailToast } from 'vant'

import { fetchLifeReportHistory, requestLifeReport } from '@/api/ai'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import type { LifeReportHistoryItem, LifeReportPeriod } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'

const router = useRouter()

const period = ref<LifeReportPeriod>('week')
const generating = ref(false)
const history = ref<LifeReportHistoryItem[]>([])
const loadingHistory = ref(false)

const PERIOD_OPTIONS: Array<{ label: string; value: LifeReportPeriod; desc: string }> = [
  { label: '周报', value: 'week', desc: '上一个完整自然周' },
  { label: '月报', value: 'month', desc: '上一个完整自然月' }
]

const currentPeriodLabel = computed(
  () => PERIOD_OPTIONS.find((option) => option.value === period.value)?.label ?? '周报'
)

async function loadHistory(): Promise<void> {
  loadingHistory.value = true
  try {
    const page = await fetchLifeReportHistory({ current: 1, size: 20 })
    history.value = page.list ?? []
  } catch (error) {
    if (error instanceof ApiError) {
      showFailToast(error.message)
    }
  } finally {
    loadingHistory.value = false
  }
}

async function onGenerate(): Promise<void> {
  generating.value = true
  try {
    const result = await requestLifeReport({ period: period.value })
    if (result.id) {
      await router.push(`/ai/life-report/${result.id}`)
    } else {
      // 未落库（极端降级）时仍给出提示，避免用户以为按钮没响应
      showFailToast('报告已生成但未保存，请重试')
    }
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '生成失败，请稍后再试')
  } finally {
    generating.value = false
    void loadHistory()
  }
}

function openDetail(id: string): void {
  void router.push(`/ai/life-report/${id}`)
}

onMounted(loadHistory)
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar title="生活周报" />

    <div class="mt-3 px-4">
      <div class="period-tabs">
        <button
          v-for="option in PERIOD_OPTIONS"
          :key="option.value"
          type="button"
          class="period-chip"
          :class="{ 'period-chip--active': period === option.value }"
          @click="period = option.value"
        >
          {{ option.label }}
        </button>
      </div>
      <p class="mt-2 text-meta text-ink-3">
        汇总你在{{ PERIOD_OPTIONS.find((o) => o.value === period)?.desc }}里写的日记、打卡与即将到来的纪念日。
      </p>
    </div>

    <div class="mt-4 px-4">
      <AppButton block :loading="generating" @click="onGenerate">
        {{ generating ? '正在生成…' : `生成${currentPeriodLabel}` }}
      </AppButton>
    </div>

    <div class="mt-8">
      <p class="px-4 text-section font-semibold text-ink">历史报告</p>

      <div v-if="loadingHistory" class="py-10 text-center text-caption text-ink-3">加载中…</div>

      <EmptyState
        v-else-if="history.length === 0"
        emoji="📖"
        title="还没有生成过报告"
        description="点上面的按钮，让 AI 帮你回看这段时间"
      />

      <div v-else class="mt-3 space-y-3 px-4">
        <button
          v-for="item in history"
          :key="item.id"
          type="button"
          class="history-card"
          @click="openDetail(String(item.id))"
        >
          <div class="flex items-center justify-between gap-2">
            <p class="truncate text-section font-semibold text-ink">{{ item.title }}</p>
            <span class="shrink-0 text-meta text-ink-3">{{ item.period === 'week' ? '周报' : '月报' }}</span>
          </div>
          <p class="mt-1 line-clamp-2 text-caption text-ink-2">{{ item.summary }}</p>
          <p class="mt-2 text-meta text-ink-3">
            {{ item.startDate }} ~ {{ item.endDate }} · {{ formatShortDateTime(item.createdAt) }}
          </p>
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.period-tabs {
  display: flex;
  gap: 8px;
}

.period-chip {
  flex: 1;
  padding: 10px 0;
  border: 1px solid var(--color-line);
  border-radius: 12px;
  background: var(--color-surface);
  font-size: 14px;
  font-weight: 600;
  color: var(--color-ink-2);
}

.period-chip--active {
  border-color: var(--tint-indigo);
  background: var(--tint-indigo);
  color: var(--color-primary);
}

.history-card {
  display: block;
  width: 100%;
  padding: 14px 16px;
  border: 1px solid var(--color-line);
  border-radius: 14px;
  background: var(--color-surface);
  text-align: left;
}
</style>

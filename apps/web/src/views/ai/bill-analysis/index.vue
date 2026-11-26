<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showFailToast } from 'vant'

import { fetchBillAnalysisHistory, requestBillAnalysis } from '@/api/ai'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { BillAnalysisHistoryItem, BillAnalysisResult } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'

const BAR_COLORS = ['#4f46e5', '#10b981', '#f59e0b', '#ef4444', '#8a8f9c']

const router = useRouter()
const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const analyzing = ref(false)
const result = ref<BillAnalysisResult | null>(null)
const history = ref<BillAnalysisHistoryItem[]>([])
const loadingHistory = ref(false)

const monthLabel = computed(() => `${year.value} 年 ${month.value} 月`)

/** 历史按日期分组（今天/昨天/M月D日），构成时间线 */
const historyGroups = computed(() => {
  const buckets = new Map<string, BillAnalysisHistoryItem[]>()
  for (const item of history.value) {
    const label = groupLabel(item.createdAt)
    const list = buckets.get(label)
    if (list) {
      list.push(item)
    } else {
      buckets.set(label, [item])
    }
  }
  return [...buckets.entries()].map(([label, items]) => ({ label, items }))
})

function groupLabel(createdAt: string): string {
  const day = createdAt?.slice(0, 10) ?? ''
  const today = new Date()
  const todayKey = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`
  const yesterday = new Date(today.getTime() - 86400000)
  const yesterdayKey = `${yesterday.getFullYear()}-${String(yesterday.getMonth() + 1).padStart(2, '0')}-${String(yesterday.getDate()).padStart(2, '0')}`
  if (day === todayKey) return '今天'
  if (day === yesterdayKey) return '昨天'
  const [, m, d] = day.split('-')
  return m && d ? `${Number(m)}月${Number(d)}日` : day
}

function goDetail(id: string | number): void {
  void router.push(`/ai/bill-analysis/detail/${id}`)
}

const breakdown = computed(() => {
  const r = result.value
  const categories = r?.expenseCategories ?? []
  if (categories.length === 0) {
    return []
  }
  const max = Math.max(...categories.map((item) => item.amount), 1)
  return categories
    .slice(0, 5)
    .map((item, index) => ({
      ...item,
      percent: Math.round((item.amount / max) * 100),
      color: BAR_COLORS[index % BAR_COLORS.length]
    }))
})

const totalExpense = computed(() => {
  const r = result.value
  if (!r) {
    return 0
  }
  return r.expenseCategories?.reduce((sum, item) => sum + item.amount, 0) ?? 0
})

function changeMonth(offset: number): void {
  const date = new Date(year.value, month.value - 1 + offset, 1)
  year.value = date.getFullYear()
  month.value = date.getMonth() + 1
}

async function onAnalyze(): Promise<void> {
  analyzing.value = true
  try {
    result.value = await requestBillAnalysis({ year: year.value, month: month.value })
    await loadHistory()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '分析失败')
  } finally {
    analyzing.value = false
  }
}

async function loadHistory(): Promise<void> {
  loadingHistory.value = true
  try {
    const page = await fetchBillAnalysisHistory({ current: 1, size: 20 })
    history.value = page.list ?? []
  } catch {
    // 历史为空时静默
  } finally {
    loadingHistory.value = false
  }
}

onMounted(loadHistory)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="AI 账单分析" />

    <!-- 月份切换 + 分析按钮 -->
    <div class="card mt-3">
      <div class="mnav">
        <button class="mnav-btn" type="button" @click="changeMonth(-1)">
          <LineIcon name="chevron-left" :size="16" />
        </button>
        <span class="text-body font-bold text-ink">{{ monthLabel }}</span>
        <button class="mnav-btn" type="button" @click="changeMonth(1)">
          <LineIcon name="chevron-right" :size="16" />
        </button>
      </div>
      <AppButton class="mt-3" block :loading="analyzing" :disabled="analyzing" @click="onAnalyze">
        <template #icon>
          <LineIcon name="spark" :size="16" />
        </template>
        {{ analyzing ? 'AI 分析中…' : '开始分析' }}
      </AppButton>
    </div>

    <!-- 分析结果 -->
    <section v-if="result" class="mt-3">
      <div class="card--hero relative overflow-hidden">
        <span class="hero-circle" aria-hidden="true" />
        <p class="relative z-10 text-meta text-white/85">本月总支出</p>
        <p class="relative z-10 mt-1 text-[32px] font-extrabold leading-none tracking-tight text-white">
          {{ totalExpense.toLocaleString('zh-CN') }}
        </p>
        <div v-if="breakdown.length > 0" class="relative z-10 mt-3.5 flex flex-wrap gap-2">
          <span
            v-for="item in breakdown"
            :key="item.name"
            class="rounded-lg bg-white/20 px-2.5 py-1 text-[11px] font-semibold text-white"
          >
            {{ item.name }} {{ item.percent }}%
          </span>
        </div>
      </div>

      <div class="card mt-3">
        <p class="text-body font-bold text-ink">支出结构分析</p>
        <div v-if="breakdown.length > 0" class="mt-3.5 flex flex-col gap-3">
          <div v-for="item in breakdown" :key="item.name" class="flex items-center gap-2.5">
            <span class="w-11 shrink-0 text-meta text-ink-2">{{ item.name }}</span>
            <div class="h-2.5 flex-1 overflow-hidden rounded-full bg-surface-soft">
              <i
                class="block h-full rounded-full"
                :style="{ width: `${item.percent}%`, background: item.color }"
              />
            </div>
            <span class="w-12 shrink-0 text-right text-meta font-bold text-ink">
              {{ item.amount.toLocaleString('zh-CN') }}
            </span>
          </div>
        </div>
        <p v-else class="mt-3 text-caption text-ink-3">该月暂无支出数据</p>
      </div>

      <div class="mt-3 flex gap-2.5 rounded-large border border-[#dde1f5] bg-[#fbfbff] p-4">
        <span class="tint-box tint--indigo shrink-0">
          <LineIcon name="spark" :size="16" />
        </span>
        <p class="text-caption leading-relaxed text-ink-2">
          {{ result.suggestions?.join(' ') || result.summary }}
        </p>
      </div>
    </section>

    <!-- 历史分析（时间线） -->
    <section class="mt-4 pb-8">
      <p class="section-title mb-2">历史分析</p>
      <van-loading v-if="loadingHistory" class="py-8" vertical>加载中…</van-loading>
      <EmptyState v-else-if="history.length === 0" emoji="📊" title="还没有分析记录" />
      <div v-else class="timeline flex flex-col">
        <div v-for="group in historyGroups" :key="group.label" class="tl-group">
          <div class="tl-day">
            <span class="tl-dot" />
            <span class="text-meta font-bold text-ink-2">{{ group.label }}</span>
          </div>
          <div class="tl-items">
            <article
              v-for="item in group.items"
              :key="item.id"
              class="card card--hover pressable"
              @click="goDetail(item.id)"
            >
              <div class="flex items-center gap-2">
                <LineIcon name="clock" :size="13" />
                <span class="text-meta text-ink-3">{{ formatShortDateTime(item.createdAt) }}</span>
                <LineIcon name="chevRight" :size="14" class="ml-auto text-ink-4" />
              </div>
              <p class="mt-1.5 text-caption leading-relaxed text-ink-2 ellipsis-2">{{ item.summary }}</p>
            </article>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.mnav {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.mnav-btn {
  display: flex;
  width: 32px;
  height: 32px;
  align-items: center;
  justify-content: center;
  color: var(--color-ink-2);
  background: var(--color-surface-soft);
  border: none;
  border-radius: 10px;
  cursor: pointer;
}

.hero-circle {
  position: absolute;
  top: -50px;
  right: -50px;
  width: 170px;
  height: 170px;
  background: rgb(255 255 255 / 13%);
  border-radius: 50%;
}

/* ── 历史时间线 ── */
.timeline {
  position: relative;
  padding-left: 14px;
}

.timeline::before {
  content: '';
  position: absolute;
  top: 6px;
  bottom: 6px;
  left: 4px;
  width: 2px;
  background: var(--color-line, #eceef3);
  border-radius: 1px;
}

.tl-group + .tl-group {
  margin-top: 16px;
}

.tl-day {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.tl-dot {
  position: absolute;
  left: -14px;
  width: 10px;
  height: 10px;
  background: var(--color-primary, #4f46e5);
  border: 2px solid var(--color-surface, #fff);
  border-radius: 50%;
}

.tl-items {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
</style>

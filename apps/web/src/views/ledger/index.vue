<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { fetchMonthLedger, fetchPeriodStatistics } from '@/api/ledger'
import { useLedgerSheet } from '@/composables/useLedgerSheet'
import EmptyState from '@/components/ui/EmptyState.vue'
import FilterTabs from '@/components/ui/FilterTabs.vue'
import { LEDGER_TYPE_LABELS, LedgerType } from '@/constants/enums'
import type { LedgerEntry } from '@/types/domain'
import { formatAmount, formatSignedAmount } from '@/utils/format'

const router = useRouter()
const { openLedgerSheet, savedTick } = useLedgerSheet()

const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const activeType = ref<number>(0)
const entries = ref<LedgerEntry[]>([])
const incomeTotal = ref(0)
const expenseTotal = ref(0)
const loading = ref(false)

const monthLabel = computed(() => `${year.value} 年 ${month.value} 月`)
const balance = computed(() => incomeTotal.value - expenseTotal.value)

function monthRange(): { startDate: string; endDate: string } {
  const pad = (n: number) => String(n).padStart(2, '0')
  const start = new Date(year.value, month.value - 1, 1)
  const end = new Date(year.value, month.value, 0)
  return {
    startDate: `${start.getFullYear()}-${pad(start.getMonth() + 1)}-${pad(start.getDate())}`,
    endDate: `${end.getFullYear()}-${pad(end.getMonth() + 1)}-${pad(end.getDate())}`
  }
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const range = monthRange()
    const [page, incomeStats, expenseStats] = await Promise.all([
      fetchMonthLedger(year.value, month.value),
      fetchPeriodStatistics({ ...range, type: LedgerType.INCOME }),
      fetchPeriodStatistics({ ...range, type: LedgerType.EXPENSE })
    ])
    entries.value = page.list ?? []
    incomeTotal.value = incomeStats.totalAmount ?? 0
    expenseTotal.value = expenseStats.totalAmount ?? 0
  } catch {
    // 空账本属于正常态，不弹错误
  } finally {
    loading.value = false
  }
}

function changeMonth(offset: number): void {
  const date = new Date(year.value, month.value - 1 + offset, 1)
  year.value = date.getFullYear()
  month.value = date.getMonth() + 1
  void load()
}

onMounted(load)

// 记账弹窗保存后刷新本月流水与统计
watch(savedTick, () => {
  void load()
})
</script>

<template>
  <div class="page-shell">
    <header class="mb-3 flex items-start justify-between">
      <h1 class="text-display font-extrabold tracking-tight text-ink">记账</h1>
      <div class="flex shrink-0 items-center gap-2">
        <button type="button" class="topbtn" @click="router.push('/ledger/books')">
          <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="6" width="18" height="14" rx="2" />
            <path d="M3 10h18M8 3v6M16 3v6" />
          </svg>
        </button>
        <button type="button" class="pill-btn" @click="openLedgerSheet()">+ 记一笔</button>
      </div>
    </header>

    <!-- 收支统计（月份切换集成在卡内） -->
    <section class="card--hero mb-3 p-4">
      <div class="mb-2 flex items-center justify-between">
        <button type="button" class="mnav mnav--light" aria-label="上个月" @click="changeMonth(-1)">
          <svg viewBox="0 0 24 24"><path d="M15 18l-6-6 6-6" /></svg>
        </button>
        <span class="text-caption font-bold text-white/95">{{ monthLabel }}</span>
        <button type="button" class="mnav mnav--light" aria-label="下个月" @click="changeMonth(1)">
          <svg viewBox="0 0 24 24"><path d="M9 18l6-6-6-6" /></svg>
        </button>
      </div>
      <p class="text-meta text-white/80">本月支出</p>
      <p class="mt-0.5 text-[30px] font-extrabold tracking-tight">¥ {{ formatAmount(expenseTotal) }}</p>
      <div class="mt-3 flex gap-8 border-t border-white/15 pt-2.5">
        <div>
          <p class="text-meta text-white/70">本月收入</p>
          <p class="mt-0.5 text-body font-bold text-white">{{ formatAmount(incomeTotal) }}</p>
        </div>
        <div>
          <p class="text-meta text-white/70">结余</p>
          <p class="mt-0.5 text-body font-bold text-white">{{ formatAmount(balance) }}</p>
        </div>
      </div>
    </section>

    <FilterTabs
      v-model="activeType"
      class="mb-3"
      :options="[
        { label: '全部', value: 0 },
        { label: '收入', value: LedgerType.INCOME },
        { label: '支出', value: LedgerType.EXPENSE }
      ]"
    />

    <!-- 明细 -->
    <div class="section-row">
      <h3 class="section-title">本月明细</h3>
      <button type="button" class="section-link" @click="router.push('/ledger/monthly')">月度账单 ›</button>
    </div>

    <SkeletonList v-if="loading && entries.length === 0" variant="row" :icon="false" /><EmptyState v-if="!loading && entries.length === 0" emoji="🧾" title="本月还没有记账" />

    <div v-else class="flex flex-col gap-3 pb-20">
      <article
        v-for="entry in entries.filter((item) => activeType === 0 || item.type === activeType)"
        :key="entry.id"
        class="card card--hover flex items-center justify-between"
        @click="openLedgerSheet(entry.id)"
      >
        <div class="min-w-0">
          <p class="truncate text-body font-medium text-ink">{{ entry.remark || '无备注' }}</p>
          <p class="mt-1 text-meta text-ink-3">
            {{ entry.entryDate }} · {{ LEDGER_TYPE_LABELS[entry.type] }}
          </p>
        </div>
        <span
          class="text-title font-semibold"
          :class="entry.type === LedgerType.INCOME ? 'text-success' : 'text-ink'"
        >
          {{ formatSignedAmount(entry.amount, entry.type) }}
        </span>
      </article>
    </div>
  </div>
</template>

<style scoped>
.topbtn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  box-shadow: 0 2px 8px rgb(26 26 34 / 5%);
  cursor: pointer;
}

.topbtn svg {
  width: 19px;
  height: 19px;
  fill: none;
  stroke: var(--color-primary);
  stroke-width: 1.8;
}

.pill-btn {
  height: 40px;
  padding: 0 16px;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  background: var(--primary-gradient);
  border: none;
  border-radius: 20px;
  box-shadow: 0 6px 16px rgb(79 70 229 / 30%);
  cursor: pointer;
}

.mnav {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 8px;
  cursor: pointer;
}

.mnav svg {
  width: 13px;
  height: 13px;
  fill: none;
  stroke: var(--color-ink-3);
  stroke-width: 2.2;
  stroke-linecap: round;
}

/* 浅色版月份切换（用在渐变 hero 卡内） */
.mnav--light {
  background: rgb(255 255 255 / 18%);
  border-color: transparent;
}

.mnav--light svg {
  stroke: #fff;
}

.card--hero {
  background-image: var(--primary-gradient);
  color: #fff;
  box-shadow: 0 8px 24px rgb(79 70 229 / 22%);
}
</style>

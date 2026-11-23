<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { fetchMonthLedger, fetchPeriodStatistics } from '@/api/ledger'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppSectionRow from '@/components/ui/AppSectionRow.vue'
import { LEDGER_TYPE_LABELS, LedgerType } from '@/constants/enums'
import type { LedgerEntry } from '@/types/domain'
import { formatAmount, formatSignedAmount } from '@/utils/format'

const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const entries = ref<LedgerEntry[]>([])
const incomeTotal = ref(0)
const expenseTotal = ref(0)
const loading = ref(false)

const monthLabel = computed(() => `${year.value} 年 ${month.value} 月`)
const balance = computed(() => incomeTotal.value - expenseTotal.value)

const groupedByDay = computed(() => {
  const map = new Map<string, LedgerEntry[]>()
  for (const entry of entries.value) {
    const list = map.get(entry.entryDate) ?? []
    list.push(entry)
    map.set(entry.entryDate, list)
  }
  return [...map.entries()].sort((a, b) => (a[0] < b[0] ? 1 : -1))
})

/** 分类占比（按备注粗分组，真实分类需后端聚合接口） */
const categoryRows = computed(() => {
  const groups = new Map<string, number>()
  for (const entry of entries.value.filter((item) => item.type === LedgerType.EXPENSE)) {
    const key = entry.remark || '其他'
    groups.set(key, (groups.get(key) ?? 0) + entry.amount)
  }
  const max = Math.max(1, ...groups.values())
  return [...groups.entries()]
    .sort((a, b) => b[1] - a[1])
    .slice(0, 5)
    .map(([name, amount], index) => ({
      name,
      amount,
      index: index + 1,
      width: Math.round((amount / max) * 100)
    }))
})

async function load(): Promise<void> {
  loading.value = true
  try {
    const pad = (n: number) => String(n).padStart(2, '0')
    const start = `${year.value}-${pad(month.value)}-01`
    const end = `${year.value}-${pad(month.value)}-${pad(new Date(year.value, month.value, 0).getDate())}`
    const [page, incomeStats, expenseStats] = await Promise.all([
      fetchMonthLedger(year.value, month.value),
      fetchPeriodStatistics({ startDate: start, endDate: end, type: LedgerType.INCOME }),
      fetchPeriodStatistics({ startDate: start, endDate: end, type: LedgerType.EXPENSE })
    ])
    entries.value = page.list ?? []
    incomeTotal.value = incomeStats.totalAmount ?? 0
    expenseTotal.value = expenseStats.totalAmount ?? 0
  } catch {
    // 空数据不提示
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
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'月度账单'" :sub="`${monthLabel} · 收入支出汇总`">
      <el-button plain aria-label="上个月" @click="changeMonth(-1)">‹ 上月</el-button>
      <el-button plain aria-label="下个月" @click="changeMonth(1)">下月 ›</el-button>
    </AppPageHead>

    <!-- 收支统计 -->
    <AppCard class="mb-4">
      <div class="grid grid-cols-3 text-center">
        <div>
          <p class="text-meta text-ink-3">收入</p>
          <p class="mt-1 text-title font-extrabold text-success">+{{ formatAmount(incomeTotal) }}</p>
        </div>
        <div class="border-l border-line">
          <p class="text-meta text-ink-3">支出</p>
          <p class="mt-1 text-title font-extrabold text-ink">-{{ formatAmount(expenseTotal) }}</p>
        </div>
        <div class="border-l border-line">
          <p class="text-meta text-ink-3">结余</p>
          <p class="mt-1 text-title font-extrabold text-primary">{{ formatAmount(balance) }}</p>
        </div>
      </div>
    </AppCard>

    <div class="grid grid-c2 items-start">
      <!-- 分类排行 -->
      <AppCard v-if="categoryRows.length > 0">
        <AppSectionRow title="分类排行" />
        <div
          v-for="row in categoryRows"
          :key="row.name"
          class="flex items-center gap-3 border-b border-surface-soft py-3 last:border-b-0"
        >
          <span class="w-5 text-center text-body font-extrabold" :class="row.index <= 3 ? 'text-primary' : 'text-ink-4'">
            {{ row.index }}
          </span>
          <div class="min-w-0 flex-1">
            <p class="text-body font-semibold text-ink">{{ row.name }}</p>
            <div class="mt-1.5 h-1.5 overflow-hidden rounded-full bg-surface-soft">
              <div
                class="h-full rounded-full"
                :style="{ width: `${row.width}%`, background: 'var(--primary-gradient)' }"
              />
            </div>
          </div>
          <span class="text-body font-bold text-ink">¥{{ formatAmount(row.amount) }}</span>
        </div>
      </AppCard>

      <!-- 按日分组 -->
      <div v-if="entries.length > 0" class="flex flex-col gap-4">
        <section v-for="[day, list] in groupedByDay" :key="day">
          <p class="mb-2 px-1 text-meta text-ink-3">{{ day }}</p>
          <AppCard>
            <div v-for="entry in list" :key="entry.id" class="flex items-center justify-between border-b border-surface-soft py-2.5 last:border-b-0">
              <div class="min-w-0">
                <p class="truncate text-body text-ink">{{ entry.remark || '无备注' }}</p>
                <p class="mt-1 text-meta text-ink-3">{{ LEDGER_TYPE_LABELS[entry.type] }}</p>
              </div>
              <span
                class="text-body font-semibold"
                :class="entry.type === LedgerType.INCOME ? 'text-success' : 'text-ink'"
              >
                {{ formatSignedAmount(entry.amount, entry.type) }}
              </span>
            </div>
          </AppCard>
        </section>
      </div>
    </div>

    <AppEmpty v-if="loading && entries.length === 0" text="加载中…" icon="⏳" />
    <AppEmpty v-else-if="entries.length === 0" text="本月没有流水" icon="💴" />
  </div>
</template>

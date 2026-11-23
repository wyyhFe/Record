<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchMonthLedger, fetchPeriodStatistics } from '@/api/ledger'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppStatCard from '@/components/ui/AppStatCard.vue'
import { LEDGER_TYPE_LABELS, LedgerType } from '@/constants/enums'
import type { LedgerEntry } from '@/types/domain'
import { formatAmount, formatSignedAmount } from '@/utils/format'

const router = useRouter()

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

const segments = [
  { label: '全部', value: 0 },
  { label: '收入', value: LedgerType.INCOME },
  { label: '支出', value: LedgerType.EXPENSE }
]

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

const filtered = computed(() =>
  entries.value.filter((item) => activeType.value === 0 || item.type === activeType.value)
)

function goEdit(entry: LedgerEntry): void {
  void router.push({ path: '/ledger/edit', query: { id: entry.id } })
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead title="记账" :sub="`${monthLabel} · 记录每一笔收支`">
      <el-button plain @click="router.push('/ledger/books')">账本管理</el-button>
      <el-button plain @click="router.push('/ledger/monthly')">月度账单</el-button>
      <el-button type="primary" @click="router.push('/ledger/edit')">+ 记一笔</el-button>
    </AppPageHead>

    <!-- 月份切换 + 统计 -->
    <div class="grid grid-c4">
      <AppCard variant="hero">
        <div class="text-meta text-white/80">本月支出</div>
        <div class="mt-1 text-display font-extrabold text-white">¥ {{ formatAmount(expenseTotal) }}</div>
        <div class="mt-1 text-meta text-white/70">收入 ¥ {{ formatAmount(incomeTotal) }} → 结余 ¥ {{ formatAmount(balance) }}</div>
      </AppCard>
      <AppStatCard label="本月收入" :value="`+${formatAmount(incomeTotal)}`" delta="收入总计" delta-color="var(--color-success)" />
      <AppStatCard
        label="本月结余"
        :value="formatAmount(balance)"
        :delta="balance >= 0 ? '收入大于支出' : '支出大于收入'"
        :delta-color="balance >= 0 ? 'var(--color-ink-3)' : 'var(--color-danger)'"
      />
      <AppCard>
        <div class="text-meta text-ink-3">月份</div>
        <div class="mt-1.5 flex items-center gap-2.5">
          <button type="button" class="mnav" aria-label="上个月" @click="changeMonth(-1)">‹</button>
          <span class="text-title font-bold text-ink">{{ monthLabel }}</span>
          <button type="button" class="mnav" aria-label="下个月" @click="changeMonth(1)">›</button>
        </div>
      </AppCard>
    </div>

    <!-- 过滤 -->
    <div class="page-head mt-4">
      <el-segmented
        :model-value="activeType"
        :options="segments.map((s) => ({ label: s.label, value: s.value }))"
        @change="(v: any) => (activeType = Number(v))"
      />
      <span class="text-caption text-ink-3">共 {{ filtered.length }} 笔</span>
    </div>

    <!-- 明细表 -->
    <AppCard>
      <AppEmpty v-if="!loading && filtered.length === 0" text="本月还没有记账" icon="💴" />
      <el-table v-else :data="filtered" row-key="id" @row-click="(row: any) => goEdit(row)" :row-style="{ cursor: 'pointer' }">
        <el-table-column label="日期" width="110">
          <template #default="{ row }">{{ row.entryDate }}</template>
        </el-table-column>
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="row.type === LedgerType.INCOME ? 'success' : 'warning'" size="small">{{ LEDGER_TYPE_LABELS[row.type] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="分类" width="120">
          <template #default="{ row }">{{ row.categoryName || '未分类' }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="220">
          <template #default="{ row }">
            <span class="max-w-[220px] truncate text-ink-3">{{ row.remark || '无备注' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="130" align="right">
          <template #default="{ row }">
            <span class="font-semibold" :class="row.type === LedgerType.INCOME ? 'text-success' : 'text-ink'">
              {{ formatSignedAmount(row.amount, row.type) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="right">
          <template #default>
            <el-button type="primary" link size="small">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </AppCard>
  </div>
</template>

<style scoped>
.mnav {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  font-size: 14px;
  color: var(--color-ink-3);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 8px;
  cursor: pointer;
}

.mnav:hover {
  color: var(--color-primary);
  border-color: var(--color-primary);
}
</style>

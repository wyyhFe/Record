<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { fetchCalendarSummaryRecent, fetchYearlyDiaryCount } from '@/api/calendar'
import { fetchCheckinHeatmap } from '@/api/checkin'
import { fetchPeriodStatistics } from '@/api/ledger'
import { fetchMemorialDays } from '@/api/memorial'
import { useDailyInfo } from '@/composables/useDailyInfo'
import { useGreeting } from '@/composables/useGreeting'
import { useLedgerSheet } from '@/composables/useLedgerSheet'
import { LedgerType } from '@/constants/enums'
import { useAuthStore } from '@/stores/auth'
import type { DaySummary, MemorialDay } from '@/types/domain'
import { formatAmount, formatMonthDay, formatRelativeDate, formatWeekday, formatYearMonth } from '@/utils/format'

const router = useRouter()
const authStore = useAuthStore()
const { text: greeting } = useGreeting()
const { openLedgerSheet } = useLedgerSheet()

const displayName = computed(() => authStore.nickname ?? '朋友')

// 每日短句 + 天气（前端直连免费 API，失败静默）
const { quote, weather, load: loadDailyInfo } = useDailyInfo()

function loadWeatherByLocation(): void {
  if (!navigator.geolocation) {
    void loadDailyInfo()
    return
  }
  navigator.geolocation.getCurrentPosition(
    (position) => {
      void loadDailyInfo(position.coords.latitude, position.coords.longitude)
    },
    () => {
      // 定位失败只加载短句，不加载天气
      void loadDailyInfo()
    },
    { timeout: 8000 }
  )
}

const today = new Date()
const todayISO = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`
const dateLabel = computed(() => `${formatMonthDay(todayISO)} ${formatWeekday(todayISO)}`)
const monthLabel = computed(() => formatYearMonth(today))

const diaryDays = ref(0)
const monthIncome = ref(0)
const monthExpense = ref(0)
const checkinStreak = ref(0)
const recentDays = ref<DaySummary[]>([])
const memorials = ref<MemorialDay[]>([])

/** 最近记录：取近 7 天里有内容的日子，按时间倒序 */
const recentRecords = computed(() =>
  [...recentDays.value]
    .filter((day) => day.diaryCount > 0 || day.checkinCount > 0)
    .sort((a, b) => b.date.localeCompare(a.date))
    .slice(0, 4)
    .map((day) => ({
      date: day.date,
      label: formatRelativeDate(day.date),
      hasDiary: day.diaryCount > 0,
      diaryCount: day.diaryCount,
      checkinCount: day.checkinCount,
      title: day.diaryCount > 0 ? '写了日记' : '完成了打卡',
      sub: [day.diaryCount > 0 ? `日记 ${day.diaryCount} 篇` : '', day.checkinCount > 0 ? `打卡 ${day.checkinCount} 次` : '']
        .filter(Boolean)
        .join(' · '),
      path: day.diaryCount > 0 ? '/diary' : '/checkin'
    }))
)

function daysUntil(item: MemorialDay): number {
  const target = new Date(`${item.memorialDate}T00:00:00`)
  const from = new Date()
  from.setHours(0, 0, 0, 0)
  let next = target
  if (item.annualRepeat) {
    next = new Date(from.getFullYear(), target.getMonth(), target.getDate())
    if (next.getTime() < from.getTime()) {
      next = new Date(from.getFullYear() + 1, target.getMonth(), target.getDate())
    }
  }
  return Math.round((next.getTime() - from.getTime()) / 86400000)
}

const upcoming = computed(() =>
  [...memorials.value].sort((a, b) => daysUntil(a) - daysUntil(b)).slice(0, 3)
)

const quickEntries = [
  { label: '写日记', path: '/diary/edit', tint: 'tint--indigo', icon: 'M4 6h16M4 12h16M4 18h10' },
  {
    label: '记一笔',
    path: '__ledger_sheet__',
    tint: 'tint--green',
    icon: 'M4 7h16v12H4zM4 11h16M9 4v6M17 4v6'
  },
  { label: '打卡', path: '/checkin', tint: 'tint--amber', icon: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M8 12.5l2.5 2.5L16 9.5' },
  {
    label: '勋章',
    path: '/checkin/medals',
    tint: 'tint--rose',
    icon: 'M12 3l2.5 5.5L20 9l-4 4 1 6-5-3-5 3 1-6-4-4 5.5-.5z'
  }
] as const

/** 快捷入口点击：记一笔在当前页弹出全局记账弹窗，其余跳转路由 */
function onQuickEntry(path: string): void {
  if (path === '__ledger_sheet__') {
    openLedgerSheet()
    return
  }
  void router.push(path)
}

async function load(): Promise<void> {
  void authStore.loadProfile()
  loadWeatherByLocation() // 加载每日短句 + 天气（不阻塞主体）
  const monthStart = `${monthLabel.value}-01`
  const monthEnd = `${monthLabel.value}-${String(new Date(today.getFullYear(), today.getMonth() + 1, 0).getDate()).padStart(2, '0')}`

  const [days, income, expense, heatmap, summary, memorialPage] = await Promise.allSettled([
    fetchYearlyDiaryCount(),
    fetchPeriodStatistics({ startDate: monthStart, endDate: monthEnd, type: LedgerType.INCOME }),
    fetchPeriodStatistics({ startDate: monthStart, endDate: monthEnd, type: LedgerType.EXPENSE }),
    fetchCheckinHeatmap(today.getFullYear(), today.getMonth() + 1),
    fetchCalendarSummaryRecent(7),
    fetchMemorialDays(1, 50)
  ])

  if (days.status === 'fulfilled') diaryDays.value = days.value
  if (income.status === 'fulfilled') monthIncome.value = income.value.totalAmount
  if (expense.status === 'fulfilled') monthExpense.value = expense.value.totalAmount
  if (heatmap.status === 'fulfilled') checkinStreak.value = heatmap.value.currentStreak
  if (summary.status === 'fulfilled') recentDays.value = summary.value.days
  if (memorialPage.status === 'fulfilled') memorials.value = memorialPage.value.list ?? []
}

onMounted(load)

// 记账弹窗保存后刷新本月收支统计
const { savedTick } = useLedgerSheet()
watch(savedTick, () => {
  void load()
})
</script>

<template>
  <div class="page-shell">
    <header class="mb-3.5 flex items-start justify-between">
      <div class="min-w-0">
        <h1 class="text-display font-extrabold tracking-tight text-ink">{{ greeting }}，{{ displayName }}</h1>
        <p class="mt-0.5 text-caption text-ink-3">
          {{ dateLabel }} · 记录生活第 {{ diaryDays }} 天
        </p>
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <button type="button" class="topbtn" aria-label="搜索" @click="router.push('/diary')">
          <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="11" cy="11" r="7" />
            <path d="M21 21l-4.3-4.3" />
          </svg>
        </button>
        <button type="button" class="hall-btn" @click="router.push('/discover')">
          <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="9" />
            <path d="M3 12h18M12 3c2.5 2.6 3.8 5.7 3.8 9S14.5 18.4 12 21c-2.5-2.6-3.8-5.7-3.8-9S9.5 5.6 12 3z" />
          </svg>
          <span>大厅</span>
        </button>
      </div>
    </header>

    <!-- 天气 + 每日短句 -->
    <section class="weather mb-3.5">
      <p class="wl">
        <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round" fill="none">
          <circle cx="12" cy="12" r="4" />
          <path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M19.1 4.9l-1.4 1.4M6.3 17.7l-1.4 1.4" />
        </svg>
        今日 · 天气与短句
      </p>
      <!-- 短句：外部接口异步返回后淡入，替换占位语，避免生硬闪现 -->
      <Transition name="daily-fade" mode="out-in">
        <p v-if="quote" :key="quote.text" class="q">"{{ quote.text }}"</p>
        <p v-else :key="'placeholder'" class="q">记录当下，就是最好的时光。</p>
      </Transition>
      <Transition name="daily-fade">
        <p v-if="quote" class="qa">
          —— {{ quote.author || '佚名' }}{{ quote.from ? ` · 摘自《${quote.from}》` : '' }}
        </p>
      </Transition>
      <!-- 天气：定位/接口异步返回后淡入上浮 -->
      <Transition name="daily-rise">
        <div v-if="weather" class="wr">
          <span class="text-2xl leading-none">{{ weather.emoji }}</span>
          <span class="temp">{{ weather.temperature }}°</span>
          <span class="desc">{{ weather.description }} · 风速 {{ weather.windSpeed }} km/h</span>
        </div>
      </Transition>
    </section>

    <!-- 快捷入口 -->
    <section class="card mb-3.5">
      <div class="grid grid-cols-4 gap-2.5 px-3 py-4">
        <button
          v-for="entry in quickEntries"
          :key="entry.label"
          type="button"
          class="flex flex-col items-center gap-1.5"
          @click="onQuickEntry(entry.path)"
        >
          <span class="qbox" :class="entry.tint">
            <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
              <path :d="entry.icon" />
            </svg>
          </span>
          <span class="text-meta text-ink-2">{{ entry.label }}</span>
        </button>
      </div>
    </section>

    <!-- 最近记录 -->
    <section class="card mb-3.5 px-4 pt-4 pb-2">
      <div class="mb-2 flex items-center justify-between">
        <h3 class="text-headline font-bold text-ink">最近记录</h3>
        <button type="button" class="text-caption font-semibold text-primary" @click="router.push('/diary')">
          查看全部 ›
        </button>
      </div>
      <p v-if="recentRecords.length === 0" class="py-3 text-caption text-ink-3">
        这几天还没有记录，今天开始吧
      </p>
      <button
        v-for="record in recentRecords"
        :key="record.date"
        type="button"
        class="rrow"
        @click="router.push(record.path)"
      >
        <span class="rem" :style="{ background: record.hasDiary ? 'var(--tint-indigo)' : 'var(--tint-amber)' }">
          {{ record.hasDiary ? '📔' : '✅' }}
        </span>
        <span class="min-w-0 flex-1 text-left">
          <span class="block truncate text-body font-semibold text-ink">{{ record.title }}</span>
          <span class="mt-0.5 block text-meta text-ink-3">{{ record.sub || '记录' }}</span>
        </span>
        <span class="shrink-0 text-meta text-ink-4">{{ record.label }}</span>
      </button>
    </section>

    <!-- 本月记账 -->
    <section class="card mb-3.5 px-4 py-4">
      <div class="mb-3 flex items-center justify-between">
        <h3 class="text-headline font-bold text-ink">本月记账</h3>
        <button type="button" class="text-caption font-semibold text-primary" @click="router.push('/ledger')">
          明细 ›
        </button>
      </div>
      <div class="grid grid-cols-2 gap-3">
        <div>
          <p class="text-meta text-ink-3">收入</p>
          <p class="mt-1 text-title font-bold text-success">{{ formatAmount(monthIncome) }}</p>
        </div>
        <div>
          <p class="text-meta text-ink-3">支出</p>
          <p class="mt-1 text-title font-bold text-ink">{{ formatAmount(monthExpense) }}</p>
        </div>
      </div>
    </section>

    <!-- 即将到来 -->
    <section class="card px-4 py-4">
      <div class="mb-3 flex items-center justify-between">
        <h3 class="text-headline font-bold text-ink">即将到来</h3>
        <button type="button" class="text-caption font-semibold text-primary" @click="router.push('/memorial')">
          全部 ›
        </button>
      </div>
      <p v-if="upcoming.length === 0" class="text-caption text-ink-3">还没有纪念日</p>
      <div v-else class="flex flex-col">
        <button
          v-for="item in upcoming"
          :key="item.id"
          type="button"
          class="rrow"
          @click="router.push('/memorial')"
        >
          <span class="rem" style="background: var(--tint-rose)">🎂</span>
          <span class="min-w-0 flex-1 text-left">
            <span class="block truncate text-body font-semibold text-ink">{{ item.title }}</span>
            <span class="mt-0.5 block text-meta text-ink-3">
              {{ item.memorialDate }} · 连续打卡 {{ checkinStreak }} 天
            </span>
          </span>
          <span class="shrink-0 text-meta font-semibold text-primary">
            {{ daysUntil(item) === 0 ? '就是今天' : `${daysUntil(item)} 天后` }}
          </span>
        </button>
      </div>
    </section>
  </div>
</template>

<style scoped>
/* 顶部圆形按钮 */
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
  width: 20px;
  height: 20px;
  fill: none;
  stroke: var(--color-primary);
  stroke-width: 1.8;
}

/* 大厅入口（胶囊） */
.hall-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  padding: 0 14px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 20px;
  box-shadow: 0 2px 8px rgb(26 26 34 / 5%);
  cursor: pointer;
}

.hall-btn svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: var(--color-primary);
  stroke-width: 1.8;
}

.hall-btn span {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-primary);
}

/* 天气卡 */
.weather {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 18px 20px;
  overflow: hidden;
  color: #fff;
  background: var(--primary-gradient);
  border: none;
  border-radius: 20px;
  box-shadow: 0 8px 24px rgb(79 70 229 / 22%);
}

.weather::after {
  position: absolute;
  top: -70px;
  right: -50px;
  width: 180px;
  height: 180px;
  content: '';
  background: rgb(255 255 255 / 12%);
  border-radius: 50%;
}

.weather > * {
  position: relative;
  z-index: 2;
}

.weather .wl {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.5px;
  opacity: 0.85;
}

.weather .wl svg {
  width: 14px;
  height: 14px;
  stroke: #fff;
  stroke-width: 1.8;
}

.weather .q {
  font-size: 16px;
  font-weight: 600;
  line-height: 1.6;
}

.weather .qa {
  font-size: 12px;
  opacity: 0.8;
}

.weather .wr {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 2px;
}

.weather .wr .temp {
  font-size: 26px;
  font-weight: 800;
}

.weather .wr .desc {
  font-size: 12px;
  opacity: 0.85;
}

/* 天气/短句 异步返回后的过渡动画（避免生硬闪现） */
.daily-fade-enter-active,
.daily-fade-leave-active {
  transition: opacity 0.35s ease;
}

.daily-fade-enter-from,
.daily-fade-leave-to {
  opacity: 0;
}

.daily-rise-enter-active,
.daily-rise-leave-active {
  transition:
    opacity 0.4s ease,
    transform 0.4s ease;
}

.daily-rise-enter-from {
  opacity: 0;
  transform: translateY(6px);
}

.daily-rise-leave-to {
  opacity: 0;
}

/* 快捷入口图标底座 */
.qbox {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 16px;
}

.qbox svg {
  width: 22px;
  height: 22px;
  fill: none;
  stroke-width: 1.8;
}

.tint--indigo {
  background: var(--tint-indigo);
}

.tint--indigo svg {
  stroke: var(--color-primary);
}

.tint--green {
  background: var(--tint-green);
}

.tint--green svg {
  stroke: var(--color-success);
}

.tint--amber {
  background: var(--tint-amber);
}

.tint--amber svg {
  stroke: var(--color-warning);
}

.tint--rose {
  background: var(--tint-rose);
}

.tint--rose svg {
  stroke: var(--color-danger);
}

/* 列表行 */
.rrow {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 10px 0;
  background: none;
  border: none;
  border-bottom: 1px solid var(--color-surface-soft);
  cursor: pointer;
}

.rrow:last-child {
  border-bottom: none;
}

.rem {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  font-size: 17px;
  border-radius: 11px;
}
</style>

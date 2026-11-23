<script setup lang="ts">
import { computed, onMounted, ref, useTemplateRef } from 'vue'
import { useRouter } from 'vue-router'

import { fetchYearlyDiaryCount } from '@/api/calendar'
import { fetchCheckinHeatmap } from '@/api/checkin'
import { fetchPeriodStatistics } from '@/api/ledger'
import { fetchDiaryList } from '@/api/diary'
import AppleCardCarousel from '@/components/inspira/apple-card-carousel/AppleCardCarousel.vue'
import AppleCard from '@/components/inspira/apple-card-carousel/AppleCard.vue'
import PathMarquee from '@/components/inspira/path-marquee/PathMarquee.vue'
import InteractiveHoverButton from '@/components/inspira/interactive-hover-button/InteractiveHoverButton.vue'
import NumberTicker from '@/components/inspira/number-ticker/NumberTicker.vue'
import FlipWords from '@/components/inspira/flip-words/FlipWords.vue'
import CardSpotlight from '@/components/inspira/card-spotlight/CardSpotlight.vue'
import Sparkles from '@/components/inspira/sparkles/Sparkles.vue'
import { SparklesText } from '@/components/inspira/sparkles-text'
import { Confetti } from '@/components/inspira/confetti'
import Dock from '@/components/inspira/dock/Dock.vue'
import DockIcon from '@/components/inspira/dock/DockIcon.vue'
import DockSeparator from '@/components/inspira/dock/DockSeparator.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import { useDailyInfo } from '@/composables/useDailyInfo'
import { LedgerType } from '@/constants/enums'
import { useAuthStore } from '@/stores/auth'
import type { DiaryItem } from '@/types/domain'
import { formatAmount, formatMonthDay, formatRelativeDate, formatWeekday, formatYearMonth } from '@/utils/format'

const router = useRouter()
const authStore = useAuthStore()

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
      void loadDailyInfo()
    },
    { timeout: 8000 }
  )
}

const today = new Date()
const todayISO = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`
const dateLabel = computed(() => `${formatMonthDay(todayISO)} ${formatWeekday(todayISO)}`)
const monthLabel = computed(() => formatYearMonth(today))

const greeting = computed(() => {
  const h = today.getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const diaryDays = ref(0)
const monthIncome = ref(0)
const monthExpense = ref(0)
const checkinStreak = ref(0)
const recentDiaries = ref<DiaryItem[]>([])

/** 首页统计卡 */
const statCards = computed(() => [
  {
    label: '本月日记',
    value: `${diaryDays.value}`,
    unit: '天',
    delta: `累计 ${diaryDays.value} 天`,
    tone: 'indigo',
    icon: '📔'
  },
  {
    label: '本月支出',
    value: formatAmount(monthExpense.value, true),
    unit: '',
    delta: `收入 ¥${formatAmount(monthIncome.value, true)}`,
    tone: 'green',
    icon: '💴'
  },
  {
    label: '连续打卡',
    value: `${checkinStreak.value}`,
    unit: '天',
    delta: '坚持就是胜利',
    tone: 'amber',
    icon: '🔥'
  }
])

/** 快捷入口 */
const quickEntries = [
  { title: '写日记', desc: '记录今天的点滴', emoji: '📔', tone: 'indigo' as const, to: '/diary/edit' },
  { title: '记一笔', desc: '收入 / 支出', emoji: '💴', tone: 'green' as const, to: '/ledger/edit' },
  { title: '今日打卡', desc: '完成任务', emoji: '✅', tone: 'amber' as const, to: '/checkin' },
  { title: '那年今日', desc: '历史回忆', emoji: '🕘', tone: 'rose' as const, to: '/memory' }
]

function formatMood(row: DiaryItem): string {
  return row.mood || '—'
}

function visibilityType(row: DiaryItem): 'primary' | 'success' | 'danger' {
  if (row.visibility === 1) return 'danger'
  if (row.visibility === 2) return 'primary'
  return 'success'
}

function visibilityText(row: DiaryItem): string {
  if (row.visibility === 1) return '私密'
  if (row.visibility === 2) return '共享'
  return '公开'
}

/** 最近日记 → AppleCardCarousel 卡片数据 */
const carouselCards = computed(() =>
  recentDiaries.value.map((d) => ({
    src: d.mediaPaths?.[0] || '',
    title: d.title || '无标题',
    category: formatMonthDay(d.recordDate),
    item: d
  }))
)


async function load(): Promise<void> {
  void authStore.loadProfile()
  loadWeatherByLocation()
  const monthStart = `${monthLabel.value}-01`
  const monthEnd = `${monthLabel.value}-${String(new Date(today.getFullYear(), today.getMonth() + 1, 0).getDate()).padStart(2, '0')}`

  const [days, income, expense, heatmap, diaryPage] = await Promise.allSettled([
    fetchYearlyDiaryCount(),
    fetchPeriodStatistics({ startDate: monthStart, endDate: monthEnd, type: LedgerType.INCOME }),
    fetchPeriodStatistics({ startDate: monthStart, endDate: monthEnd, type: LedgerType.EXPENSE }),
    fetchCheckinHeatmap(today.getFullYear(), today.getMonth() + 1),
    fetchDiaryList({ current: 1, size: 6 })
  ])

  if (days.status === 'fulfilled') diaryDays.value = days.value
  if (income.status === 'fulfilled') monthIncome.value = income.value.totalAmount
  if (expense.status === 'fulfilled') monthExpense.value = expense.value.totalAmount
  if (heatmap.status === 'fulfilled') checkinStreak.value = heatmap.value.currentStreak
  if (diaryPage.status === 'fulfilled') recentDiaries.value = diaryPage.value.list ?? []
}

// 首次进入彩带（仅一次）
const confettiRef = useTemplateRef<InstanceType<typeof Confetti>>('confettiEl')
onMounted(() => {
  if (!localStorage.getItem('confettiShown')) {
    setTimeout(() => { confettiRef.value?.fire({ particleCount: 120, spread: 90, origin: { y: 0.7 } }); localStorage.setItem('confettiShown', '1') }, 600)
  }
})

void load()
</script>

<template>
  <div class="page-shell">
    <Confetti ref="confettiEl" class="pointer-events-none fixed inset-0 z-50" />
    <!-- ===== 顶部 Hero：问候 + 天气 + 短句（玻璃渐变） ===== -->
    <section class="hero">
      <div class="hero-orb hero-orb-a" />
      <div class="hero-orb hero-orb-b" />
      <div class="hero-orb hero-orb-c" />
<Sparkles class="hero-sparkles" :particle-color="'rgba(255,255,255,0.9)'" :min-size="1" :max-size="2.5" :speed="3" :particle-density="30" />

      <div class="hero-main">
        <p class="hero-date">{{ dateLabel }}</p>
        <h1 class="hero-greet"><FlipWords :words="[greeting]" :duration="30000" class="hero-flip" />，{{ authStore.profile?.nickname || '朋友' }}</h1>
        <SparklesText class="hero-sub" text="记录每一天的平凡与闪光" :sparkles-count="6" />

        <div class="hero-actions">
          <InteractiveHoverButton text="写日记" @click="router.push('/diary/edit')" />
          <InteractiveHoverButton text="记一笔" @click="router.push('/ledger/edit')" />
        </div>
      </div>

      <div class="hero-side">
        <div class="weather">
          <span class="weather-emoji">{{ weather ? weather.emoji : '⛅' }}</span>
          <div>
            <div class="weather-temp">
              {{ weather ? `${weather.temperature}°` : '16°' }}
              <span class="weather-desc">{{ weather ? weather.description : '多云' }}</span>
            </div>
            <div class="weather-loc">当前位置</div>
          </div>
        </div>
        <div class="quote">
          <p class="quote-text">“{{ quote ? quote.text : '生活的理想，就是为了理想的生活。' }}”</p>
          <p class="quote-author">—— {{ quote ? quote.author || '佚名' : '张闻天' }}</p>
        </div>
      </div>
    </section>

    <!-- ===== 悬浮快捷坞（macOS 放大坞） ===== -->
    <section class="dock-wrap">
      <Dock direction="middle" :magnification="52" :distance="130" class="app-dock">
        <DockIcon>
          <button type="button" class="dock-btn" title="写日记" @click="router.push('/diary/edit')">
            <span class="dock-emoji">📔</span>
          </button>
        </DockIcon>
        <DockIcon>
          <button type="button" class="dock-btn" title="记一笔" @click="router.push('/ledger/edit')">
            <span class="dock-emoji">💴</span>
          </button>
        </DockIcon>
        <DockIcon>
          <button type="button" class="dock-btn" title="今日打卡" @click="router.push('/checkin')">
            <span class="dock-emoji">✅</span>
          </button>
        </DockIcon>
        <DockSeparator />
        <DockIcon>
          <button type="button" class="dock-btn" title="纪念日" @click="router.push('/memorial')">
            <span class="dock-emoji">💝</span>
          </button>
        </DockIcon>
        <DockIcon>
          <button type="button" class="dock-btn" title="那年今日" @click="router.push('/memory')">
            <span class="dock-emoji">🕘</span>
          </button>
        </DockIcon>
      </Dock>
    </section>

    <!-- ===== 统计卡 ===== -->
    <section class="stats">
      <CardSpotlight
        v-for="(card, i) in statCards"
        :key="card.label"
        class="stat"
        gradient-color="rgb(99 102 241 / 20%)"
        :gradient-size="150"
      >
        <div class="stat-top">
          <span class="stat-icon" :class="`stat-icon--${card.tone}`">{{ card.icon }}</span>
          <span class="stat-label">{{ card.label }}</span>
        </div>
        <div class="stat-value">
          <span class="stat-num">
            <NumberTicker :value="Number(i === 0 ? diaryDays : i === 1 ? monthExpense : checkinStreak)" :decimal-places="i === 1 ? 2 : 0" :duration="1200" transition="easeOutCubic" />
          </span>
          <span v-if="card.unit" class="stat-unit">{{ card.unit }}</span>
        </div>
        <p class="stat-delta">{{ card.delta }}</p>
      </CardSpotlight>
    </section>

    <!-- ===== 中部：快捷入口 + 今日一览 ===== -->
    <section class="mid">
      <div class="card">
        <div class="section-row">
          <h3 class="section-title">快捷记录</h3>
        </div>
        <div class="quick-grid">
          <button v-for="q in quickEntries" :key="q.title" type="button" class="quick" @click="router.push(q.to)">
            <span class="quick-icon" :class="`quick-icon--${q.tone}`">{{ q.emoji }}</span>
            <span class="quick-text">
              <span class="quick-title">{{ q.title }}</span>
              <span class="quick-desc">{{ q.desc }}</span>
            </span>
            <span class="quick-arrow">›</span>
          </button>
        </div>
      </div>

      <div class="card">
        <div class="section-row">
          <h3 class="section-title">今日一览</h3>
          <span class="text-caption text-ink-3">{{ todayISO }}</span>
        </div>
        <div class="mini-grid">
          <div class="mini-cell">
            <span class="mini-emoji">📔</span>
            <span class="mini-label">今日日记</span>
            <span class="mini-value">{{ recentDiaries.length > 0 ? '1 篇' : '0 篇' }}</span>
          </div>
          <div class="mini-cell">
            <span class="mini-emoji">💴</span>
            <span class="mini-label">本月支出</span>
            <span class="mini-value">¥{{ formatAmount(monthExpense, true) }}</span>
          </div>
          <div class="mini-cell">
            <span class="mini-emoji">🔥</span>
            <span class="mini-label">连续打卡</span>
            <span class="mini-value">{{ checkinStreak }} 天</span>
          </div>
          <div class="mini-cell">
            <span class="mini-emoji">🕘</span>
            <span class="mini-label">那年今日</span>
            <span class="mini-value">{{ diaryDays > 0 ? diaryDays + ' 天' : '—' }}</span>
          </div>
        </div>
      </div>
    </section>

    <!-- ===== 最近日记：AppleCardCarousel ===== -->
    <section class="carousel-section">
      <div class="section-row">
        <h3 class="section-title">最近日记</h3>
        <button type="button" class="section-link" @click="router.push('/diary')">查看全部 ›</button>
      </div>

      <AppEmpty v-if="recentDiaries.length === 0" text="还没有日记，写一篇吧" />
      <AppleCardCarousel v-else>
        <AppleCard
          v-for="(card, i) in carouselCards"
          :key="card.item.id"
          :card="card"
          :index="i"
        >
          <div class="diary-card-body">
            <p class="diary-card-content">{{ card.item.content }}</p>
            <div class="diary-card-meta">
              <el-tag :type="visibilityType(card.item)" size="small" effect="light" round>{{ visibilityText(card.item) }}</el-tag>
              <el-tag type="primary" effect="plain" size="small" round>{{ formatMood(card.item) }}</el-tag>
              <span class="diary-card-date">{{ formatRelativeDate(card.item.recordDate) }}</span>
            </div>
          </div>
        </AppleCard>
      </AppleCardCarousel>
    </section>

    <!-- ===== 底部：路径跑马灯（装饰 + 通往快捷） ===== -->
    <section class="marquee-section">
      <PathMarquee
        :path="'M 0,50 C 25,30 50,70 100,50'"
        :viewBox="'0 0 100 100'"
        :base-velocity="3"
        :repeat="4"
        class="marquee"
      >
        <div v-for="q in quickEntries" :key="q.title" class="marquee-item">
          <span class="marquee-emoji">{{ q.emoji }}</span>
          <span class="marquee-text">{{ q.title }}</span>
        </div>
      </PathMarquee>
    </section>
  </div>
</template>

<style scoped>
/* ===== Hero ===== */
.hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 32px;
  min-height: 210px;
  padding: 30px 36px;
  overflow: hidden;
  color: #fff;
  background: linear-gradient(120deg, #4f46e5 0%, #6d5df0 55%, #8b5cf6 100%);
  border-radius: 22px;
  box-shadow: 0 18px 50px rgb(99 102 241 / 30%);
}

.hero-sparkles {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.7;
}

.hero-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(60px);
  opacity: 0.5;
  pointer-events: none;
}

.hero-orb-a {
  top: -80px;
  right: 120px;
  width: 260px;
  height: 260px;
  background: #a855f7;
  animation: drift-a 16s ease-in-out infinite;
}

.hero-orb-b {
  bottom: -100px;
  left: 30%;
  width: 220px;
  height: 220px;
  background: #22d3ee;
  opacity: 0.35;
  animation: drift-b 20s ease-in-out infinite;
}

.hero-orb-c {
  top: -60px;
  right: -40px;
  width: 180px;
  height: 180px;
  background: #f0abfc;
  opacity: 0.4;
  animation: drift-c 24s ease-in-out infinite;
}

@keyframes drift-a {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(-30px, 24px); }
}

@keyframes drift-b {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(40px, -20px); }
}

@keyframes drift-c {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(-20px, -30px); }
}

.hero-main {
  position: relative;
  z-index: 1;
}

.hero-date {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.4px;
  opacity: 0.75;
}

.hero-greet {
  margin-top: 8px;
  font-size: 30px;
  font-weight: 800;
  letter-spacing: -0.6px;
}

.hero-sub {
  margin-top: 8px;
  font-size: 14px;
  opacity: 0.75;
}

.hero-actions {
  display: flex;
  gap: 10px;
  margin-top: 22px;
}



.hero-side {
  position: relative;
  z-index: 1;
  display: flex;
  flex: none;
  flex-direction: column;
  gap: 12px;
  width: 300px;
}

.weather {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 18px;
  background: rgb(255 255 255 / 14%);
  border: 1px solid rgb(255 255 255 / 18%);
  border-radius: 16px;
  backdrop-filter: blur(8px);
}

.weather-emoji {
  font-size: 34px;
  line-height: 1;
}

.weather-temp {
  font-size: 26px;
  font-weight: 800;
  line-height: 1.1;
}

.weather-desc {
  margin-left: 6px;
  font-size: 13px;
  font-weight: 500;
  opacity: 0.85;
}

.weather-loc {
  margin-top: 2px;
  font-size: 11px;
  opacity: 0.6;
}

.quote {
  padding: 0 4px;
}

.quote-text {
  font-size: 13px;
  line-height: 1.6;
  opacity: 0.85;
}

.quote-author {
  margin-top: 4px;
  font-size: 11px;
  text-align: right;
  opacity: 0.55;
}

/* ===== 悬浮快捷坞 ===== */
.dock-wrap {
  display: flex;
  justify-content: center;
  margin-top: 18px;
}

.app-dock {
  border: 1px solid var(--color-line) !important;
  background: rgb(255 255 255 / 70%) !important;
  box-shadow: 0 14px 40px rgb(26 26 34 / 10%);
}

.dock-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  background: linear-gradient(135deg, #eef0ff, #f5f3ff);
  border: none;
  border-radius: 50%;
  cursor: pointer;
  transition: transform 150ms ease;
}

.dock-btn:hover {
  transform: scale(1.06);
}

.dock-emoji {
  font-size: 20px;
}

/* ===== 统计卡 ===== */
.stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-top: 16px;
}

.stat {
  padding: 18px 20px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 16px;
  box-shadow: var(--shadow-card);
  transition: transform 150ms ease, box-shadow 150ms ease;
}

.stat:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-card-hover);
}

.stat-top {
  display: flex;
  align-items: center;
  gap: 10px;
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  font-size: 18px;
  border-radius: 11px;
}

.stat-icon--indigo { background: #eef0ff; }
.stat-icon--green { background: #e7f6ef; }
.stat-icon--amber { background: #fff3e0; }

.stat-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--color-ink-3);
}

.stat-value {
  display: flex;
  align-items: baseline;
  gap: 4px;
  margin-top: 12px;
}

.stat-num {
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.5px;
  color: var(--color-ink);
  font-variant-numeric: tabular-nums;
}

.stat-unit {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-3);
}

.stat-delta {
  margin-top: 6px;
  font-size: 11px;
  color: var(--color-ink-3);
}

/* ===== 中部 ===== */
.mid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-top: 16px;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px;
}

.quick {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  cursor: pointer;
  text-align: left;
  background: var(--color-surface-soft);
  border: 1px solid transparent;
  border-radius: 14px;
  transition: background 150ms ease, border-color 150ms ease, transform 150ms ease;
}

.quick:hover {
  background: #fff;
  border-color: rgb(79 70 229 / 22%);
  transform: translateY(-1px);
  box-shadow: 0 8px 22px rgb(26 26 34 / 7%);
}

.quick-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  font-size: 20px;
  border-radius: 12px;
}

.quick-icon--indigo { background: #eef0ff; }
.quick-icon--green { background: #e7f6ef; }
.quick-icon--amber { background: #fff3e0; }
.quick-icon--rose { background: #fdebee; }

.quick-text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.quick-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-ink);
}

.quick-desc {
  font-size: 11px;
  color: var(--color-ink-3);
}

.quick-arrow {
  font-size: 18px;
  color: var(--color-ink-4);
}

.mini-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
}

.mini-cell {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 14px;
  background: var(--color-surface-soft);
  border-radius: 14px;
}

.mini-emoji {
  font-size: 18px;
}

.mini-label {
  font-size: 11px;
  color: var(--color-ink-3);
}

.mini-value {
  font-size: 17px;
  font-weight: 800;
  color: var(--color-ink);
  font-variant-numeric: tabular-nums;
}

/* ===== 最近日记轮播 ===== */
.carousel-section {
  margin-top: 20px;
}

.diary-card-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 460px;
}

.diary-card-content {
  font-size: 14px;
  line-height: 1.7;
  color: var(--color-ink-2);
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 260px;
  overflow-y: auto;
}

.diary-card-meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.diary-card-date {
  margin-left: auto;
  font-size: 12px;
  color: var(--color-ink-3);
}

/* ===== 路径跑马灯 ===== */
.marquee-section {
  margin-top: 20px;
  overflow: hidden;
  border-radius: 18px;
  background: linear-gradient(120deg, rgb(99 102 241 / 6%), rgb(168 85 247 / 5%));
  border: 1px solid rgb(99 102 241 / 10%);
}

.marquee {
  height: 120px;
  width: 100%;
  color: var(--color-ink-2);
}

.marquee-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 999px;
  box-shadow: var(--shadow-card);
}

.marquee-emoji {
  font-size: 16px;
}

.marquee-text {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-ink);
  white-space: nowrap;
}
</style>

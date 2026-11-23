<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'

import AuroraBackground from '@/components/ui/AuroraBackground.vue'
import { fetchCheckinHeatmap } from '@/api/checkin'
import { fetchDailyQuote, fetchCurrentWeather } from '@/api/external'
import { tokenStorage } from '@/utils/token-storage'
import { formatMonthDay, formatWeekday } from '@/utils/format'

/** 每日短句 + 天气 + 日期 + 打卡状态的桌面组件 */
const quote = ref<{ text: string; author: string } | null>(null)
const weather = ref<{ temperature: number; description: string; emoji: string } | null>(null)
const streak = ref(0)
const todayDone = ref(false)
const loading = ref(true)

const now = ref(new Date())
let clockTimer: ReturnType<typeof setInterval> | null = null

const dateLabel = computed(() => formatMonthDay(todayISO()))
const weekdayLabel = computed(() => formatWeekday(todayISO()))
const timeLabel = computed(
  () => `${String(now.value.getHours()).padStart(2, '0')}:${String(now.value.getMinutes()).padStart(2, '0')}`
)

function todayISO(): string {
  const d = now.value
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

async function loadDaily(): Promise<void> {
  const month = now.value.getMonth() + 1
  const year = now.value.getFullYear()
  const today = todayISO()

  // 天气（需要定位；失败静默）
  if (navigator.geolocation) {
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        fetchCurrentWeather(pos.coords.latitude, pos.coords.longitude)
          .then((w) => (weather.value = w))
          .catch(() => undefined)
      },
      () => undefined,
      { timeout: 6000 }
    )
  }

  // 短句
  fetchDailyQuote()
    .then((q) => (quote.value = q))
    .catch(() => undefined)

  // 打卡（未登录则静默跳过）
  if (tokenStorage.getAccessToken()) {
    fetchCheckinHeatmap(year, month)
      .then((h) => {
        streak.value = h.currentStreak ?? 0
        const todayEntry = h.days?.find((d) => d.date === today)
        todayDone.value = (todayEntry?.completedTasks ?? 0) > 0
      })
      .catch(() => undefined)
      .finally(() => (loading.value = false))
  } else {
    loading.value = false
  }
}

function collapseWidget(): void {
  void window.desktopWidget?.setEnabled(false)
}

function openMain(): void {
  window.desktopWidget?.openMain()
}

onMounted(() => {
  void loadDaily()
  clockTimer = setInterval(() => (now.value = new Date()), 30_000)
})
onUnmounted(() => {
  if (clockTimer) clearInterval(clockTimer)
})
</script>

<template>
  <!-- 透明窗口：整卡为拖动区；底部小按钮非拖动区 -->
  <div class="widget" @dblclick="openMain">
    <AuroraBackground theme="dark" />

    <div class="widget-inner">
      <header class="widget-drag">
        <span class="widget-logo">L</span>
        <span class="widget-title">Life Record</span>
        <span class="widget-drag-hint">双击打开</span>
      </header>

      <div class="widget-body">
        <div class="widget-clock">
          <span class="date-time">{{ timeLabel }}</span>
          <div class="widget-date">
            <span class="date-num">{{ dateLabel }}</span>
            <span class="date-week">{{ weekdayLabel }}</span>
          </div>
        </div>

        <div class="widget-weather">
          <span class="weather-emoji">{{ weather?.emoji || '⛅' }}</span>
          <div class="weather-main">
            <span class="weather-temp">{{ weather ? `${weather.temperature}°` : '--°' }}</span>
            <span class="weather-desc">{{ weather?.description || '天气加载中' }}</span>
          </div>
        </div>

        <div class="widget-quote">
          <p class="quote-text">“{{ quote?.text || '生活明朗，万物可爱。' }}”</p>
          <p v-if="quote?.author" class="quote-author">—— {{ quote.author }}</p>
        </div>

        <div class="widget-checkin">
          <span class="checkin-dot" :class="{ done: todayDone }" />
          <span class="checkin-label">{{ loading ? '加载中' : todayDone ? '今日已完成' : `连续 ${streak} 天` }}</span>
          <span class="checkin-emoji">{{ todayDone ? '✅' : '🔥' }}</span>
        </div>
      </div>

      <footer class="widget-foot">
        <button type="button" class="widget-open" @click="openMain">打开应用</button>
        <button type="button" class="widget-close" @click="collapseWidget">收起</button>
      </footer>
    </div>
  </div>
</template>

<style scoped>
.widget {
  position: relative;
  display: flex;
  width: 100%;
  height: 100vh;
  border-radius: 28px;
  overflow: hidden;
  box-shadow: 0 24px 70px rgb(0 0 0 / 45%);
  user-select: none;
  -webkit-user-select: none;
}

.widget-inner {
  position: relative;
  z-index: 1;
  display: flex;
  flex: 1;
  flex-direction: column;
}

.widget-drag {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 16px 18px 4px;
  -webkit-app-region: drag;
}

.widget-logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  font-size: 13px;
  font-weight: 800;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #a855f7);
  border-radius: 7px;
  box-shadow: 0 4px 12px rgb(99 102 241 / 45%);
}

.widget-title {
  font-size: 12px;
  font-weight: 700;
  color: rgb(255 255 255 / 92%);
}

.widget-drag-hint {
  margin-left: auto;
  font-size: 9px;
  color: rgb(255 255 255 / 40%);
}

.widget-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  gap: 14px;
  padding: 8px 20px;
}

.widget-clock {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.date-time {
  font-size: 44px;
  font-weight: 800;
  letter-spacing: -1px;
  color: #fff;
  font-variant-numeric: tabular-nums;
  line-height: 1;
}

.widget-date {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 6px;
}

.date-num {
  font-size: 15px;
  font-weight: 600;
  color: rgb(255 255 255 / 85%);
}

.date-week {
  font-size: 12px;
  color: rgb(255 255 255 / 50%);
}

.widget-weather {
  display: flex;
  align-items: center;
  gap: 12px;
}

.weather-emoji {
  font-size: 32px;
  line-height: 1;
}

.weather-main {
  display: flex;
  flex-direction: column;
}

.weather-temp {
  font-size: 20px;
  font-weight: 800;
  color: #fff;
  line-height: 1.1;
}

.weather-desc {
  font-size: 11px;
  color: rgb(255 255 255 / 55%);
}

.widget-quote {
  padding: 14px 16px;
  background: rgb(255 255 255 / 10%);
  border: 1px solid rgb(255 255 255 / 12%);
  border-radius: 16px;
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
}

.quote-text {
  font-size: 13px;
  line-height: 1.6;
  color: rgb(255 255 255 / 92%);
}

.quote-author {
  margin-top: 6px;
  font-size: 10px;
  color: rgb(255 255 255 / 50%);
  text-align: right;
}

.widget-checkin {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  background: rgb(255 255 255 / 10%);
  border: 1px solid rgb(255 255 255 / 12%);
  border-radius: 16px;
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
}

.checkin-dot {
  width: 8px;
  height: 8px;
  background: #f59e0b;
  border-radius: 50%;
  box-shadow: 0 0 0 4px rgb(245 158 11 / 20%);
}

.checkin-dot.done {
  background: #10b981;
  box-shadow: 0 0 0 4px rgb(16 185 129 / 20%);
}

.checkin-label {
  flex: 1;
  font-size: 12px;
  font-weight: 600;
  color: rgb(255 255 255 / 85%);
}

.checkin-emoji {
  font-size: 14px;
}

.widget-foot {
  display: flex;
  gap: 8px;
  padding: 8px 20px 18px;
  -webkit-app-region: no-drag;
}

.widget-open,
.widget-close {
  flex: 1;
  height: 32px;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  border: none;
  border-radius: 10px;
  transition: opacity 120ms ease;
}

.widget-open {
  color: #4f46e5;
  background: #fff;
}

.widget-close {
  color: #fff;
  background: rgb(255 255 255 / 16%);
  border: 1px solid rgb(255 255 255 / 18%);
}

.widget-open:hover,
.widget-close:hover {
  opacity: 0.88;
}
</style>

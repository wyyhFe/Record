<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'

import {
  fetchCheckinDayTimeline,
  fetchCheckinHeatmap,
  fetchCheckinTasks,
  fetchMendRemaining,
  submitCheckin
} from '@/api/checkin'
import { ApiError } from '@/api/request'
import EmptyState from '@/components/ui/EmptyState.vue'
import type { CheckinDayDetail, CheckinTask, HeatmapData } from '@/types/domain'
import { formatRelativeDate, formatWeekday } from '@/utils/format'

const router = useRouter()

const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const tasks = ref<CheckinTask[]>([])
const heatmap = ref<HeatmapData | null>(null)
const mendRemaining = ref(0)
const loading = ref(false)
const checking = ref<string | null>(null)

// 日详情弹窗
const showDayDetail = ref(false)
const dayDetailDate = ref('')
const dayDetail = ref<CheckinDayDetail | null>(null)
const dayDetailLoading = ref(false)

const monthDayLabel = computed(() => `${month.value} 月`)
const todayISO = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`

const weekLabels = ['一', '二', '三', '四', '五', '六', '日']

/** 周一为一周起点，补齐前置空格 */
const heatmapCells = computed(() => {
  const data = heatmap.value
  if (!data) {
    return []
  }
  const first = new Date(year.value, month.value - 1, 1)
  const offset = (first.getDay() + 6) % 7
  const cells: Array<{ date: string; total: number; done: number; blank: boolean }> = []
  for (let i = 0; i < offset; i += 1) {
    cells.push({ date: '', total: 0, done: 0, blank: true })
  }
  for (const day of data.days) {
    cells.push({ date: day.date, total: day.totalTasks, done: day.completedTasks, blank: false })
  }
  return cells
})

/** 完成度分档：0 无 / 1 少 / 2 中 / 3 全完成 */
function levelClass(cell: { total: number; done: number; blank: boolean }): string {
  if (cell.blank || cell.total === 0 || cell.done === 0) {
    return ''
  }
  const ratio = cell.done / cell.total
  if (ratio >= 1) {
    return 'hcell--c3'
  }
  if (ratio >= 0.5) {
    return 'hcell--c2'
  }
  return 'hcell--c1'
}

/** 今日任务：最近一次打卡是今天即视为已完成 */
function isDoneToday(task: CheckinTask): boolean {
  return Boolean(task.latestCheckedAt) && task.latestCheckedAt?.slice(0, 10) === todayISO
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const [page, map, remain] = await Promise.all([
      fetchCheckinTasks(),
      fetchCheckinHeatmap(year.value, month.value),
      fetchMendRemaining().catch(() => 0)
    ])
    tasks.value = page.list ?? []
    heatmap.value = map
    mendRemaining.value = remain
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onCheckin(task: CheckinTask): Promise<void> {
  checking.value = task.id
  try {
    await submitCheckin(task.id)
    showSuccessToast('打卡成功')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '打卡失败')
  } finally {
    checking.value = null
  }
}

function changeMonth(offset: number): void {
  const date = new Date(year.value, month.value - 1 + offset, 1)
  year.value = date.getFullYear()
  month.value = date.getMonth() + 1
  void load()
}

/** 点击热力图日期格 → 拉取当日打卡明细并弹窗 */
async function openDayDetail(date: string): Promise<void> {
  if (!date) {
    return
  }
  dayDetailDate.value = date
  showDayDetail.value = true
  dayDetailLoading.value = true
  dayDetail.value = null
  try {
    dayDetail.value = await fetchCheckinDayTimeline(date)
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载当日打卡失败')
    showDayDetail.value = false
  } finally {
    dayDetailLoading.value = false
  }
}

function formatDayTitle(date: string): string {
  const [, m, d] = date.split('-').map(Number)
  return `${m} 月 ${d} 日 ${formatWeekday(date)}`
}

function formatTime(iso: string): string {
  return iso.slice(11, 16)
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <header class="mb-3.5 flex items-start justify-between">
      <div>
        <h1 class="text-display font-extrabold tracking-tight text-ink">打卡</h1>
        <p class="mt-0.5 text-caption text-ink-3">{{ monthDayLabel }} · 坚持就是胜利</p>
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <button type="button" class="topbtn" @click="router.push('/checkin/medals')">
          <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 3l2.5 5.5L20 9l-4 4 1 6-5-3-5 3 1-6-4-4 5.5-.5z" />
          </svg>
        </button>
        <button type="button" class="pill-btn" @click="router.push('/checkin/edit')">+ 新任务</button>
      </div>
    </header>

    <!-- 统计 -->
    <section class="mb-3.5 grid grid-cols-2 gap-3">
      <div class="card px-4 py-[18px]">
        <p class="stat-n text-primary">
          {{ heatmap?.monthCheckinDays ?? 0 }}<span class="stat-u">天</span>
        </p>
        <p class="mt-1 text-caption text-ink-3">本月打卡</p>
      </div>
      <div class="card px-4 py-[18px]">
        <p class="stat-n text-success">
          {{ heatmap?.currentStreak ?? 0 }}<span class="stat-u">天</span>
        </p>
        <p class="mt-1 text-caption text-ink-3">连续打卡 🔥</p>
      </div>
    </section>

    <!-- 热力图 -->
    <section class="card mb-3.5 p-4">
      <div class="mb-3 flex items-center justify-between">
        <h3 class="text-body font-bold text-ink">{{ month }} 月 打卡热力图</h3>
        <div class="flex items-center gap-1.5">
          <button type="button" class="mnav" aria-label="上个月" @click="changeMonth(-1)">
            <svg viewBox="0 0 24 24"><path d="M15 6l-6 6 6 6" /></svg>
          </button>
          <span class="text-meta font-semibold text-primary">{{ year }}</span>
          <button type="button" class="mnav" aria-label="下个月" @click="changeMonth(1)">
            <svg viewBox="0 0 24 24"><path d="M9 6l6 6-6 6" /></svg>
          </button>
        </div>
      </div>

      <div class="heat">
        <span v-for="label in weekLabels" :key="label" class="hcell hcell--dim">{{ label }}</span>
        <button
          v-for="(cell, index) in heatmapCells"
          :key="`${cell.date}-${index}`"
          type="button"
          class="hcell"
          :class="[levelClass(cell), { 'hcell--today': cell.date === todayISO, 'hcell--dim': cell.blank }]"
          :disabled="cell.blank"
          @click="cell.date && openDayDetail(cell.date)"
        >
          {{ cell.blank ? '' : cell.date.slice(-2).replace(/^0/, '') }}
        </button>
      </div>

      <div class="mt-3 flex items-center justify-end gap-1.5 text-meta text-ink-3">
        少
        <span class="lg hcell--c0"></span>
        <span class="lg hcell--c1"></span>
        <span class="lg hcell--c2"></span>
        <span class="lg hcell--c3"></span>
        多
      </div>
      <p v-if="mendRemaining > 0" class="mt-2 text-meta text-ink-3">本月还可补卡 {{ mendRemaining }} 次</p>
    </section>

    <van-loading v-if="loading && tasks.length === 0" class="py-16" vertical>加载中…</van-loading>

    <EmptyState
      v-else-if="tasks.length === 0"
      emoji="✅"
      title="还没有打卡任务"
      description="新建一个任务，开始培养习惯"
      action-text="新建任务"
      @action="router.push('/checkin/edit')"
    />

    <!-- 任务 -->
    <section v-else class="card mb-3.5 p-4">
      <div class="mb-1 flex items-center justify-between">
        <h3 class="text-body font-bold text-ink">打卡任务</h3>
        <button type="button" class="text-caption font-semibold text-primary" @click="router.push('/checkin/edit')">
          ＋ 添加
        </button>
      </div>
      <div v-for="task in tasks" :key="task.id" class="task">
        <span class="ck" :class="isDoneToday(task) ? 'ck--done' : 'ck--pending'">
          <svg v-if="isDoneToday(task)" viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <path d="M20 6L9 17l-5-5" />
          </svg>
          <svg v-else viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="9" />
            <path d="M12 7v5l3.5 2" />
          </svg>
        </span>
        <span class="min-w-0 flex-1">
          <span class="block truncate text-body font-semibold text-ink">{{ task.name }}</span>
          <span class="mt-0.5 block truncate text-meta text-ink-3">
            <template v-if="isDoneToday(task)">已完成 {{ formatTime(task.latestCheckedAt ?? '') }}</template>
            <template v-else-if="task.latestCheckedAt">
              最近 {{ formatRelativeDate(task.latestCheckedAt.slice(0, 10)) }} · 累计 {{ task.totalCount }} 次
            </template>
            <template v-else>还没打过卡</template>
          </span>
        </span>
        <button
          v-if="isDoneToday(task)"
          type="button"
          class="tag tag--ok"
          @click="router.push('/checkin/history')"
        >
          ✓ 完成
        </button>
        <button
          v-else
          type="button"
          class="tag tag--do"
          :disabled="checking === task.id"
          @click="onCheckin(task)"
        >
          {{ checking === task.id ? '打卡中' : '去打卡' }}
        </button>
      </div>
    </section>

    <button
      v-if="tasks.length > 0"
      type="button"
      class="mb-2 w-full rounded-large border border-line bg-surface py-3 text-caption font-semibold text-primary"
      @click="router.push('/checkin/history')"
    >
      查看打卡记录
    </button>

    <!-- 打卡日详情弹窗 -->
    <van-popup v-model:show="showDayDetail" position="bottom" round :style="{ maxHeight: '70vh' }">
      <div class="sheet">
        <div class="sheet-hd">
          <div>
            <p class="text-headline font-bold text-ink">{{ formatDayTitle(dayDetailDate) }}</p>
            <p v-if="dayDetail" class="mt-1 text-caption text-ink-3">
              当日打卡 {{ dayDetail.totalCount }} 次 · 覆盖 {{ dayDetail.taskCount }} 个任务
            </p>
          </div>
          <button type="button" class="close" aria-label="关闭" @click="showDayDetail = false">
            <svg viewBox="0 0 24 24"><path d="M6 6l12 12M18 6L6 18" /></svg>
          </button>
        </div>

        <van-loading v-if="dayDetailLoading" class="py-12" vertical>加载中…</van-loading>

        <template v-else-if="dayDetail">
          <p v-if="dayDetail.records.length === 0" class="py-10 text-center text-caption text-ink-3">
            这一天没有打卡记录
          </p>

          <div v-else class="max-h-[42vh] overflow-y-auto">
            <div v-for="record in dayDetail.records" :key="record.id" class="rec">
              <div class="flex items-center justify-between gap-2">
                <p class="truncate text-body font-semibold text-ink">{{ record.taskName }}</p>
                <span class="shrink-0 text-meta text-ink-3">{{ formatTime(record.checkedAt) }}</span>
              </div>
              <p v-if="record.remark" class="mt-1 text-caption text-ink-2">{{ record.remark }}</p>
              <div v-if="record.tagNames?.length || record.isMend" class="mt-2 flex flex-wrap gap-1.5">
                <span v-for="tag in record.tagNames" :key="tag" class="chip">{{ tag }}</span>
                <span v-if="record.isMend" class="chip chip--warning">补卡</span>
              </div>
            </div>
          </div>

          <button
            type="button"
            class="mt-3 w-full rounded-large border border-line bg-surface-soft py-3 text-caption font-semibold text-primary"
            @click="router.push(`/checkin/history?date=${dayDetailDate}`)"
          >
            查看完整记录
          </button>
        </template>
      </div>
    </van-popup>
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

.stat-n {
  font-size: 30px;
  font-weight: 800;
  letter-spacing: -1px;
  line-height: 1.1;
}

.stat-u {
  margin-left: 3px;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-ink-3);
}

.mnav {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  background: none;
  border: none;
  cursor: pointer;
}

.mnav svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: var(--color-ink-3);
  stroke-width: 2;
  stroke-linecap: round;
}

/* 热力图 */
.heat {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 5px;
}

.hcell {
  display: flex;
  align-items: center;
  justify-content: center;
  aspect-ratio: 1;
  padding: 0;
  font-size: 9px;
  color: var(--color-ink-4);
  background: #eef0f4;
  border: none;
  border-radius: 6px;
  cursor: pointer;
}

.hcell--dim {
  color: var(--color-ink-4);
  cursor: default;
  opacity: 0.55;
}

.hcell--c0 {
  background: #eef0f4;
}

.hcell--c1 {
  background: #c7d4f7;
}

.hcell--c2 {
  background: #93a5ee;
}

.hcell--c3 {
  color: #fff;
  background: var(--color-primary);
}

.hcell--today {
  outline: 2px solid var(--color-primary);
  outline-offset: 1px;
}

.lg {
  display: block;
  width: 12px;
  height: 12px;
  border-radius: 4px;
}

/* 任务行 */
.task {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid var(--color-surface-soft);
}

.task:last-child {
  border-bottom: none;
}

.ck {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 11px;
}

.ck svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.ck--done {
  background: var(--tint-green);
}

.ck--done svg {
  stroke: var(--color-success);
}

.ck--pending {
  background: var(--color-page);
}

.ck--pending svg {
  stroke: #c5c9d3;
}

.tag {
  flex-shrink: 0;
  padding: 4px 10px;
  font-size: 10px;
  font-weight: 700;
  border: none;
  border-radius: 8px;
  cursor: pointer;
}

.tag--ok {
  color: var(--color-success);
  background: var(--tint-green);
}

.tag--do {
  color: #fff;
  background: var(--color-primary);
}

/* 弹窗 */
.sheet {
  padding: 20px 20px calc(20px + env(safe-area-inset-bottom));
}

.sheet-hd {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 14px;
}

.close {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  background: var(--color-surface-soft);
  border: none;
  border-radius: 50%;
  cursor: pointer;
}

.close svg {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: var(--color-ink-2);
  stroke-width: 2;
  stroke-linecap: round;
}

.rec {
  padding: 12px;
  margin-bottom: 8px;
  background: var(--color-surface-soft);
  border-radius: var(--radius-medium);
}
</style>

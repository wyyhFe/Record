<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { showFailToast } from 'vant'

import { fetchBillAnalysisDetail } from '@/api/ai'
import { ApiError } from '@/api/request'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { BillAnalysisCategory, BillAnalysisResult } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'

interface Segment {
  text: string
  type: 'num' | 'key' | 'plain'
}

interface InsightTone {
  box: string
}

const route = useRoute()
const loading = ref(true)
const detail = ref<BillAnalysisResult | null>(null)

const BAR_COLORS = ['#4f46e5', '#10b981', '#f59e0b', '#ef4444', '#8a8f9c']

const TONE: Record<string, InsightTone> = {
  indigo: { box: 'tint-box tint--indigo' },
  red: { box: 'tint-box tint--rose' },
  green: { box: 'tint-box tint--green' }
}

const rangeLabel = computed(() => {
  const d = detail.value
  if (!d?.startDate) return ''
  return d.endDate && d.endDate !== d.startDate ? `${d.startDate} ~ ${d.endDate}` : d.startDate
})

const expenseRows = computed(() => withRatio(detail.value?.expenseCategories ?? []))
const incomeRows = computed(() => withRatio(detail.value?.incomeCategories ?? []))

/** 观察点/风险/建议 分节定义 */
const insightSections = computed(() => {
  const d = detail.value
  if (!d) return []
  const sections: { title: string; icon: string; tone: string; items: string[] }[] = []
  if (d.observations && d.observations.length > 0) {
    sections.push({ title: '观察点', icon: 'spark', tone: 'indigo', items: d.observations })
  }
  if (d.risks && d.risks.length > 0) {
    sections.push({ title: '风险提示', icon: 'shield', tone: 'red', items: d.risks })
  }
  if (d.suggestions && d.suggestions.length > 0) {
    sections.push({ title: '优化建议', icon: 'check', tone: 'green', items: d.suggestions })
  }
  return sections
})

function withRatio(categories: BillAnalysisCategory[]) {
  const total = categories.reduce((sum, item) => sum + item.amount, 0) || 1
  return categories.map((item, index) => ({
    ...item,
    percent: Math.round((item.amount / total) * 100),
    color: BAR_COLORS[index % BAR_COLORS.length]
  }))
}

/** 关键词/金额高亮：把一段文本切成 plain / num / key 片段 */
const HIGHLIGHT_RE =
  /(\d+(?:\.\d+)?%|¥?\s?[\d,]+(?:\.\d+)?(?:元|万)?|建议|风险|注意|警惕|重点|首要|偏高|偏低|超出|超支|节约|优化|增长|下降|上升|减少|增加|结余|盈余)/g

function tokenize(text: string): Segment[] {
  if (!text) return []
  const segments: Segment[] = []
  let last = 0
  let match: RegExpExecArray | null
  HIGHLIGHT_RE.lastIndex = 0
  while ((match = HIGHLIGHT_RE.exec(text)) !== null) {
    if (match.index > last) {
      segments.push({ text: text.slice(last, match.index), type: 'plain' })
    }
    const token = match[0]
    segments.push({ text: token, type: /^[\d¥]/.test(token) ? 'num' : 'key' })
    last = match.index + token.length
  }
  if (last < text.length) {
    segments.push({ text: text.slice(last), type: 'plain' })
  }
  return segments
}

function money(value: number | undefined): string {
  return (value ?? 0).toLocaleString('zh-CN')
}

onMounted(async () => {
  const id = route.params.id as string
  loading.value = true
  try {
    detail.value = await fetchBillAnalysisDetail(id)
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="分析详情" />

    <van-loading v-if="loading" class="py-16" vertical>加载中…</van-loading>
    <EmptyState v-else-if="!detail" emoji="📉" title="详情不存在" />

    <template v-else>
      <!-- 头部：账本 + 区间 + 笔数 + 时间 -->
      <div class="card">
        <div class="flex items-center gap-2">
          <span class="tint-box tint--indigo">
            <LineIcon name="chart" :size="16" />
          </span>
          <div class="min-w-0">
            <p class="truncate text-body font-bold text-ink">
              {{ detail.bookName || '全部账本' }}
            </p>
            <p class="text-meta text-ink-3">{{ rangeLabel }}</p>
          </div>
        </div>
        <div class="mt-3 flex gap-6 border-t border-line pt-3">
          <div>
            <p class="text-meta text-ink-3">账单笔数</p>
            <p class="mt-0.5 text-body font-bold text-ink">{{ detail.entryCount ?? 0 }}</p>
          </div>
          <div>
            <p class="text-meta text-ink-3">分析时间</p>
            <p class="mt-0.5 text-meta text-ink-2">
              {{ formatShortDateTime(detail.createdAt) }}
            </p>
          </div>
        </div>
      </div>

      <!-- 收支概览 -->
      <section class="mt-3">
        <p class="section-title mb-2">收支概览</p>
        <div class="card grid grid-cols-3 gap-2 text-center">
          <div>
            <p class="text-meta text-ink-3">总收入</p>
            <p class="mt-1 text-caption font-bold text-[#10b981]">
              {{ money(detail.totalIncome) }}
            </p>
          </div>
          <div>
            <p class="text-meta text-ink-3">总支出</p>
            <p class="mt-1 text-caption font-bold text-[#ef4444]">
              {{ money(detail.totalExpense) }}
            </p>
          </div>
          <div>
            <p class="text-meta text-ink-3">结余</p>
            <p class="mt-1 text-caption font-bold text-ink">{{ money(detail.balance) }}</p>
          </div>
        </div>
      </section>

      <!-- AI 摘要（关键词高亮） -->
      <section class="mt-3">
        <p class="section-title mb-2">AI 摘要</p>
        <div class="card">
          <p class="text-caption leading-relaxed text-ink-2">
            <template v-for="(seg, i) in tokenize(detail.summary)" :key="i">
              <mark v-if="seg.type === 'num'" class="hl hl--num">{{ seg.text }}</mark>
              <mark v-else-if="seg.type === 'key'" class="hl hl--key">{{ seg.text }}</mark>
              <template v-else>{{ seg.text }}</template>
            </template>
          </p>
        </div>
      </section>

      <!-- 支出结构表格 -->
      <section v-if="expenseRows.length > 0" class="mt-3">
        <p class="section-title mb-2">支出结构</p>
        <div class="card overflow-hidden p-0">
          <table class="cat-table">
            <thead>
              <tr>
                <th>分类</th>
                <th class="th-bar">占比</th>
                <th class="th-right">金额</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in expenseRows" :key="row.name">
                <td class="td-name">{{ row.name }}</td>
                <td>
                  <div class="td-bar">
                    <div class="bar-track">
                      <i
                        class="bar-fill"
                        :style="{ width: `${row.percent}%`, background: row.color }"
                      />
                    </div>
                    <span class="bar-label">{{ row.percent }}%</span>
                  </div>
                </td>
                <td class="td-amount">{{ money(row.amount) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <!-- 收入结构表格 -->
      <section v-if="incomeRows.length > 0" class="mt-3">
        <p class="section-title mb-2">收入结构</p>
        <div class="card overflow-hidden p-0">
          <table class="cat-table">
            <thead>
              <tr>
                <th>分类</th>
                <th class="th-bar">占比</th>
                <th class="th-right">金额</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in incomeRows" :key="row.name">
                <td class="td-name">{{ row.name }}</td>
                <td>
                  <div class="td-bar">
                    <div class="bar-track">
                      <i
                        class="bar-fill"
                        :style="{ width: `${row.percent}%`, background: row.color }"
                      />
                    </div>
                    <span class="bar-label">{{ row.percent }}%</span>
                  </div>
                </td>
                <td class="td-amount">{{ money(row.amount) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <!-- 观察点 / 风险 / 建议（分节 + 高亮） -->
      <section
        v-for="insight in insightSections"
        :key="insight.title"
        class="mt-3"
      >
        <p class="section-title mb-2">{{ insight.title }}</p>
        <div class="card flex flex-col gap-2.5">
          <div v-for="(item, index) in insight.items" :key="index" class="flex gap-2.5">
            <span :class="TONE[insight.tone].box">
              <LineIcon :name="insight.icon" :size="15" />
            </span>
            <p class="text-caption leading-relaxed text-ink-2">
              <template v-for="(seg, si) in tokenize(item)" :key="si">
                <mark v-if="seg.type === 'num'" class="hl hl--num">{{ seg.text }}</mark>
                <mark v-else-if="seg.type === 'key'" class="hl hl--key">{{ seg.text }}</mark>
                <template v-else>{{ seg.text }}</template>
              </template>
            </p>
          </div>
        </div>
      </section>

      <div class="pb-8" />
    </template>
  </div>
</template>

<style scoped>
.hl {
  background: transparent;
  padding: 0;
  color: inherit;
  font-weight: inherit;
}

.hl--num {
  color: var(--color-primary, #4f46e5);
  font-weight: 700;
}

.hl--key {
  color: var(--color-danger, #ef4444);
  font-weight: 700;
}

/* ── 图标底色（tint 变体仅在 home 定义过，这里本地补齐） ── */
.tint--indigo {
  background: var(--tint-indigo);
}

.tint--indigo svg {
  stroke: var(--color-primary);
}

.tint--rose {
  background: var(--tint-rose);
}

.tint--rose svg {
  stroke: var(--color-danger);
}

.tint--green {
  background: var(--tint-green);
}

.tint--green svg {
  stroke: var(--color-success);
}

/* ── 分类表格 ── */
.cat-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}

.cat-table th,
.cat-table td {
  padding: 10px 12px;
  text-align: left;
}

.cat-table thead th {
  color: var(--color-ink-3, #8a8f9c);
  font-weight: 600;
  background: var(--color-surface-soft, #f4f5f8);
}

.cat-table tbody tr + tr td {
  border-top: 1px solid var(--color-line, #eceef3);
}

.th-bar {
  width: 46%;
}

.th-right,
.td-amount {
  text-align: right;
  white-space: nowrap;
}

.td-name {
  color: var(--color-ink, #1a1a22);
  font-weight: 600;
}

.td-bar {
  display: flex;
  align-items: center;
  gap: 6px;
}

.bar-track {
  flex: 1;
  height: 6px;
  overflow: hidden;
  background: var(--color-surface-soft, #f4f5f8);
  border-radius: 999px;
}

.bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
}

.bar-label {
  width: 34px;
  color: var(--color-ink-2, #5a5e6b);
  text-align: right;
  font-size: 11px;
}

.td-amount {
  color: var(--color-ink, #1a1a22);
  font-weight: 700;
}
</style>

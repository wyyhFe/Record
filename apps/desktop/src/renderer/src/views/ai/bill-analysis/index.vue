<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchBillAnalysisHistory, requestBillAnalysis } from '@/api/ai'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { BillAnalysisHistoryItem, BillAnalysisResult } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'
import { ElMessage } from 'element-plus'

const router = useRouter()

const BAR_COLORS = ['#4f46e5', '#10b981', '#f59e0b', '#ef4444', '#8a8f9c']

const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const analyzing = ref(false)
const result = ref<BillAnalysisResult | null>(null)
const history = ref<BillAnalysisHistoryItem[]>([])
const loadingHistory = ref(false)

const monthLabel = computed(() => `${year.value} 年 ${month.value} 月`)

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
    ElMessage(error instanceof ApiError ? error.message : '分析失败')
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
  <div class="page-shell">
    <AppPageHead :title="'AI 账单分析'" sub="选择月份，AI 帮你解读收支结构">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <div class="grid grid-c2 items-start">
      <div class="flex flex-col gap-4">
        <!-- 月份切换 + 分析按钮 -->
        <AppCard>
          <div class="mnav">
            <button class="mnav-btn" type="button" @click="changeMonth(-1)">
              <LineIcon name="chevron-left" :size="16" />
            </button>
            <span class="text-body font-bold text-ink">{{ monthLabel }}</span>
            <button class="mnav-btn" type="button" @click="changeMonth(1)">
              <LineIcon name="chevron-right" :size="16" />
            </button>
          </div>
          <el-button type="primary" class="mt-3" style="width: 100%" :disabled="analyzing" @click="onAnalyze">
            <LineIcon name="spark" :size="16" />
            {{ analyzing ? 'AI 分析中…' : '开始分析' }}
          </el-button>
        </AppCard>

        <!-- 分析结果 -->
        <template v-if="result">
          <AppCard variant="hero" class="relative overflow-hidden">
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
          </AppCard>

          <AppCard>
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
          </AppCard>

          <div class="flex gap-2.5 rounded-large border border-[#dde1f5] bg-[#fbfbff] p-4">
            <AppTintBox tone="indigo"><LineIcon name="spark" :size="16" /></AppTintBox>
            <p class="text-caption leading-relaxed text-ink-2">
              {{ result.suggestions?.join(' ') || result.summary }}
            </p>
          </div>
        </template>
      </div>

      <!-- 历史分析 -->
      <AppCard>
        <p class="text-body font-bold text-ink">历史分析</p>
        <AppEmpty v-if="loadingHistory" text="加载中…" icon="⏳" />
        <AppEmpty v-else-if="history.length === 0" text="还没有分析记录" icon="📊" />
        <div v-else class="mt-2 flex flex-col gap-2">
          <AppCard v-for="item in history" :key="item.id" padding="sm">
            <div class="flex items-center gap-2">
              <LineIcon name="clock" :size="13" />
              <span class="text-meta text-ink-3">{{ formatShortDateTime(item.createdAt) }}</span>
            </div>
            <p class="ellipsis-2 mt-1.5 text-caption leading-relaxed text-ink-2">{{ item.summary }}</p>
          </AppCard>
        </div>
      </AppCard>
    </div>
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
</style>

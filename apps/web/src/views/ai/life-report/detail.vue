<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { showFailToast } from 'vant'

import { fetchLifeReportDetail } from '@/api/ai'
import { ApiError } from '@/api/request'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import type { LifeReportResult } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'

const route = useRoute()
const loading = ref(true)
const failed = ref(false)
const report = ref<LifeReportResult | null>(null)

const reportId = String(route.params.id ?? '')

async function load(): Promise<void> {
  if (!reportId) {
    failed.value = true
    loading.value = false
    return
  }
  loading.value = true
  failed.value = false
  try {
    report.value = await fetchLifeReportDetail(reportId)
  } catch (error) {
    failed.value = true
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar title="生活回顾" />

    <div v-if="loading" class="py-16 text-center text-caption text-ink-3">加载中…</div>

    <EmptyState
      v-else-if="failed || !report"
      type="error"
      emoji="📖"
      title="报告加载失败"
      description="可能已被删除或网络异常"
      @action="load"
    />

    <template v-else>
      <header class="px-4 pt-4">
        <h1 class="text-display font-bold text-ink">{{ report.title }}</h1>
        <p class="mt-1 text-meta text-ink-3">
          {{ report.startDate }} ~ {{ report.endDate }}
          <span v-if="report.createdAt"> · {{ formatShortDateTime(report.createdAt) }}</span>
        </p>
      </header>

      <section class="mx-4 mt-4 rounded-large border border-line bg-surface p-4">
        <p class="text-body leading-relaxed text-ink">{{ report.summary }}</p>
      </section>

      <section class="mx-4 mt-4 grid grid-cols-3 gap-3 text-center">
        <div class="stat-box">
          <p class="text-title font-extrabold text-primary">{{ report.diaryCount ?? 0 }}</p>
          <p class="mt-0.5 text-meta text-ink-3">篇日记</p>
        </div>
        <div class="stat-box">
          <p class="text-title font-extrabold text-success">{{ report.checkinCount ?? 0 }}</p>
          <p class="mt-0.5 text-meta text-ink-3">个打卡</p>
        </div>
        <div class="stat-box">
          <p class="text-title font-extrabold text-warning">{{ report.memorialCount ?? 0 }}</p>
          <p class="mt-0.5 text-meta text-ink-3">个纪念日</p>
        </div>
      </section>

      <section v-if="report.highlights?.length" class="mx-4 mt-6">
        <h2 class="text-section font-semibold text-ink">这段时间的片段</h2>
        <ul class="mt-2 space-y-2">
          <li v-for="(item, index) in report.highlights" :key="index" class="highlight-item">
            {{ item }}
          </li>
        </ul>
      </section>

      <section v-if="report.moodTrend" class="mx-4 mt-6">
        <h2 class="text-section font-semibold text-ink">心情</h2>
        <p class="mt-2 text-body leading-relaxed text-ink-2">{{ report.moodTrend }}</p>
      </section>

      <section v-if="report.checkinInsight" class="mx-4 mt-6">
        <h2 class="text-section font-semibold text-ink">打卡</h2>
        <p class="mt-2 text-body leading-relaxed text-ink-2">{{ report.checkinInsight }}</p>
      </section>

      <section v-if="report.spendingInsight" class="mx-4 mt-6">
        <h2 class="text-section font-semibold text-ink">花钱</h2>
        <p class="mt-2 text-body leading-relaxed text-ink-2">{{ report.spendingInsight }}</p>
      </section>

      <section v-if="report.nextAdvice" class="mx-4 mt-6 rounded-large bg-surface-soft p-4">
        <h2 class="text-section font-semibold text-ink">接下来</h2>
        <p class="mt-2 text-body leading-relaxed text-ink-2">{{ report.nextAdvice }}</p>
      </section>

      <p v-if="report.model" class="mt-8 px-4 text-center text-meta text-ink-3">
        由 {{ report.model }} 生成
      </p>
    </template>
  </div>
</template>

<style scoped>
.stat-box {
  padding: 14px 0;
  border: 1px solid var(--color-line);
  border-radius: 14px;
  background: var(--color-surface);
}

.highlight-item {
  padding: 10px 14px;
  border-left: 3px solid var(--tint-indigo);
  border-radius: 0 10px 10px 0;
  background: var(--color-surface);
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-ink-2);
}
</style>

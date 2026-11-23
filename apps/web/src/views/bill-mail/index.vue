<script setup lang="ts">
/**
 * 账单邮箱主页：QQ 邮箱监听配置 + 小米钱包账单邮件导入记录。
 * 流程：后端轮询邮箱抓 zip → 这里展示记录 → 用户填解压码导入账本。
 */
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import {
  checkBillMailNow,
  dismissBillMailRecord,
  fetchBillMailConfig,
  fetchBillMailRecords,
  type BillMailConfig,
  type BillMailImportResult,
  type BillMailRecord,
  type BillMailRecordStatus
} from '@/api/billMail'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import FilterTabs from '@/components/ui/FilterTabs.vue'
import { confirmAction } from '@/utils/dialog'
import { formatShortDateTime } from '@/utils/format'
import ConfigForm from './components/ConfigForm.vue'
import ImportForm from './components/ImportForm.vue'

const PAGE_SIZE = 10

type StatusFilter = 'ALL' | BillMailRecordStatus

/** 状态 → van-tag 类型 / 文案 */
const STATUS_META: Record<BillMailRecordStatus, { label: string; tag: 'warning' | 'success' | 'danger' | 'default' }> = {
  PENDING_CODE: { label: '待填码', tag: 'warning' },
  IMPORTED: { label: '已导入', tag: 'success' },
  FAILED: { label: '导入失败', tag: 'danger' },
  DISMISSED: { label: '已忽略', tag: 'default' }
}

const FILTER_OPTIONS: { label: string; value: StatusFilter }[] = [
  { label: '全部', value: 'ALL' },
  { label: '待填码', value: 'PENDING_CODE' },
  { label: '已导入', value: 'IMPORTED' },
  { label: '导入失败', value: 'FAILED' },
  { label: '已忽略', value: 'DISMISSED' }
]

const config = ref<BillMailConfig | null>(null)
const configLoading = ref(false)
const records = ref<BillMailRecord[]>([])
const recordsLoading = ref(false)
const activeFilter = ref<StatusFilter>('ALL')
const page = ref(1)
const total = ref(0)
const checking = ref(false)

const showConfigForm = ref(false)
const showImportForm = ref(false)
const importTarget = ref<BillMailRecord | null>(null)

const hasMore = computed(() => records.value.length < total.value)
const canLoadMore = computed(() => hasMore.value && !recordsLoading.value)

async function loadConfig(): Promise<void> {
  configLoading.value = true
  try {
    config.value = await fetchBillMailConfig()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载配置失败')
  } finally {
    configLoading.value = false
  }
}

async function loadRecords(reset = true): Promise<void> {
  if (reset) {
    page.value = 1
    recordsLoading.value = true
  }
  try {
    const data = await fetchBillMailRecords({
      current: page.value,
      size: PAGE_SIZE,
      status: activeFilter.value === 'ALL' ? undefined : activeFilter.value
    })
    records.value = reset ? (data.list ?? []) : [...records.value, ...(data.list ?? [])]
    total.value = data.total
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载记录失败')
  } finally {
    recordsLoading.value = false
  }
}

function changeFilter(): void {
  void loadRecords(true)
}

function loadMore(): void {
  if (!canLoadMore.value) {
    return
  }
  page.value += 1
  void loadRecords(false)
}

function onConfigSaved(): void {
  void loadConfig()
}

async function onCheckNow(): Promise<void> {
  checking.value = true
  try {
    const created = await checkBillMailNow()
    showSuccessToast(created > 0 ? `发现 ${created} 封新账单邮件` : '没有新邮件')
    await loadRecords(true)
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '检查失败')
  } finally {
    checking.value = false
  }
}

function openImport(record: BillMailRecord): void {
  importTarget.value = record
  showImportForm.value = true
}

async function onImported(result: BillMailImportResult): Promise<void> {
  const summary = result.skippedRows > 0
    ? `导入 ${result.importedCount} 笔，跳过 ${result.skippedRows} 行`
    : `导入 ${result.importedCount} 笔到「${result.bookName}」`
  showSuccessToast(summary)
  await loadRecords(true)
}

async function onDismiss(record: BillMailRecord): Promise<void> {
  const ok = await confirmAction({
    title: '忽略邮件',
    message: '忽略后这条记录不再出现在待填码列表，确定吗？',
    confirmText: '忽略'
  })
  if (!ok) {
    return
  }
  try {
    await dismissBillMailRecord(record.id)
    showSuccessToast('已忽略')
    await loadRecords(true)
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '操作失败')
  }
}

function canImport(record: BillMailRecord): boolean {
  return record.zipAvailable
    && (record.status === 'PENDING_CODE' || record.status === 'FAILED')
}

onMounted(() => {
  void loadConfig()
  void loadRecords(true)
})
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar title="账单邮箱" />

    <!-- 邮箱监听配置卡 -->
    <section class="card mt-3">
      <div v-if="configLoading" class="py-6 text-center text-caption text-ink-3">加载中…</div>
      <template v-else-if="config">
        <div class="flex items-center gap-3">
          <span class="tint-box tint-box--lg tint--indigo">📮</span>
          <div class="min-w-0 flex-1">
            <p class="truncate text-body font-bold text-ink">{{ config.email }}</p>
            <p class="mt-0.5 text-meta text-ink-3">
              {{ config.enabled ? '监听中 · 每 5 分钟检查一次' : '监听已暂停' }}
              <template v-if="config.lastCheckAt"> · 上次检查 {{ formatShortDateTime(config.lastCheckAt) }}</template>
            </p>
          </div>
          <AppButton variant="outline" size="small" @click="showConfigForm = true">编辑</AppButton>
        </div>
        <p v-if="config.lastError" class="mt-2 text-meta text-danger">最近错误：{{ config.lastError }}</p>
        <div class="mt-3">
          <AppButton variant="soft" size="medium" block :loading="checking" @click="onCheckNow">
            立即检查邮箱
          </AppButton>
        </div>
      </template>
      <template v-else>
        <p class="text-body font-bold text-ink">还没有绑定邮箱</p>
        <p class="mt-1 text-caption text-ink-3">
          绑定 QQ 邮箱后，小米钱包发来的账单邮件（zip 附件）会自动抓到这里，填解压码即可导入记账。
        </p>
        <div class="mt-3">
          <AppButton variant="main" size="medium" block @click="showConfigForm = true">绑定 QQ 邮箱</AppButton>
        </div>
      </template>
    </section>

    <!-- 导入记录 -->
    <section class="mt-5">
      <p class="section-title mb-2">导入记录</p>
      <FilterTabs v-model="activeFilter" class="mb-3" :options="FILTER_OPTIONS" @update:model-value="changeFilter" />

      <EmptyState
        v-if="!recordsLoading && records.length === 0"
        emoji="📬"
        title="暂无账单邮件"
        description="小米钱包发送的账单邮件会出现在这里"
      />

      <div v-else class="flex flex-col gap-3">
        <article v-for="record in records" :key="record.id" class="card">
          <div class="flex items-start justify-between gap-2">
            <div class="min-w-0 flex-1">
              <p class="truncate text-body font-medium text-ink">
                {{ record.attachmentName || record.subject || '账单邮件' }}
              </p>
              <p class="mt-1 text-meta text-ink-3">
                <template v-if="record.periodStart">{{ record.periodStart }} ~ {{ record.periodEnd }} · </template>
                收于 {{ formatShortDateTime(record.receivedAt) }}
              </p>
              <p v-if="record.status === 'IMPORTED'" class="mt-1 text-meta text-success">
                已导入 {{ record.importedCount }} 笔
              </p>
              <p v-else-if="record.status === 'FAILED'" class="mt-1 break-all text-meta text-danger">
                {{ record.errorMessage || '导入失败' }}
              </p>
              <p v-else-if="!record.zipAvailable" class="mt-1 text-meta text-ink-4">
                zip 附件已过期清理，等待新邮件
              </p>
            </div>
            <van-tag :type="STATUS_META[record.status].tag" class="shrink-0">
              {{ STATUS_META[record.status].label }}
            </van-tag>
          </div>
          <div v-if="canImport(record) || record.status === 'PENDING_CODE'" class="mt-3 flex justify-end gap-2">
            <AppButton variant="ghost" size="small" @click="onDismiss(record)">忽略</AppButton>
            <AppButton
              v-if="canImport(record)"
              variant="main"
              size="small"
              @click="openImport(record)"
            >
              填码导入
            </AppButton>
          </div>
        </article>

        <button
          v-if="hasMore"
          type="button"
          class="mb-2 w-full rounded-large border border-line bg-surface py-3 text-caption font-semibold text-primary"
          :disabled="recordsLoading"
          @click="loadMore"
        >
          {{ recordsLoading ? '加载中…' : '加载更多' }}
        </button>
      </div>
    </section>

    <ConfigForm v-model:show="showConfigForm" :config="config" @saved="onConfigSaved" />
    <ImportForm v-model:show="showImportForm" :record="importTarget" @imported="onImported" />
  </div>
</template>

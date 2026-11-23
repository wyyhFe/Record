<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import {
  fetchRecycleBinList,
  forceDeleteRecycleBinItem,
  restoreRecycleBinItem
} from '@/api/recycle'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { RESOURCE_TYPE_LABELS } from '@/constants/enums'
import type { RecycleBinItem } from '@/types/domain'
import { confirmAction } from '@/utils/dialog'
import { formatShortDateTime } from '@/utils/format'

const items = ref<RecycleBinItem[]>([])
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    items.value = await fetchRecycleBinList()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onRestore(item: RecycleBinItem): Promise<void> {
  try {
    await restoreRecycleBinItem(item.id, item.resourceId)
    showSuccessToast('已恢复')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '恢复失败')
  }
}

async function onForceDelete(item: RecycleBinItem): Promise<void> {
  const ok = await confirmAction({
    title: '彻底删除',
    message: '删除后不可恢复，确定删除？',
    confirmText: '删除',
    danger: true
  })
  if (!ok) {
    return
  }
  try {
    await forceDeleteRecycleBinItem(item.id, item.resourceId)
    showSuccessToast('已删除')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="回收站" />

    <div v-if="loading && items.length === 0" class="py-16 text-center text-caption text-ink-3">
      加载中…
    </div>

    <EmptyState
      v-else-if="items.length === 0"
      emoji="🗑️"
      title="回收站是空的"
      description="日记和记账流水删除后会在这里保留一段时间"
    />

    <div v-else class="mt-3 flex flex-col gap-3 pb-8">
      <article v-for="item in items" :key="item.id" class="card">
        <div class="flex items-start justify-between gap-3">
          <div class="min-w-0">
            <p class="truncate text-body text-ink">
              {{ item.title || RESOURCE_TYPE_LABELS[item.resourceType] }}
            </p>
            <p class="mt-1 text-meta text-ink-3">
              {{ RESOURCE_TYPE_LABELS[item.resourceType] }} · 删除于
              {{ formatShortDateTime(item.deletedAt) }}
            </p>
            <p v-if="item.subtitle" class="ellipsis-2 mt-1 text-caption text-ink-2">
              {{ item.subtitle }}
            </p>
          </div>
          <span class="chip shrink-0">{{ RESOURCE_TYPE_LABELS[item.resourceType] }}</span>
        </div>
        <div class="mt-3 flex justify-end gap-2">
          <AppButton variant="outline" size="small" @click="onRestore(item)">恢复</AppButton>
          <AppButton variant="ghost" size="small" @click="onForceDelete(item)">彻底删除</AppButton>
        </div>
      </article>
    </div>
  </div>
</template>

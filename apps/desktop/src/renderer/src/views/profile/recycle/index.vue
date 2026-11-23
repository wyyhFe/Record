<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import {
  fetchRecycleBinList,
  forceDeleteRecycleBinItem,
  restoreRecycleBinItem
} from '@/api/recycle'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import { RESOURCE_TYPE_LABELS } from '@/constants/enums'
import type { RecycleBinItem } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'
import { confirmAction } from '@/utils/dialog'
import { ElMessage } from 'element-plus'

const router = useRouter()

const items = ref<RecycleBinItem[]>([])
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    items.value = await fetchRecycleBinList()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onRestore(item: RecycleBinItem): Promise<void> {
  try {
    await restoreRecycleBinItem(item.id, item.resourceId)
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '恢复失败')
  }
}

async function onForceDelete(item: RecycleBinItem): Promise<void> {
  if (!(await confirmAction({ title: '彻底删除', message: '删除后不可恢复，确定删除？', danger: true }))) {
    return
  }
  try {
    await forceDeleteRecycleBinItem(item.id, item.resourceId)
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '删除失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'回收站'" sub="日记和记账流水删除后会在这里保留一段时间">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <AppEmpty v-if="loading && items.length === 0" text="加载中…" icon="⏳" />
    <AppEmpty v-else-if="items.length === 0" text="回收站是空的" icon="🗑️" />

    <div v-else class="grid grid-c2 gap-3">
      <AppCard v-for="item in items" :key="item.id">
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
          <el-tag type="primary" effect="light" size="small">{{ RESOURCE_TYPE_LABELS[item.resourceType] }}</el-tag>
        </div>
        <div class="mt-3 flex justify-end gap-2">
          <el-button type="primary" plain @click="onRestore(item)">恢复</el-button>
          <el-button plain class="text-danger" @click="onForceDelete(item)">彻底删除</el-button>
        </div>
      </AppCard>
    </div>
  </div>
</template>

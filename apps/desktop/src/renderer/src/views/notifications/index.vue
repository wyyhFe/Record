<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import {
  fetchNotifications,
  markAllNotificationsRead,
  markNotificationRead
} from '@/api/notification'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { NotificationBusiness } from '@/constants/enums'
import type { NotificationItem } from '@/types/api'
import { formatShortDateTime } from '@/utils/format'
import { ElMessage } from 'element-plus'

const router = useRouter()

const BUSINESS_LABELS: Record<number, string> = {
  [NotificationBusiness.DIARY_DAILY]: '日记提醒',
  [NotificationBusiness.LEDGER_DAILY]: '记账提醒',
  [NotificationBusiness.LEDGER_MONTHLY]: '月度账单',
  [NotificationBusiness.MEMORIAL_DAY]: '纪念日'
}

const BUSINESS_ICONS: Record<number, string> = {
  [NotificationBusiness.DIARY_DAILY]: 'book',
  [NotificationBusiness.LEDGER_DAILY]: 'card',
  [NotificationBusiness.LEDGER_MONTHLY]: 'chart',
  [NotificationBusiness.MEMORIAL_DAY]: 'heart'
}

const BUSINESS_TONES: Record<number, string> = {
  [NotificationBusiness.DIARY_DAILY]: 'indigo',
  [NotificationBusiness.LEDGER_DAILY]: 'green',
  [NotificationBusiness.LEDGER_MONTHLY]: 'amber',
  [NotificationBusiness.MEMORIAL_DAY]: 'rose'
}

const items = ref<NotificationItem[]>([])
const loading = ref(false)

const unreadCount = computed(() => items.value.filter((item) => !item.readFlag).length)

async function load(): Promise<void> {
  loading.value = true
  try {
    items.value = await fetchNotifications({ limit: 50 })
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onRead(item: NotificationItem): Promise<void> {
  if (item.readFlag) {
    return
  }
  try {
    await markNotificationRead(item.id)
    item.readFlag = true
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '操作失败')
  }
}

async function onReadAll(): Promise<void> {
  try {
    await markAllNotificationsRead()
    items.value.forEach((item) => {
      item.readFlag = true
    })
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '操作失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'消息通知'" sub="日记 / 记账 / 纪念日提醒会出现在这里">
      <el-button plain @click="router.back()">返回</el-button>
      <el-button type="primary" plain :disabled="unreadCount === 0" @click="onReadAll">全部已读</el-button>
    </AppPageHead>

    <AppEmpty v-if="loading && items.length === 0" text="加载中…" icon="⏳" />
    <AppEmpty v-else-if="items.length === 0" text="没有消息，提醒会出现在这里" icon="🔔" />

    <div v-else class="flex max-w-2xl flex-col gap-3">
      <AppCard
        v-for="item in items"
        :key="item.id"
        :class="{ 'opacity-60': item.readFlag }"
        @click="onRead(item)"
      >
        <div class="flex items-center gap-3">
          <AppTintBox :tone="(BUSINESS_TONES[item.businessType] ?? 'indigo') as 'indigo' | 'green' | 'amber' | 'rose'" :size="40">
            <LineIcon :name="BUSINESS_ICONS[item.businessType] ?? 'bell'" :size="20" />
          </AppTintBox>
          <div class="min-w-0 flex-1">
            <div class="flex items-center gap-2">
              <p class="truncate text-body font-bold text-ink">{{ item.title }}</p>
              <span v-if="!item.readFlag" class="unread-dot" aria-label="未读" />
            </div>
            <p class="mt-0.5 text-meta text-ink-3">
              {{ BUSINESS_LABELS[item.businessType] ?? '提醒' }} ·
              {{ formatShortDateTime(item.createdAt) }}
            </p>
          </div>
          <LineIcon name="chevron-right" :size="16" />
        </div>
        <p class="mt-2 text-caption leading-relaxed text-ink-2">{{ item.content }}</p>
      </AppCard>
    </div>
  </div>
</template>

<style scoped>
.unread-dot {
  width: 7px;
  height: 7px;
  flex-shrink: 0;
  background: var(--color-danger);
  border-radius: 50%;
}
</style>

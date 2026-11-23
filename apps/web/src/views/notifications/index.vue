<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import {
  fetchNotifications,
  markAllNotificationsRead,
  markNotificationRead
} from '@/api/notification'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import SkeletonList from '@/components/ui/SkeletonList.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { NotificationBusiness } from '@/constants/enums'
import type { NotificationItem } from '@/types/api'
import { formatShortDateTime } from '@/utils/format'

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
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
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
    showFailToast(error instanceof ApiError ? error.message : '操作失败')
  }
}

async function onReadAll(): Promise<void> {
  try {
    await markAllNotificationsRead()
    items.value.forEach((item) => {
      item.readFlag = true
    })
    showSuccessToast('全部已读')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '操作失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="消息通知">
      <template #right>
        <AppButton size="small" variant="soft" :disabled="unreadCount === 0" @click="onReadAll">
          全部已读
        </AppButton>
      </template>
    </AppNavbar>

    <SkeletonList v-if="loading && items.length === 0" variant="row" :value="false" />

    <EmptyState v-else-if="items.length === 0" emoji="🔔" title="没有消息" description="提醒会出现在这里" />

    <div v-else class="mt-3 flex flex-col gap-3 pb-8">
      <article
        v-for="item in items"
        :key="item.id"
        class="card card--hover"
        :class="{ 'opacity-60': item.readFlag }"
        @click="onRead(item)"
      >
        <div class="flex items-center gap-3">
          <span class="tint-box tint-box--lg" :class="`tint--${BUSINESS_TONES[item.businessType] ?? 'indigo'}`">
            <LineIcon :name="BUSINESS_ICONS[item.businessType] ?? 'bell'" :size="20" />
          </span>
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
      </article>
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

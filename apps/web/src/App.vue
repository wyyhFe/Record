<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'

import { fetchReminderSettings } from '@/api/reminder'
import AiFab from '@/components/ui/AiFab.vue'
import AppTabbar from '@/components/ui/AppTabbar.vue'
import GlobalLoadingBar from '@/components/ui/GlobalLoadingBar.vue'
import LedgerEntrySheet from '@/components/ledger/LedgerEntrySheet.vue'
import { useLedgerSheet } from '@/composables/useLedgerSheet'
import { isLocalNotificationSupported, scheduleLocalReminders } from '@/platform'
import type { LocalReminderPlan } from '@/platform'
import type { ReminderSetting } from '@/types/domain'
import { tokenStorage } from '@/utils/token-storage'

const route = useRoute()
const { show, entryId, notifySaved } = useLedgerSheet()

/** 仅 tabBar 四页展示底部导航（路由 meta.tabbar 标记） */
const showTabbar = computed(() => route.meta.tabbar === true)

/** 四类提醒的固定时点（与后端 ReminderScheduler 一致） */
const REMINDER_PLANS: Array<{ id: number; key: keyof ReminderSetting; title: string; body: string; time: string }> = [
  { id: 1, key: 'diaryReminderEnabled', title: '写日记啦', body: '今天还没写日记，记录一下生活吧', time: '22:00' },
  { id: 2, key: 'ledgerDailyReminderEnabled', title: '记一笔', body: '今天还没记账，花销别忘了', time: '20:30' },
  { id: 3, key: 'ledgerMonthlyReminderEnabled', title: '月度账单', body: '本月账单已生成，来看看这个月的花销', time: '21:00' },
  { id: 4, key: 'memorialReminderEnabled', title: '纪念日提醒', body: '今天有重要的日子', time: '08:05' }
]

/**
 * App 启动时按提醒设置排本地通知（仅原生环境）。
 * 失败静默：排期是增强能力，不影响 App 启动。
 */
async function syncLocalReminders(): Promise<void> {
  if (!isLocalNotificationSupported() || !tokenStorage.getAccessToken()) {
    return
  }
  try {
    const settings = await fetchReminderSettings()
    const plans: LocalReminderPlan[] = REMINDER_PLANS
      .filter((plan) => settings[plan.key])
      .map((plan) => ({ id: plan.id, title: plan.title, body: plan.body, time: plan.time }))
    await scheduleLocalReminders(plans)
  } catch {
    // 未登录/接口失败都忽略
  }
}

onMounted(syncLocalReminders)
</script>

<template>
  <RouterView />
  <AppTabbar v-if="showTabbar" />
  <AiFab />
  <GlobalLoadingBar />

  <!-- 全局「记一笔」底部弹窗（首页快捷入口 / tabbar 中间键 / 记账页 复用） -->
  <LedgerEntrySheet v-model:show="show" :entry-id="entryId" @saved="notifySaved()" />
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import { fetchReminderSettings, saveReminderSettings } from '@/api/reminder'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import GroupCard from '@/components/ui/GroupCard.vue'
import type { ReminderSetting } from '@/types/domain'

const settings = reactive<ReminderSetting>({
  diaryReminderEnabled: true,
  ledgerDailyReminderEnabled: true,
  ledgerMonthlyReminderEnabled: true,
  memorialReminderEnabled: true
})
const loading = ref(false)
const saving = ref(false)

const items = [
  { key: 'diaryReminderEnabled', label: '每日日记提醒', desc: '每晚 22:00，当天没写日记时提醒' },
  { key: 'ledgerDailyReminderEnabled', label: '每日记账提醒', desc: '每晚 20:30，当天没记账时提醒' },
  { key: 'ledgerMonthlyReminderEnabled', label: '月度账单提醒', desc: '每月末 21:00，按账本生成月报' },
  { key: 'memorialReminderEnabled', label: '纪念日提醒', desc: '当天 08:05 提醒重要日子' }
] as const

async function load(): Promise<void> {
  loading.value = true
  try {
    const data = await fetchReminderSettings()
    Object.assign(settings, data)
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onSave(): Promise<void> {
  saving.value = true
  try {
    await saveReminderSettings({ ...settings })
    showSuccessToast('已保存')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar title="提醒设置" />

    <div v-if="loading" class="py-16 text-center text-caption text-ink-3">加载中…</div>

    <template v-else>
      <GroupCard title="提醒开关" class="mt-3">
        <div
          v-for="item in items"
          :key="item.key"
          class="switch-row"
          :class="{ 'switch-row--last': item === items[items.length - 1] }"
        >
          <div class="min-w-0 flex-1">
            <p class="text-section font-semibold text-ink">{{ item.label }}</p>
            <p class="mt-0.5 text-meta text-ink-3">{{ item.desc }}</p>
          </div>
          <van-switch v-model="settings[item.key]" size="22px" />
        </div>
      </GroupCard>

      <p class="mt-4 px-2 text-meta text-ink-3">
        提醒以站内信形式发送，可在"消息通知"中查看。
      </p>

      <div class="mt-8">
        <AppButton block :loading="saving" @click="onSave">保存设置</AppButton>
      </div>
    </template>
  </div>
</template>

<style scoped>
.switch-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--color-line);
}

.switch-row--last {
  border-bottom: none;
}
</style>

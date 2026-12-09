<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import {
  fetchNotifySetting,
  fetchReminderSettings,
  saveNotifySetting,
  saveReminderSettings,
  testNotifySetting
} from '@/api/reminder'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import GroupCard from '@/components/ui/GroupCard.vue'
import { WEBHOOK_TYPE_OPTIONS, WebhookType } from '@/constants/enums'
import type { NotifySetting, ReminderSetting } from '@/types/domain'

const settings = reactive<ReminderSetting>({
  diaryReminderEnabled: true,
  ledgerDailyReminderEnabled: true,
  ledgerMonthlyReminderEnabled: true,
  memorialReminderEnabled: true
})

const notify = reactive<NotifySetting>({
  webhookType: WebhookType.OFF,
  webhookUrl: '',
  enabled: false
})

const loading = ref(false)
const saving = ref(false)
const testing = ref(false)

const items = [
  { key: 'diaryReminderEnabled', label: '每日日记提醒', desc: '每晚 22:00，当天没写日记时提醒' },
  { key: 'ledgerDailyReminderEnabled', label: '每日记账提醒', desc: '每晚 20:30，当天没记账时提醒' },
  { key: 'ledgerMonthlyReminderEnabled', label: '月度账单提醒', desc: '每月末 21:00，按账本生成月报' },
  { key: 'memorialReminderEnabled', label: '纪念日提醒', desc: '当天 08:05 提醒重要日子' }
] as const

const webhookTypeLabel = computed(
  () => WEBHOOK_TYPE_OPTIONS.find((option) => option.value === notify.webhookType)?.label ?? '关闭'
)

async function load(): Promise<void> {
  loading.value = true
  try {
    const [reminderData, notifyData] = await Promise.all([fetchReminderSettings(), fetchNotifySetting()])
    Object.assign(settings, reminderData)
    Object.assign(notify, notifyData)
    notify.webhookUrl = notifyData.webhookUrl ?? ''
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onSave(): Promise<void> {
  saving.value = true
  try {
    await Promise.all([
      saveReminderSettings({ ...settings }),
      saveNotifySetting({
        webhookType: notify.webhookType,
        webhookUrl: notify.webhookUrl?.trim() || null,
        enabled: notify.enabled
      })
    ])
    showSuccessToast('已保存')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

/** 测试发送：先保存当前配置，再调发送接口，避免测试的是旧地址 */
async function onTest(): Promise<void> {
  testing.value = true
  try {
    await saveNotifySetting({
      webhookType: notify.webhookType,
      webhookUrl: notify.webhookUrl?.trim() || null,
      enabled: notify.enabled
    })
    await testNotifySetting()
    showSuccessToast('测试消息已发送，请查看 IM')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '发送失败')
  } finally {
    testing.value = false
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

      <GroupCard title="提醒方式（IM 机器人）" class="mt-6">
        <div class="switch-row">
          <div class="min-w-0 flex-1">
            <p class="text-section font-semibold text-ink">推送通道</p>
            <p class="mt-0.5 text-meta text-ink-3">站内信之外，额外推送到 IM 机器人</p>
          </div>
          <van-switch v-model="notify.enabled" size="22px" />
        </div>

        <div class="switch-row">
          <div class="min-w-0 flex-1">
            <p class="text-section font-semibold text-ink">机器人类型</p>
          </div>
          <span class="text-body text-ink-2">{{ webhookTypeLabel }} ›</span>
        </div>

        <div class="type-row">
          <button
            v-for="option in WEBHOOK_TYPE_OPTIONS.filter((item) => item.value !== WebhookType.OFF)"
            :key="option.value"
            type="button"
            class="type-chip"
            :class="{ 'type-chip--active': notify.webhookType === option.value }"
            @click="notify.webhookType = option.value"
          >
            {{ option.label }}
          </button>
        </div>

        <div class="switch-row switch-row--last">
          <div class="min-w-0 flex-1">
            <p class="text-section font-semibold text-ink">Webhook 地址</p>
            <p class="mt-0.5 text-meta text-ink-3">机器人设置里复制的完整 URL（含 token）</p>
          </div>
        </div>
        <div class="px-4 pb-3">
          <input
            v-model="notify.webhookUrl"
            type="url"
            inputmode="url"
            class="webhook-input"
            placeholder="https://open.feishu.cn/open-apis/bot/v2/hook/..."
          />
        </div>
      </GroupCard>

      <div class="mt-4 flex gap-3">
        <AppButton variant="soft" block :loading="testing" @click="onTest">发送测试</AppButton>
      </div>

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

.type-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 0 16px 14px;
}

.type-chip {
  padding: 6px 14px;
  border: 1px solid var(--color-line);
  border-radius: 999px;
  background: var(--color-surface);
  font-size: 13px;
  color: var(--color-ink-2);
}

.type-chip--active {
  border-color: var(--tint-indigo);
  background: color-mix(in srgb, var(--tint-indigo) 12%, transparent);
  color: var(--tint-indigo);
  font-weight: 600;
}

.webhook-input {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--color-line);
  border-radius: 10px;
  background: var(--color-surface);
  font-size: 13px;
  color: var(--color-ink);
}

.webhook-input::placeholder {
  color: var(--color-ink-3);
}
</style>

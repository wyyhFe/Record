<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchReminderSettings, saveReminderSettings } from '@/api/reminder'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import type { ReminderSetting } from '@/types/domain'
import { ElMessage } from 'element-plus'

const router = useRouter()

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
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onSave(): Promise<void> {
  saving.value = true
  try {
    await saveReminderSettings({ ...settings })
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'提醒设置'" sub="管理每日提醒与纪念日提醒">
      <el-button plain @click="router.back()">返回</el-button>
      <el-button type="primary" :disabled="saving" @click="onSave">{{ saving ? '保存中…' : '保存设置' }}</el-button>
    </AppPageHead>

    <AppEmpty v-if="loading" text="加载中…" icon="⏳" />

    <template v-else>
      <AppCard>
        <h3 class="mb-1 text-headline font-bold text-ink">提醒开关</h3>
        <div v-for="item in items" :key="item.key" class="switch-row">
          <div class="min-w-0">
            <p class="text-body font-semibold text-ink">{{ item.label }}</p>
            <p class="mt-0.5 text-meta text-ink-3">{{ item.desc }}</p>
          </div>
          <el-switch v-model="settings[item.key]" />
        </div>
      </AppCard>

      <p class="mt-4 px-2 text-meta text-ink-3">
        提醒以站内信形式发送，可在"消息通知"中查看。
      </p>
    </template>
  </div>
</template>

<style scoped>
.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 2px;
  border-bottom: 1px solid #f4f5f8;
}

.switch-row:last-child {
  border-bottom: none;
}
</style>

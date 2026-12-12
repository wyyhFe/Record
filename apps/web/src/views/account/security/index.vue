<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'

import { changePassword, fetchDevices, fetchMe } from '@/api/auth'
import { fetchReminderSettings, saveReminderSettings } from '@/api/reminder'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import GroupCard from '@/components/ui/GroupCard.vue'
import SettingRow from '@/components/ui/SettingRow.vue'
import { OAUTH_PROVIDERS } from '@/constants/enums'
import { useAuthStore } from '@/stores/auth'
import type { ReminderSetting } from '@/types/domain'
import { PASSWORD_PATTERN, PASSWORD_MESSAGE } from '@/utils/validate'

const router = useRouter()
const authStore = useAuthStore()

const oldPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const submitting = ref(false)

/** 提醒开关：并入「设置」页，不再单独占一个入口 */
const reminders = reactive<ReminderSetting>({
  diaryReminderEnabled: true,
  memorialReminderEnabled: true
})
const reminderSaving = ref(false)

/** 真实档案与设备数据（/auth/me + /auth/devices） */
const phone = ref<string | null>(null)
const identities = ref<string[]>([])
const deviceCount = ref(0)

const PROVIDER_LABELS: Record<string, string> = Object.fromEntries(
  OAUTH_PROVIDERS.map((item) => [item.provider, item.label])
)

const identityLabels = computed(() =>
  identities.value.map((provider) => PROVIDER_LABELS[provider] ?? provider)
)

const identityValue = computed(() =>
  identityLabels.value.length > 0 ? identityLabels.value.join(' · ') : '未绑定，可快捷登录'
)

async function loadAccount(): Promise<void> {
  const profile = await fetchMe()
  phone.value = profile.phone ?? null
  identities.value = profile.identities.map((identity) => identity.provider)
}

async function loadDevices(): Promise<void> {
  deviceCount.value = (await fetchDevices()).length
}

async function loadReminders(): Promise<void> {
  Object.assign(reminders, await fetchReminderSettings())
}

onMounted(() => {
  void authStore.loadProfile().catch(() => undefined)
  void loadAccount().catch(() => undefined)
  void loadDevices().catch(() => undefined)
  void loadReminders().catch(() => undefined)
})

async function onSaveReminders(): Promise<void> {
  reminderSaving.value = true
  try {
    await saveReminderSettings({ ...reminders })
    showSuccessToast('提醒设置已保存')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    reminderSaving.value = false
  }
}

async function onSubmit(): Promise<void> {
  if (authStore.hasPassword && oldPassword.value.length === 0) {
    showFailToast('请输入当前密码')
    return
  }
  if (!PASSWORD_PATTERN.test(newPassword.value)) {
    showFailToast(PASSWORD_MESSAGE)
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    showFailToast('两次输入的新密码不一致')
    return
  }
  submitting.value = true
  try {
    await changePassword({
      oldPassword: authStore.hasPassword ? oldPassword.value : undefined,
      newPassword: newPassword.value
    })
    showSuccessToast('密码已更新')
    oldPassword.value = ''
    newPassword.value = ''
    confirmPassword.value = ''
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '修改失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar title="设置" />

    <!-- 账号卡 -->
    <div class="card mt-3 flex items-center gap-3.5">
      <span class="tint-box tint-box--lg tint--indigo">🐱</span>
      <div class="min-w-0">
        <p class="truncate text-body font-extrabold text-ink">
          {{ authStore.nickname || '未登录' }}
        </p>
        <p class="mt-0.5 text-meta text-ink-3">
          {{ phone ? `手机号 ${phone}` : '未绑定手机号' }} · {{ identityLabels.length }} 项第三方绑定
        </p>
      </div>
    </div>

    <!-- 提醒（原 /profile/reminder 页并入设置） -->
    <GroupCard title="提醒" class="mt-3">
      <div class="switch-row">
        <div class="min-w-0 flex-1">
          <p class="text-section font-semibold text-ink">每日日记提醒</p>
          <p class="mt-0.5 text-meta text-ink-3">每晚 22:00，当天没写日记时提醒</p>
        </div>
        <van-switch v-model="reminders.diaryReminderEnabled" size="22px" />
      </div>
      <div class="switch-row switch-row--last">
        <div class="min-w-0 flex-1">
          <p class="text-section font-semibold text-ink">纪念日提醒</p>
          <p class="mt-0.5 text-meta text-ink-3">当天 08:05 提醒重要日子</p>
        </div>
        <van-switch v-model="reminders.memorialReminderEnabled" size="22px" />
      </div>
    </GroupCard>
    <div class="mt-3">
      <AppButton block :loading="reminderSaving" @click="onSaveReminders">
        {{ reminderSaving ? '保存中…' : '保存提醒设置' }}
      </AppButton>
    </div>

    <!-- 功能组 -->
    <GroupCard class="mt-3">
      <SettingRow tone="indigo" icon="link" label="账号绑定" :value="identityValue" @click="router.push('/account/identities')" />
      <SettingRow tone="green" icon="phone" label="登录设备" :value="`${deviceCount} 台`" @click="router.push('/account/devices')" />
      <SettingRow tone="amber" icon="lock" label="修改密码" />
    </GroupCard>

    <!-- 修改密码 -->
    <p class="mb-2 mt-4 px-1 text-body font-bold text-ink">
      {{ authStore.hasPassword ? '修改密码' : '设置密码' }}
    </p>
    <div class="flex flex-col gap-3">
      <input
        v-if="authStore.hasPassword"
        v-model="oldPassword"
        class="field-box"
        type="password"
        placeholder="当前密码"
      />
      <input
        v-model="newPassword"
        class="field-box"
        type="password"
        placeholder="新密码 · 8~32 位，含字母和数字"
      />
      <input
        v-model="confirmPassword"
        class="field-box"
        type="password"
        placeholder="确认新密码"
      />
    </div>

    <div class="mt-4">
      <AppButton block :loading="submitting" @click="onSubmit">
        {{ submitting ? '提交中…' : authStore.hasPassword ? '保存修改' : '设置密码' }}
      </AppButton>
    </div>
  </div>
</template>

<style scoped>
.field-box {
  width: 100%;
  padding: 14px;
  font-size: 14px;
  color: var(--color-ink);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 14px;
  box-shadow: 0 2px 8px rgb(26 26 34 / 3%);
  outline: none;
}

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

.field-box::placeholder {
  color: var(--color-ink-4);
}
</style>

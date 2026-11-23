<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import { changePassword } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import GroupCard from '@/components/ui/GroupCard.vue'
import SettingRow from '@/components/ui/SettingRow.vue'
import { useAuthStore } from '@/stores/auth'

const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)\S{8,32}$/

const authStore = useAuthStore()

const oldPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const submitting = ref(false)

onMounted(() => {
  void authStore.loadProfile().catch(() => undefined)
})

async function onSubmit(): Promise<void> {
  if (authStore.hasPassword && oldPassword.value.length === 0) {
    showFailToast('请输入当前密码')
    return
  }
  if (!PASSWORD_PATTERN.test(newPassword.value)) {
    showFailToast('新密码需 8~32 位，且同时包含字母和数字')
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
    <AppNavbar title="账号与安全" />

    <!-- 账号卡 -->
    <div class="card mt-3 flex items-center gap-3.5">
      <span class="tint-box tint-box--lg tint--indigo">🐱</span>
      <div class="min-w-0">
        <p class="truncate text-body font-extrabold text-ink">
          {{ authStore.nickname || '未登录' }}
        </p>
        <p class="mt-0.5 text-meta text-ink-3">已绑定 2 项 · 注册于 2024年3月</p>
      </div>
    </div>

    <!-- 功能组 -->
    <GroupCard class="mt-3">
      <SettingRow tone="indigo" icon="link" label="账号绑定" value="微信 · GitHub" to="/account/identities" />
      <SettingRow tone="green" icon="phone" label="登录设备" value="2 台" to="/account/devices" />
      <SettingRow tone="amber" icon="lock" label="修改密码" />
      <SettingRow tone="rose" icon="phone" label="修改手机号" value="138****8000" />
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

.field-box::placeholder {
  color: var(--color-ink-4);
}
</style>

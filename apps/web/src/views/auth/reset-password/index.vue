<script setup lang="ts">
import { ref } from 'vue'
import { showFailToast, showToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { resetPassword } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import { tokenStorage } from '@/utils/token-storage'
import { PASSWORD_PATTERN, PASSWORD_MESSAGE } from '@/utils/validate'

const route = useRoute()
const router = useRouter()

const newPassword = ref('')
const confirmPassword = ref('')
const submitting = ref(false)
/** 后端 OAuth 核验失败时 302 回来带 success=false&message=，此时没有 resetToken，直接展示错误态 */
const failMessage = ref(
  route.query.success === 'false'
    ? (typeof route.query.message === 'string' && route.query.message) || '第三方身份核验失败，请重新找回'
    : ''
)

function resetToken(): string {
  const token = route.query.resetToken
  return typeof token === 'string' ? token : ''
}

async function onSubmit(): Promise<void> {
  if (!PASSWORD_PATTERN.test(newPassword.value)) {
    showFailToast(PASSWORD_MESSAGE)
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    showFailToast('两次输入的密码不一致')
    return
  }
  if (!resetToken()) {
    showFailToast('重置链接无效，请重新找回密码')
    return
  }
  submitting.value = true
  try {
    await resetPassword({ resetToken: resetToken(), newPassword: newPassword.value })
    tokenStorage.clear()
    showToast('密码已重置，请重新登录')
    await router.replace('/login')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '重置失败，请重新发起找回')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="设置新密码" />

    <header class="mb-6 mt-4">
      <h1 class="text-title font-semibold text-ink">设置新密码</h1>
      <p class="mt-1 text-caption text-ink-3">重置成功后所有设备需重新登录</p>
    </header>

    <van-form v-if="!failMessage" @submit="onSubmit">
      <van-cell-group inset>
        <van-field
          v-model="newPassword"
          name="newPassword"
          label="新密码"
          type="password"
          placeholder="8~32 位，含字母和数字"
          :rules="[{ required: true, message: '请输入新密码' }]"
        />
        <van-field
          v-model="confirmPassword"
          name="confirmPassword"
          label="确认密码"
          type="password"
          placeholder="请再次输入新密码"
          :rules="[{ required: true, message: '请再次输入密码' }]"
        />
      </van-cell-group>

      <div class="mt-8 px-2">
        <van-button
          round
          block
          type="primary"
          native-type="submit"
          :loading="submitting"
          loading-text="提交中…"
        >
          确认重置
        </van-button>
      </div>
    </van-form>

    <div v-else class="card mt-8 px-4 py-10 text-center">
      <van-icon name="warning" size="44" color="var(--color-warning)" />
      <p class="mt-4 text-body font-medium text-ink">身份核验未通过</p>
      <p class="mt-1 text-caption text-ink-3">{{ failMessage }}</p>
      <RouterLink class="mt-6 block" to="/forgot">
        <van-button round plain type="primary">重新找回密码</van-button>
      </RouterLink>
    </div>
  </div>
</template>

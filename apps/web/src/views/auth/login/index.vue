<script setup lang="ts">
import { ref } from 'vue'
import { showFailToast, showToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { navigateToOAuthLogin } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { OAUTH_PROVIDERS } from '@/constants/enums'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const phone = ref('')
const password = ref('')
const submitting = ref(false)

/** 只接受站内相对路径，防外跳 */
function resolveRedirect(): string {
  const raw = route.query.redirect
  if (typeof raw === 'string' && raw.startsWith('/') && !raw.startsWith('//')) {
    return raw
  }
  return '/'
}

async function onSubmit(): Promise<void> {
  if (!/^1\d{10}$/.test(phone.value)) {
    showFailToast('请输入正确的手机号')
    return
  }
  if (password.value.length === 0) {
    showFailToast('请输入密码')
    return
  }
  submitting.value = true
  try {
    await authStore.login(phone.value, password.value)
    showToast('欢迎回来')
    await router.replace(resolveRedirect())
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '登录失败，请稍后再试')
  } finally {
    submitting.value = false
  }
}

function onOAuth(provider: string): void {
  navigateToOAuthLogin(provider.toLowerCase())
}
</script>

<template>
  <div class="page-shell--flat">
    <header class="flex flex-col items-center pt-14 text-center">
      <div class="brand-logo">
        <LineIcon name="home" :size="30" :stroke="2" />
      </div>
      <h1 class="mt-4 text-hero font-extrabold tracking-tight text-ink">Life Record</h1>
      <p class="mt-2 text-caption text-ink-2">记录生活的每一天</p>
    </header>

    <div class="mt-10 flex flex-col gap-3">
      <div class="field">
        <span class="field-ic"><LineIcon name="phone" :size="17" /></span>
        <input
          v-model="phone"
          class="field-input"
          type="tel"
          maxlength="11"
          placeholder="手机号"
        />
      </div>
      <div class="field">
        <span class="field-ic"><LineIcon name="lock" :size="17" /></span>
        <input
          v-model="password"
          class="field-input"
          type="password"
          placeholder="密码"
          @keyup.enter="onSubmit"
        />
      </div>
    </div>

    <div class="mt-8">
      <AppButton block :loading="submitting" @click="onSubmit">
        {{ submitting ? '登录中…' : '登录' }}
      </AppButton>
    </div>

    <div class="mt-4 flex justify-between px-2 text-caption text-ink-2">
      <RouterLink class="pressable" to="/register">注册账号</RouterLink>
      <RouterLink class="pressable" to="/forgot">忘记密码？</RouterLink>
    </div>

    <div class="divider">
      <span class="divider-line" />
      <span class="divider-text">或使用第三方账号登录</span>
      <span class="divider-line" />
    </div>

    <div class="flex justify-center gap-3">
      <button
        v-for="provider in OAUTH_PROVIDERS"
        :key="provider.provider"
        type="button"
        class="oauth-btn pressable"
        :aria-label="`${provider.label} 登录`"
        @click="onOAuth(provider.provider)"
      >
        {{ provider.label }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.brand-logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 68px;
  height: 68px;
  color: #fff;
  background: var(--primary-gradient);
  border-radius: 22px;
  box-shadow: 0 12px 28px rgb(79 70 229 / 35%);
}

.field {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  height: 52px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 16px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.field-ic {
  display: flex;
  color: var(--color-ink-3);
}

.field-input {
  flex: 1;
  min-width: 0;
  font-size: 15px;
  color: var(--color-ink);
  background: none;
  border: none;
  outline: none;
}

.field-input::placeholder {
  color: var(--color-ink-4);
}

.divider {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 26px 0;
}

.divider-line {
  flex: 1;
  height: 1px;
  background: var(--color-line);
}

.divider-text {
  font-size: 12px;
  color: var(--color-ink-3);
}

.oauth-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 96px;
  height: 44px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-2);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 22px;
}
</style>

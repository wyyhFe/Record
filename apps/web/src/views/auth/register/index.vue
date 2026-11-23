<script setup lang="ts">
import { ref } from 'vue'
import { showFailToast, showToast } from 'vant'
import { useRouter } from 'vue-router'

import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const PHONE_PATTERN = /^1\d{10}$/
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)\S{8,32}$/

const phone = ref('')
const nickname = ref('')
const password = ref('')
const confirmPassword = ref('')
const submitting = ref(false)

async function onSubmit(): Promise<void> {
  if (!PHONE_PATTERN.test(phone.value)) {
    showFailToast('请输入正确的手机号')
    return
  }
  if (!PASSWORD_PATTERN.test(password.value)) {
    showFailToast('密码需 8~32 位，且同时包含字母和数字')
    return
  }
  if (password.value !== confirmPassword.value) {
    showFailToast('两次输入的密码不一致')
    return
  }
  submitting.value = true
  try {
    await authStore.signUp(phone.value, password.value, nickname.value.trim() || undefined)
    showToast('注册成功')
    await router.replace('/')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '注册失败，请稍后再试')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="注册账号" />

    <header class="mb-6 mt-4">
      <h1 class="text-title font-semibold text-ink">创建你的 Life Record 账号</h1>
      <p class="mt-1 text-caption text-ink-3">手机号 + 密码，无验证码；后续可绑定 GitHub / Google</p>
    </header>

    <div class="flex flex-col gap-3">
      <div class="field">
        <span class="field-ic"><LineIcon name="phone" :size="17" /></span>
        <input v-model="phone" class="field-input" type="tel" maxlength="11" placeholder="手机号" />
      </div>
      <div class="field">
        <span class="field-ic"><LineIcon name="user" :size="17" /></span>
        <input
          v-model="nickname"
          class="field-input"
          type="text"
          maxlength="64"
          placeholder="昵称（选填）"
        />
      </div>
      <div class="field">
        <span class="field-ic"><LineIcon name="lock" :size="17" /></span>
        <input
          v-model="password"
          class="field-input"
          type="password"
          placeholder="8~32 位，含字母和数字"
        />
      </div>
      <div class="field">
        <span class="field-ic"><LineIcon name="shield" :size="17" /></span>
        <input
          v-model="confirmPassword"
          class="field-input"
          type="password"
          placeholder="确认密码"
          @keyup.enter="onSubmit"
        />
      </div>
    </div>

    <div class="mt-8">
      <AppButton block :loading="submitting" @click="onSubmit">
        {{ submitting ? '注册中…' : '注册并登录' }}
      </AppButton>
    </div>

    <p class="mt-4 text-center text-caption text-ink-2">
      已有账号？
      <RouterLink class="pressable text-primary" to="/login">去登录</RouterLink>
    </p>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 52px;
  padding: 0 16px;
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
</style>

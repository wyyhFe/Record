<script setup lang="ts">
import { ref } from 'vue'
import { showFailToast } from 'vant'

import { fetchForgotOptions, navigateToForgotOAuth } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { ForgotOption } from '@/types/api'
import { PHONE_PATTERN } from '@/utils/validate'

const phone = ref('')
const options = ref<ForgotOption[]>([])
const loading = ref(false)
const searched = ref(false)

async function onSearch(): Promise<void> {
  if (!PHONE_PATTERN.test(phone.value)) {
    showFailToast('请输入正确的手机号')
    return
  }
  loading.value = true
  try {
    options.value = await fetchForgotOptions(phone.value)
    searched.value = true
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '查询失败，请稍后再试')
  } finally {
    loading.value = false
  }
}

function onChoose(provider: string): void {
  navigateToForgotOAuth(phone.value, provider)
}
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="找回密码" />

    <header class="mb-6 mt-4">
      <h1 class="text-title font-semibold text-ink">通过已绑定的第三方账号重置密码</h1>
      <p class="mt-1 text-caption text-ink-3">
        输入注册手机号，选择一种已绑定的登录方式完成身份核验
      </p>
    </header>

    <div class="field">
      <span class="field-ic"><LineIcon name="phone" :size="17" /></span>
      <input
        v-model="phone"
        class="field-input"
        type="tel"
        maxlength="11"
        placeholder="请输入注册时的手机号"
        @keyup.enter="onSearch"
      />
    </div>

    <div class="mt-6">
      <AppButton block :loading="loading" @click="onSearch">
        {{ loading ? '查询中…' : '查询可用方式' }}
      </AppButton>
    </div>

    <template v-if="searched">
      <div v-if="options.length > 0" class="mt-8">
        <p class="mb-3 px-2 text-caption text-ink-2">选择验证方式</p>
        <div class="card flex flex-col gap-3">
          <AppButton
            v-for="option in options"
            :key="option.provider"
            variant="outline"
            block
            @click="onChoose(option.provider)"
          >
            {{ option.label }} 账号验证
          </AppButton>
        </div>
      </div>
      <EmptyState
        v-else
        emoji="🔒"
        title="没有可用的找回方式"
        description="该手机号尚未绑定 GitHub / Google，无法通过第三方核验找回密码"
      />
    </template>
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

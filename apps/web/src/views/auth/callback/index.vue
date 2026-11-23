<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const status = ref<'loading' | 'success' | 'error'>('loading')
const message = ref('')

/** 后端 LOGIN 意图把令牌拼在 query 上重定向回来（AuthController L166-181） */
onMounted(() => {
  const { accessToken, refreshToken, expiresIn, nickname, roles, success, message: failMessage } =
    route.query

  if (success === 'false') {
    status.value = 'error'
    message.value = typeof failMessage === 'string' && failMessage ? failMessage : '第三方授权失败'
    return
  }

  if (typeof accessToken !== 'string' || accessToken.length === 0) {
    status.value = 'error'
    message.value = '登录信息缺失，请重新登录'
    return
  }

  authStore.handleOAuthToken({
    accountId: '',
    nickname: typeof nickname === 'string' ? nickname : '',
    avatarPath: undefined,
    accessToken,
    refreshToken: typeof refreshToken === 'string' ? refreshToken : '',
    expiresIn: Number(expiresIn) || 0,
    roles: typeof roles === 'string' && roles ? roles.split(',') : [],
    hasPassword: false,
    requirePasswordChange: false
  })

  status.value = 'success'
  showToast('登录成功')
  void authStore
    .loadProfile()
    .catch(() => undefined)
    .finally(() => {
      void router.replace('/')
    })
})
</script>

<template>
  <div class="page-shell--flat flex flex-col items-center justify-center">
    <div class="card w-full py-12 text-center">
      <van-loading v-if="status === 'loading'" size="36" vertical>正在登录…</van-loading>

      <template v-else-if="status === 'success'">
        <van-icon name="checked" size="44" color="var(--color-success)" />
        <p class="mt-4 text-body font-medium text-ink">登录成功，正在进入</p>
      </template>

      <template v-else>
        <van-icon name="warning" size="44" color="var(--color-warning)" />
        <p class="mt-4 text-body font-medium text-ink">授权未完成</p>
        <p class="mt-1 px-4 text-caption text-ink-3">{{ message }}</p>
        <RouterLink class="mt-6 block" to="/login">
          <van-button round plain type="primary">返回登录</van-button>
        </RouterLink>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import WindowDragBar from '@/components/layout/WindowDragBar.vue'
import { useRoute, useRouter } from 'vue-router'

import { AuroraBackground } from '@/components/inspira/aurora-background'
import { InteractiveGridPattern } from '@/components/inspira/interactive-grid-pattern'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const gridSquares: [number, number] = [36, 22]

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
  void authStore
    .loadProfile()
    .catch(() => undefined)
    .finally(() => {
      void router.replace((route.query.redirect as string) || '/')
    })
})
</script>

<template>
  <div class="dark">
  <WindowDragBar />
    <AuroraBackground class="auth-bg">
      <InteractiveGridPattern class="pointer-events-none absolute inset-0 opacity-40" :width="40" :height="40" :squares="gridSquares" />

      <div class="auth-glass auth-center">
      <div class="brand brand-center">
        <div class="brand-logo">L</div>
        <div>
          <div class="brand-name">Life Record</div>
          <div class="brand-slogan">记录每一天的平凡与闪光</div>
        </div>
      </div>

      <template v-if="status === 'loading'">
        <div class="loader" />
        <p class="state-text">正在登录…</p>
      </template>

      <template v-else-if="status === 'success'">
        <p class="state-emoji">✅</p>
        <p class="state-text">登录成功，正在进入</p>
      </template>

      <template v-else>
        <p class="state-emoji">⚠️</p>
        <p class="state-title">授权未完成</p>
        <p class="state-sub">{{ message }}</p>
        <button type="button" class="submit" @click="router.push('/login')">
          <span class="submit-label">返回登录</span>
        </button>
      </template>
      </div>
    </AuroraBackground>
  </div>
</template>

<style scoped>
.auth-bg {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  overflow: hidden;
}

.auth-wrap {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  overflow: hidden;
  user-select: none;
  -webkit-user-select: none;
}

.auth-glass {
  position: relative;
  z-index: 1;
  width: 420px;
  padding: 40px 36px 32px;
  background: rgb(255 255 255 / 8%);
  border: 1px solid rgb(255 255 255 / 14%);
  border-radius: 28px;
  backdrop-filter: blur(28px) saturate(160%);
  -webkit-backdrop-filter: blur(28px) saturate(160%);
  box-shadow:
    0 30px 80px rgb(0 0 0 / 35%),
    inset 0 1px 0 rgb(255 255 255 / 12%);
}

.auth-center {
  padding-bottom: 44px;
  text-align: center;
}

.brand {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 34px;
}

.brand-center {
  justify-content: center;
  margin-bottom: 22px;
}

.brand-logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  font-size: 22px;
  font-weight: 800;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #a855f7);
  border-radius: 14px;
  box-shadow: 0 8px 24px rgb(99 102 241 / 45%);
}

.brand-name {
  font-size: 18px;
  font-weight: 800;
  color: #fff;
  letter-spacing: -0.3px;
}

.brand-slogan {
  margin-top: 2px;
  font-size: 12px;
  color: rgb(255 255 255 / 55%);
}

.loader {
  width: 36px;
  height: 36px;
  margin: 26px auto 0;
  border: 3px solid rgb(255 255 255 / 18%);
  border-top-color: #a5b4fc;
  border-radius: 50%;
  animation: spin 0.9s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.state-emoji {
  margin-top: 26px;
  font-size: 40px;
}

.state-title {
  margin-top: 16px;
  font-size: 18px;
  font-weight: 800;
  color: #fff;
}

.state-sub {
  margin-top: 6px;
  font-size: 13px;
  color: rgb(255 255 255 / 55%);
}

.state-text {
  margin-top: 14px;
  font-size: 14px;
  color: rgb(255 255 255 / 65%);
}

.submit {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 44px;
  margin-top: 26px;
  cursor: pointer;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #a855f7);
  border: none;
  border-radius: 12px;
  box-shadow: 0 10px 30px rgb(99 102 241 / 40%);
}

.submit-label {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 4px;
}
</style>

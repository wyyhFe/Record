<script setup lang="ts">
import { ref } from 'vue'
import WindowDragBar from '@/components/layout/WindowDragBar.vue'
import { useRouter } from 'vue-router'

import { AuroraBackground } from '@/components/inspira/aurora-background'
import { InteractiveGridPattern } from '@/components/inspira/interactive-grid-pattern'
import { useAuthStore } from '@/stores/auth'
import { useAsyncTask } from '@/composables/useAsyncTask'

const gridSquares: [number, number] = [36, 22]

const router = useRouter()
const authStore = useAuthStore()

const phone = ref('')
const password = ref('')
const nickname = ref('')

const { loading, run: doRegister } = useAsyncTask(async () => {
  await authStore.signUp(phone.value.trim(), password.value, nickname.value.trim() || undefined)
  await router.replace('/')
})

function goLogin(): void {
  void router.push('/login')
}
</script>

<template>
  <div class="dark">
  <WindowDragBar />
    <AuroraBackground class="auth-bg">
      <InteractiveGridPattern class="pointer-events-none absolute inset-0 opacity-40" :width="40" :height="40" :squares="gridSquares" />

      <div class="auth-glass">
      <div class="brand">
        <div class="brand-logo">L</div>
        <div>
          <div class="brand-name">Life Record</div>
          <div class="brand-slogan">记录每一天的平凡与闪光</div>
        </div>
      </div>

      <div class="form">
        <h1 class="form-title">创建账号</h1>
        <p class="form-sub">开始你的生活记录之旅</p>

        <div class="field mt-6">
          <label class="label">手机号</label>
          <el-input v-model="phone" placeholder="请输入手机号" autocomplete="username" size="large" />
        </div>
        <div class="field mt-4">
          <label class="label">昵称</label>
          <el-input v-model="nickname" placeholder="给自己起个昵称（可选）" size="large" />
        </div>
        <div class="field mt-4">
          <label class="label">密码</label>
          <el-input v-model="password" type="password" placeholder="设置登录密码" show-password size="large" @keyup.enter="doRegister" />
        </div>

        <button type="button" class="submit" :disabled="loading" @click="doRegister">
          <span class="submit-label">{{ loading ? '注册中…' : '注 册' }}</span>
        </button>

        <p class="footer">
          已有账号？<button type="button" class="link" @click="goLogin">返回登录</button>
        </p>
      </div>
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

.brand {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 34px;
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

.form-title {
  font-size: 26px;
  font-weight: 800;
  color: #fff;
  letter-spacing: -0.5px;
}

.form-sub {
  margin-top: 6px;
  font-size: 13px;
  color: rgb(255 255 255 / 50%);
}

.label {
  color: rgb(255 255 255 / 70%);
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
  transition:
    transform 150ms ease,
    box-shadow 150ms ease,
    opacity 150ms ease;
}

.submit:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 14px 38px rgb(99 102 241 / 52%);
}

.submit:active:not(:disabled) {
  transform: translateY(0) scale(0.99);
}

.submit:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.submit-label {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 4px;
}

.footer {
  margin-top: 24px;
  font-size: 12px;
  text-align: center;
  color: rgb(255 255 255 / 45%);
}

.link {
  padding: 0;
  font-size: 12px;
  font-weight: 600;
  color: #a5b4fc;
  cursor: pointer;
  background: none;
  border: none;
}

.link:hover {
  color: #c7d2fe;
}

:deep(.el-input__wrapper) {
  background: rgb(255 255 255 / 8%);
  box-shadow: inset 0 0 0 1px rgb(255 255 255 / 14%);
  border-radius: 12px;
}

:deep(.el-input__wrapper:hover) {
  box-shadow: inset 0 0 0 1px rgb(165 180 252 / 55%);
}

:deep(.el-input__wrapper.is-focus) {
  box-shadow:
    inset 0 0 0 1px #a5b4fc,
    0 0 0 4px rgb(99 102 241 / 18%);
}

:deep(.el-input__inner) {
  color: #fff;
  font-size: 14px;
}

:deep(.el-input__inner::placeholder) {
  color: rgb(255 255 255 / 30%);
}

:deep(.el-input__suffix .el-input__password) {
  color: rgb(255 255 255 / 40%);
}
</style>

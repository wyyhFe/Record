<script setup lang="ts">
import { ref } from 'vue'
import WindowDragBar from '@/components/layout/WindowDragBar.vue'
import { useRouter } from 'vue-router'

import { AuroraBackground } from '@/components/inspira/aurora-background'
import { InteractiveGridPattern } from '@/components/inspira/interactive-grid-pattern'
import { useAuthStore } from '@/stores/auth'
import GradientButton from '@/components/inspira/gradient-button/GradientButton.vue'
import { SparklesText } from '@/components/inspira/sparkles-text'
import { LogoOrigami } from '@/components/inspira/logo-origami'
import { BlurReveal } from '@/components/inspira/blur-reveal'
import { useAsyncTask } from '@/composables/useAsyncTask'

const router = useRouter()
const authStore = useAuthStore()

const phone = ref('')
const password = ref('')

const gridSquares: [number, number] = [36, 22]

const { loading, run: doLogin } = useAsyncTask(async () => {
  await authStore.login(phone.value.trim(), password.value)
  const redirect = (router.currentRoute.value.query.redirect as string) || '/'
  await router.replace(redirect)
})

function goRegister(): void {
  void router.push('/register')
}

function goForgot(): void {
  void router.push('/forgot')
}
</script>

<template>
  <div class="dark">
  <WindowDragBar />
    <AuroraBackground class="login-bg">
      <!-- 前景交互网格 -->
      <InteractiveGridPattern
        class="pointer-events-none absolute inset-0 opacity-40"
        :width="40"
        :height="40"
        :squares="gridSquares"
      />

      <div class="login-card">
        <!-- 品牌 -->
        <div class="brand">
          <div class="brand-logo">
            <LogoOrigami :delay="1.5" :duration="1">
              <span>时</span><span>分</span><span>秒</span>
            </LogoOrigami>
          </div>
          <div>
            <SparklesText class="brand-name" text="Life Record" :sparkles-count="8" />
            <div class="brand-slogan">记录每一天的平凡与闪光</div>
          </div>
        </div>

        <!-- 表单 -->
        <BlurReveal :duration="0.8" :delay="0.15" class="form">
          <h1 class="form-title">欢迎回来</h1>
          <p class="form-sub">登录以继续你的生活记录</p>

          <div class="field mt-6">
            <label class="label">账号</label>
            <el-input v-model="phone" placeholder="手机号" autocomplete="username" size="large" />
          </div>
          <div class="field mt-4">
            <label class="label">密码</label>
            <el-input
              v-model="password"
              type="password"
              placeholder="请输入密码"
              autocomplete="current-password"
              show-password
              size="large"
              @keyup.enter="doLogin"
            />
          </div>

          <div class="row-between mt-4">
            <span class="remember">记住我 · 自动登录</span>
            <button type="button" class="link" @click="goForgot">忘记密码？</button>
          </div>

          <GradientButton
            class="submit"
            :colors="['#6366f1', '#a855f7', '#06b6d4', '#6366f1']"
            :border-width="2"
            :border-radius="12"
            :blur="4"
            :bg-color="'#14142b'"
            :duration="3500"
            :disabled="loading"
            @click="doLogin"
          >
            <span class="submit-label">{{ loading ? '登录中…' : '登 录' }}</span>
          </GradientButton>

          <div class="divider"><span class="line" /><span class="txt">或</span><span class="line" /></div>

          <div class="oauth">
            <button type="button" class="oauth-btn" disabled>微信</button>
            <button type="button" class="oauth-btn" disabled>GitHub</button>
            <button type="button" class="oauth-btn" disabled>Google</button>
          </div>

          <p class="footer">
            还没有账号？<button type="button" class="link" @click="goRegister">立即注册</button>
          </p>
        </BlurReveal>
      </div>
    </AuroraBackground>
  </div>
</template>

<style scoped>
.login-bg {
  position: relative;
  overflow: hidden;
}

/* 玻璃卡 */
.login-card {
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
  letter-spacing: -0.3px;
  background: linear-gradient(120deg, #a5b4fc 0%, #c4b5fd 45%, #f0abfc 100%);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  color: transparent;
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

.row-between {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.remember {
  font-size: 12px;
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

.submit {
  width: 100%;
  margin-top: 24px;
  cursor: pointer;
  color: #fff;
  border: none;
  transition:
    transform 150ms ease,
    box-shadow 150ms ease,
    opacity 150ms ease;
}

.submit:hover {
  transform: translateY(-1px);
}

.submit:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.submit :deep(.btn-content) {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 4px;
  color: #fff;
}

.divider {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 26px;
  font-size: 12px;
  color: rgb(255 255 255 / 35%);
}

.divider .line {
  flex: 1;
  height: 1px;
  background: rgb(255 255 255 / 12%);
}

.oauth {
  display: flex;
  gap: 10px;
  margin-top: 18px;
}

.oauth-btn {
  flex: 1;
  height: 38px;
  font-size: 12px;
  font-weight: 600;
  cursor: not-allowed;
  color: rgb(255 255 255 / 50%);
  background: rgb(255 255 255 / 6%);
  border: 1px solid rgb(255 255 255 / 10%);
  border-radius: 10px;
}

.footer {
  margin-top: 24px;
  font-size: 12px;
  text-align: center;
  color: rgb(255 255 255 / 45%);
}

/* 玻璃卡内 Element 输入框去默认白底，改为透明玻璃 */
:deep(.el-input__wrapper) {
  background: rgb(255 255 255 / 8%);
  box-shadow: inset 0 0 0 1px rgb(255 255 255 / 14%);
  border-radius: 12px;
}

:deep(.el-input__wrapper:hover) {
  box-shadow: inset 0 0 0 1px rgb(165 180 252 / 55%);
}

:deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 4px rgb(99 102 241 / 18%);
  border: none;
  outline: none;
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
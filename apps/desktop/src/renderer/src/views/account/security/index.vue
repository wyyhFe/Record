<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { changePassword } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppGroupRow from '@/components/ui/AppGroupRow.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()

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
    ElMessage('请输入当前密码')
    return
  }
  if (!PASSWORD_PATTERN.test(newPassword.value)) {
    ElMessage('新密码需 8~32 位，且同时包含字母和数字')
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    ElMessage('两次输入的新密码不一致')
    return
  }
  submitting.value = true
  try {
    await changePassword({
      oldPassword: authStore.hasPassword ? oldPassword.value : undefined,
      newPassword: newPassword.value
    })
    oldPassword.value = ''
    newPassword.value = ''
    confirmPassword.value = ''
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '修改失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'账号与安全'" sub="账号绑定 · 登录设备 · 修改密码">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <div class="grid grid-c2 items-start">
      <div class="flex flex-col gap-4">
        <!-- 账号卡 -->
        <AppCard class="flex items-center gap-3.5">
          <AppTintBox tone="indigo" :size="40">🐱</AppTintBox>
          <div class="min-w-0">
            <p class="truncate text-body font-extrabold text-ink">{{ authStore.nickname || '未登录' }}</p>
            <p class="mt-0.5 text-meta text-ink-3">已绑定 2 项 · 注册于 2024年3月</p>
          </div>
        </AppCard>

        <!-- 功能组 -->
        <AppCard>
          <AppGroupRow
            title="账号绑定"
            desc="微信 · GitHub"
            to="/account/identities"
          >
            <template #icon><AppTintBox tone="indigo">🔗</AppTintBox></template>
          </AppGroupRow>
          <AppGroupRow title="登录设备" desc="2 台" to="/account/devices">
            <template #icon><AppTintBox tone="green">📱</AppTintBox></template>
          </AppGroupRow>
          <div class="group-row group-row--last">
            <AppTintBox tone="amber">🔒</AppTintBox>
            <span class="group-label">修改手机号</span>
            <span class="text-meta text-ink-3">138****8000</span>
          </div>
        </AppCard>
      </div>

      <!-- 修改密码 -->
      <AppCard>
        <p class="mb-3 text-body font-bold text-ink">
          {{ authStore.hasPassword ? '修改密码' : '设置密码' }}
        </p>
        <div class="flex flex-col gap-3">
          <el-input
            v-if="authStore.hasPassword"
            v-model="oldPassword"
            type="password"
            show-password
            placeholder="当前密码"
          />
          <el-input v-model="newPassword" type="password" show-password placeholder="新密码 · 8~32 位，含字母和数字" />
          <el-input v-model="confirmPassword" type="password" show-password placeholder="确认新密码" />
        </div>

        <el-button type="primary" class="mt-4" style="width: 100%" :disabled="submitting" @click="onSubmit">
          {{ submitting ? '提交中…' : authStore.hasPassword ? '保存修改' : '设置密码' }}
        </el-button>
      </AppCard>
    </div>
  </div>
</template>

<style scoped>
.group-row {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 13px 16px;
  background: none;
  border: none;
  border-bottom: 1px solid var(--color-surface-soft);
  cursor: pointer;
}

.group-row--last {
  border-bottom: none;
}

.group-label {
  flex: 1;
  min-width: 0;
  font-size: 15px;
  font-weight: 600;
  text-align: left;
  color: var(--color-ink);
}
</style>

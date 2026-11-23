<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppCard from '@/components/ui/AppCard.vue'
import AppGroupRow from '@/components/ui/AppGroupRow.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import { useAuthStore } from '@/stores/auth'
import { confirmAction } from '@/utils/dialog'

const router = useRouter()
const authStore = useAuthStore()

/** 桌面组件开关状态 */
const widgetEnabled = ref(false)
const widgetLoaded = ref(false)

async function loadWidgetState(): Promise<void> {
  if (!window.desktopWidget) {
    widgetLoaded.value = true
    return
  }
  widgetEnabled.value = await window.desktopWidget.getEnabled()
  widgetLoaded.value = true
}

async function toggleWidget(value: string | number | boolean): Promise<void> {
  widgetEnabled.value = await window.desktopWidget!.setEnabled(Boolean(value))
}

function openMainFromWidget(): void {
  void window.desktopWidget?.openMain()
}

async function onLogout(): Promise<void> {
  if (!(await confirmAction({ title: '退出登录', message: '确定退出登录吗？', danger: true }))) {
    return
  }
  await authStore.logout()
  void router.replace('/login')
}

onMounted(() => {
  void loadWidgetState()
})
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'设置'" sub="提醒 · 通知 · 桌面 · 偏好" />

    <div class="setting-list">
      <!-- 提醒设置 -->
      <AppCard class="setting-card">
        <h3 class="mb-1 text-headline font-bold text-ink">提醒设置</h3>
        <div class="switch-row">
          <div class="switch-info">
            <div class="switch-title">写日记提醒</div>
            <div class="text-meta text-ink-3">每晚 21:00 提醒没写日记</div>
          </div>
          <el-switch :model-value="true" />
        </div>
        <AppGroupRow title="提醒时间" desc="21:00" to="/profile/reminder">
          <template #trailing><el-tag type="primary" size="small">编辑</el-tag></template>
        </AppGroupRow>
        <div class="switch-row">
          <div class="switch-info">
            <div class="switch-title">打卡提醒</div>
            <div class="text-meta text-ink-3">每晚 20:30 没打卡时提醒</div>
          </div>
          <el-switch :model-value="false" />
        </div>
        <div class="switch-row switch-row--last">
          <div class="switch-info">
            <div class="switch-title">纪念日提醒</div>
            <div class="text-meta text-ink-3">提前 3 天提醒</div>
          </div>
          <el-tag type="success" size="small">已开</el-tag>
        </div>
      </AppCard>

      <!-- 消息通知 -->
      <AppCard>
        <h3 class="mb-1 text-headline font-bold text-ink">消息通知</h3>
        <div class="switch-row">
          <div class="switch-info">
            <div class="switch-title">站内通知</div>
            <div class="text-meta text-ink-3">日记点赞、评论、提醒</div>
          </div>
          <el-switch :model-value="true" />
        </div>
        <div class="switch-row switch-row--last">
          <div class="switch-info">
            <div class="switch-title">短信通知</div>
            <div class="text-meta text-ink-3">未接通的提醒通道（待开通）</div>
          </div>
          <el-tag type="warning" size="small">待开通</el-tag>
        </div>
      </AppCard>

      <!-- 桌面组件 -->
      <AppCard>
        <h3 class="mb-1 text-headline font-bold text-ink">桌面组件</h3>
        <div class="switch-row">
          <div class="switch-info">
            <div class="switch-title">挂载到桌面</div>
            <div class="text-meta text-ink-3">在桌面显示日期 · 天气 · 短句 · 打卡小组件</div>
          </div>
          <el-switch
            v-model="widgetEnabled"
            :loading="!widgetLoaded"
            @change="toggleWidget"
          />
        </div>
        <AppGroupRow title="打开主界面" desc="从组件回到应用" @click="openMainFromWidget">
          <template #trailing><el-tag type="primary" size="small">打开</el-tag></template>
        </AppGroupRow>
      </AppCard>

      <!-- 账号操作 -->
      <AppCard>
        <h3 class="mb-1 text-headline font-bold text-ink">账号操作</h3>
        <AppGroupRow title="账号与安全" desc="绑定 · 设备 · 密码" to="/account/security" />
        <AppGroupRow title="退出登录" :desc="authStore.nickname || '当前账号'" danger @click="onLogout">
          <template #trailing><span class="text-danger">退出</span></template>
        </AppGroupRow>
      </AppCard>
    </div>
  </div>
</template>

<style scoped>
.setting-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 760px;
  margin: 0 auto;
}

.setting-card {
  padding: 20px 24px;
}

.switch-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 4px;
  border-bottom: 1px solid var(--color-surface-soft);
}

.switch-row--last {
  border-bottom: none;
}

.switch-info {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
}

.switch-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink);
}
</style>

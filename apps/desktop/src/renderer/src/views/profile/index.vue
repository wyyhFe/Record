<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchCheckinHeatmap, fetchMedals } from '@/api/checkin'
import { fetchUnreadCount } from '@/api/notification'
import { ApiError } from '@/api/request'
import { fetchUserProfile } from '@/api/user'
import AppCard from '@/components/ui/AppCard.vue'
import AppGroupRow from '@/components/ui/AppGroupRow.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppStatCard from '@/components/ui/AppStatCard.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import { useAuthStore } from '@/stores/auth'
import type { UserProfile } from '@/types/domain'
import { confirmAction } from '@/utils/dialog'
import { ElMessage } from 'element-plus'

const router = useRouter()
const auth = useAuthStore()

const profile = ref<UserProfile | null>(null)
const unread = ref(0)

const recordEntries = [
  { label: '编辑资料', tone: 'a', path: '/profile/edit', icon: 'pen' },
  { label: '标签管理', tone: 'b', path: '/profile/tags', icon: 'tag' },
  { label: '回收站', tone: 'c', path: '/profile/recycle', icon: 'trash' },
  { label: '我的勋章', tone: 'd', path: '/checkin/medals', icon: 'star' }
]

const settingEntries = [
  { label: '提醒设置', tone: 'b', path: '/profile/reminder', icon: 'bell' },
  { label: '账号与安全', tone: 'c', path: '/account/security', icon: 'lock' },
  { label: '消息通知', tone: 'd', path: '/notifications', icon: 'chat', badge: true },
  { label: 'AI 助手', tone: 'e', path: '/ai', icon: 'ai' }
]

const icons = {
  pen: 'M12 20h9M16.5 3.5l4 4L7 21H3v-4z',
  tag: 'M3 11l9-8 9 8v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z',
  trash: 'M3 6h18M8 6V4h8v2M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6',
  star: 'M12 3l2.4 5.4L20 9l-4 4 .9 5.8L12 16.4 7.1 18.8 8 13 4 9l5.6-.6z',
  bell: 'M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M10.3 21a2 2 0 0 0 3.4 0',
  lock: 'M4 10h16v10H4zM8 10V7a4 4 0 0 1 8 0v3',
  chat: 'M21 11.5a8.5 8.5 0 0 1-12.6 7.4L3 21l2.1-5.4A8.5 8.5 0 1 1 21 11.5z',
  ai: 'M4 7h16v12H4zM12 3v3M7 7l-2 5M17 7l2 5'
} as Record<string, string>
const checkinDays = ref(0)
const medalCount = ref(0)

async function load(): Promise<void> {
  try {
    const [user, count] = await Promise.all([fetchUserProfile(), fetchUnreadCount().catch(() => 0)])
    profile.value = user
    unread.value = count
    const now = new Date()
    const [map, medals] = await Promise.all([
      fetchCheckinHeatmap(now.getFullYear(), now.getMonth() + 1).catch(() => null),
      fetchMedals().catch(() => [])
    ])
    checkinDays.value = map?.monthCheckinDays ?? 0
    medalCount.value = medals.filter((item) => item.unlocked).length
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  }
}

async function onLogout(): Promise<void> {
  if (!(await confirmAction({ title: '退出登录', message: '确定退出当前账号？', danger: true }))) {
    return
  }
  await auth.logout()
  await router.replace('/login')
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'我的'" sub="记录生活，也记录自己">
      <el-button plain @click="router.push('/profile/edit')">✎ 编辑</el-button>
    </AppPageHead>

    <!-- 个人名片 -->
    <section class="hero-card mb-4">
      <div class="flex items-center gap-3.5">
        <span class="hero-avatar-fallback">{{ (profile?.nickname || '?').slice(0, 1) }}</span>
        <div class="min-w-0">
          <p class="truncate text-[18px] font-extrabold text-white">{{ profile?.nickname || '加载中…' }}</p>
          <p class="mt-0.5 truncate text-meta text-white/85">
            {{ profile?.signature || '记录生活的第 ' + (profile?.diaryCount ?? 0) + ' 天' }}
          </p>
        </div>
      </div>
      <button type="button" class="card-link" @click="router.push('/profile/card')">个人名片 ↗</button>
    </section>

    <!-- 统计 -->
    <div class="mb-4 grid grid-cols-3 gap-3">
      <AppStatCard label="日记" :value="profile?.diaryCount ?? 0" />
      <AppStatCard label="打卡" :value="checkinDays" />
      <AppStatCard label="勋章" :value="medalCount" />
    </div>

    <div class="grid grid-c2 items-start">
      <!-- 记录 -->
      <AppCard>
        <p class="group-title">记录</p>
        <AppGroupRow
          v-for="entry in recordEntries"
          :key="entry.path"
          :title="entry.label"
          @click="router.push(entry.path)"
        >
          <template #icon>
            <AppTintBox :tone="entry.tone === 'a' ? 'indigo' : entry.tone === 'b' ? 'green' : entry.tone === 'c' ? 'amber' : 'rose'">
              <svg viewBox="0 0 24 24"><path :d="icons[entry.icon]" /></svg>
            </AppTintBox>
          </template>
        </AppGroupRow>
      </AppCard>

      <!-- 设置 -->
      <AppCard>
        <p class="group-title">设置</p>
        <AppGroupRow
          v-for="entry in settingEntries"
          :key="entry.path"
          :title="entry.label"
          :badge="entry.badge && unread > 0 ? String(unread) : undefined"
          @click="router.push(entry.path)"
        >
          <template #icon>
            <AppTintBox :tone="entry.tone === 'b' ? 'green' : entry.tone === 'c' ? 'amber' : entry.tone === 'd' ? 'rose' : 'indigo'">
              <svg viewBox="0 0 24 24"><path :d="icons[entry.icon]" /></svg>
            </AppTintBox>
          </template>
        </AppGroupRow>
      </AppCard>
    </div>

    <el-button plain class="mt-4 text-danger" style="width: 100%" @click="onLogout">退出登录</el-button>
  </div>
</template>

<style scoped>
.hero-card {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 20px;
  overflow: hidden;
  color: #fff;
  background-image: var(--primary-gradient);
  border-radius: 22px;
  box-shadow: 0 10px 26px rgb(79 70 229 / 30%);
}

.hero-card::after {
  content: '';
  position: absolute;
  top: -45px;
  right: -35px;
  width: 130px;
  height: 130px;
  background: rgb(255 255 255 / 12%);
  border-radius: 50%;
}

.hero-avatar-fallback {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  font-size: 26px;
  font-weight: 800;
  color: #fff;
  background: rgb(255 255 255 / 25%);
  border-radius: 50%;
}

.card-link {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  align-self: flex-start;
  font-size: 12px;
  font-weight: 600;
  color: #fff;
  opacity: 0.9;
  background: none;
  border: none;
  cursor: pointer;
}

.group-title {
  padding: 4px 4px 10px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.3px;
  color: var(--color-ink-3);
}

.tint-box svg {
  width: 17px;
  height: 17px;
  fill: none;
  stroke: #5a5e6b;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}
</style>

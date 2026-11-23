<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'

import { fetchCheckinHeatmap, fetchMedals } from '@/api/checkin'
import { fetchUnreadCount } from '@/api/notification'
import { ApiError } from '@/api/request'
import { fetchUserProfile } from '@/api/user'
import { useAuthStore } from '@/stores/auth'
import type { UserProfile } from '@/types/domain'
import { confirmAction } from '@/utils/dialog'
import { ossUrl } from '@/utils/oss'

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
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  }
}

async function onLogout(): Promise<void> {
  const ok = await confirmAction({
    title: '退出登录',
    message: '确定退出当前账号？',
    confirmText: '退出',
    danger: true
  })
  if (!ok) {
    return
  }
  await auth.logout()
  showSuccessToast('已退出')
  await router.replace('/login')
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <header class="mb-3 flex items-start justify-between">
      <div>
        <h1 class="text-display font-extrabold tracking-tight text-ink">我的</h1>
      </div>
      <button type="button" class="topbtn" @click="router.push('/profile/edit')">
        <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
          <circle cx="12" cy="12" r="3" />
          <path d="M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M19.1 4.9L17 7M7 17l-2.1 2.1" />
        </svg>
      </button>
    </header>

    <!-- 个人名片 -->
    <section class="hero-card mb-3">
      <div class="flex items-center gap-3.5">
        <van-image
          round
          width="58"
          height="58"
          :src="ossUrl(profile?.avatarPath) || ''"
          fit="cover"
          class="hero-avatar"
        >
          <template #error>
            <div class="hero-avatar-fallback">{{ (profile?.nickname || '?').slice(0, 1) }}</div>
          </template>
        </van-image>
        <div class="min-w-0">
          <p class="truncate text-[18px] font-extrabold text-white">{{ profile?.nickname || '加载中…' }}</p>
          <p class="mt-0.5 truncate text-meta text-white/85">
            {{ profile?.signature || '记录生活的第 ' + (profile?.diaryCount ?? 0) + ' 天' }}
          </p>
        </div>
      </div>
      <button type="button" class="card-link" @click="router.push('/profile/card')">
        个人名片 ↗
      </button>
    </section>

    <!-- 统计 -->
    <section class="mb-3 grid grid-cols-3 rounded-large border border-line bg-surface py-3.5 text-center">
      <div>
        <p class="text-title font-extrabold text-primary">{{ profile?.diaryCount ?? 0 }}</p>
        <p class="mt-0.5 text-meta text-ink-3">日记</p>
      </div>
      <div>
        <p class="text-title font-extrabold text-success">{{ checkinDays }}</p>
        <p class="mt-0.5 text-meta text-ink-3">打卡</p>
      </div>
      <div>
        <p class="text-title font-extrabold text-warning">{{ medalCount }}</p>
        <p class="mt-0.5 text-meta text-ink-3">勋章</p>
      </div>
    </section>

    <!-- 记录 -->
    <section class="group mb-3">
      <p class="group-title">记录</p>
      <button
        v-for="entry in recordEntries"
        :key="entry.path"
        type="button"
        class="group-row"
        @click="router.push(entry.path)"
      >
        <span class="tint-box" :style="{ background: `var(--tint-${entry.tone})` }">
          <svg viewBox="0 0 24 24"><path :d="icons[entry.icon]" /></svg>
        </span>
        <span class="group-label">{{ entry.label }}</span>
        <span class="group-chev">›</span>
      </button>
    </section>

    <!-- 设置 -->
    <section class="group mb-3">
      <p class="group-title">设置</p>
      <button
        v-for="entry in settingEntries"
        :key="entry.path"
        type="button"
        class="group-row"
        @click="router.push(entry.path)"
      >
        <span class="tint-box" :style="{ background: `var(--tint-${entry.tone})` }">
          <svg viewBox="0 0 24 24"><path :d="icons[entry.icon]" /></svg>
        </span>
        <span class="group-label">{{ entry.label }}</span>
        <span v-if="entry.badge && unread > 0" class="badge">{{ unread }}</span>
        <span class="group-chev">›</span>
      </button>
    </section>

    <button type="button" class="mb-2 w-full rounded-large border border-line bg-surface py-3.5 text-body font-bold text-danger" @click="onLogout">
      退出登录
    </button>
  </div>
</template>

<style scoped>
.topbtn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  box-shadow: 0 2px 8px rgb(26 26 34 / 5%);
  cursor: pointer;
}

.topbtn svg {
  width: 19px;
  height: 19px;
  fill: none;
  stroke: var(--color-ink-2);
  stroke-width: 1.8;
}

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

.hero-avatar {
  position: relative;
  z-index: 2;
  background: rgb(255 255 255 / 25%);
}

.hero-avatar-fallback {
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

.group {
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.group-title {
  padding: 14px 16px 6px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.3px;
  color: var(--color-ink-3);
}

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

.group-row:last-child {
  border-bottom: none;
}

.tint-box {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 10px;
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

.group-label {
  flex: 1;
  min-width: 0;
  font-size: 15px;
  font-weight: 600;
  text-align: left;
  color: var(--color-ink);
}

.group-chev {
  color: #c5c9d3;
  font-size: 17px;
}

.badge {
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: var(--color-danger);
  border-radius: 9px;
}
</style>

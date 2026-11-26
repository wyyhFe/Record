<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useLedgerSheet } from '@/composables/useLedgerSheet'

const route = useRoute()
const router = useRouter()
const { openLedgerSheet } = useLedgerSheet()

type TabItem = { name: string; label: string; path: string; paths: string[] }

const items: TabItem[] = [
  {
    name: 'home',
    label: '首页',
    path: '/',
    paths: ['M3 10.5L12 3l9 7.5', 'M5 9.5V21h14V9.5', 'M9 21v-6h6v6']
  },
  {
    name: 'diary',
    label: '日记',
    path: '/diary',
    paths: ['M5 4h11a2 2 0 0 1 2 2v14H7a2 2 0 0 1-2-2z', 'M5 4v14a2 2 0 0 0 2 2', 'M9 8h5']
  },
  {
    name: 'checkin',
    label: '打卡',
    path: '/checkin',
    paths: ['M12 3l2.4 5.4L20 9l-4 4 .9 5.8L12 16.4 7.1 18.8 8 13 4 9l5.6-.6z']
  },
  {
    name: 'profile',
    label: '我的',
    path: '/profile',
    paths: ['M12 4a4 4 0 1 1 0 8 4 4 0 0 1 0-8z', 'M4 21c0-4 3.6-6 8-6s8 2 8 6']
  }
]

const activePath = computed(() => items.find((item) => item.path === route.path)?.path ?? '')

const showQuickActions = ref(false)

const quickActions = [
  { name: '写日记', subname: '记录今天', emoji: '📝', path: '/diary/edit' },
  { name: '记一笔', subname: '收支流水', emoji: '💰', path: '__ledger_sheet__' },
  { name: '看看勋章', subname: '打卡成就', emoji: '🏅', path: '/checkin/medals' }
]

function go(path: string): void {
  void router.push(path)
}

function onQuickAction(path: string): void {
  showQuickActions.value = false
  // 记一笔：在当前页面之上弹出全局记账弹窗，不跳转路由（保留底层页面层级）
  if (path === '__ledger_sheet__') {
    openLedgerSheet()
    return
  }
  go(path)
}
</script>

<template>
  <div class="tabbar">
    <nav class="pill">
      <button
        v-for="item in items.slice(0, 2)"
        :key="item.name"
        type="button"
        class="tab"
        :class="{ 'tab--active': activePath === item.path }"
        @click="go(item.path)"
      >
        <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
          <path v-for="(d, i) in item.paths" :key="i" :d="d" />
        </svg>
        <span class="tl">{{ item.label }}</span>
      </button>

      <div class="tab tab--fab">
        <button type="button" class="fab" aria-label="快速记录" @click="showQuickActions = true">
          <svg viewBox="0 0 24 24" stroke-linecap="round">
            <path d="M12 5v14M5 12h14" />
          </svg>
        </button>
      </div>

      <button
        v-for="item in items.slice(2)"
        :key="item.name"
        type="button"
        class="tab"
        :class="{ 'tab--active': activePath === item.path }"
        @click="go(item.path)"
      >
        <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
          <path v-for="(d, i) in item.paths" :key="i" :d="d" />
        </svg>
        <span class="tl">{{ item.label }}</span>
      </button>
    </nav>

    <van-action-sheet
      v-model:show="showQuickActions"
      :actions="quickActions"
      cancel-text="取消"
      round
      teleport="body"
      close-on-click-action
      @select="(action: { path: string }) => onQuickAction(action.path)"
    />
  </div>
</template>

<style scoped>
.tabbar {
  position: fixed;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 20;
  padding: 10px 21px calc(12px + env(safe-area-inset-bottom));
  pointer-events: none;
}

.pill {
  position: relative;
  display: flex;
  align-items: center;
  height: 64px;
  padding: 5px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 34px;
  box-shadow: 0 8px 30px rgb(26 26 34 / 10%);
  pointer-events: auto;
}

.tab {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  height: 54px;
  border: none;
  border-radius: 28px;
  background: transparent;
  color: var(--color-ink-3);
  cursor: pointer;
  transition: color 150ms;
}

.tab svg {
  width: 22px;
  height: 22px;
  fill: none;
  stroke: currentcolor;
  stroke-width: 1.8;
}

.tab .tl {
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.3px;
}

.tab--active {
  color: var(--color-primary);
}

.tab--fab {
  flex: 0 0 64px;
  position: relative;
  pointer-events: none;
}

.fab {
  position: absolute;
  top: -18px;
  left: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border: 4px solid var(--color-page);
  border-radius: 50%;
  background: var(--primary-gradient);
  box-shadow: 0 8px 20px rgb(79 70 229 / 40%);
  transform: translateX(-50%);
  cursor: pointer;
  pointer-events: auto;
  transition: transform 150ms;
}

.fab:active {
  transform: translateX(-50%) scale(0.94);
}

.fab svg {
  width: 24px;
  height: 24px;
  fill: none;
  stroke: #fff;
  stroke-width: 2.4;
}
</style>

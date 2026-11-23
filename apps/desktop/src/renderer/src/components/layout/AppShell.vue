<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import LineIcon from '@/components/ui/LineIcon.vue'

const route = useRoute()
const router = useRouter()

interface NavItem {
  name: string
  label: string
  path: string
  icon: string
}

/** 侧边栏 8 项（含底部设置），对应设计稿 _shell.html nav */
const navItems: NavItem[] = [
  { name: 'home', label: '首页', path: '/', icon: 'home' },
  { name: 'diary', label: '日记', path: '/diary', icon: 'diary' },
  { name: 'ledger', label: '记账', path: '/ledger', icon: 'ledger' },
  { name: 'checkin', label: '打卡', path: '/checkin', icon: 'checkin' },
  { name: 'memorial', label: '纪念日', path: '/memorial', icon: 'memorial' },
  { name: 'discover', label: '大厅', path: '/discover', icon: 'discover' },
  { name: 'me', label: '我的', path: '/profile', icon: 'me' }
]

/** 主区菜单直达路径（这些页不显示返回键）；其余子页（/diary/edit、/profile/*、/account/* 等）显示返回键 */
const mainMenuPaths = ['/', '/diary', '/ledger', '/checkin', '/memorial', '/discover', '/profile', '/setting']

/** 当前激活 nav（按路径前缀匹配，未命中则空） */
const active = computed(() => {
  const path = route.path
  if (path === '/') return 'home'
  for (const item of navItems) {
    if (item.path !== '/' && path.startsWith(item.path)) {
      return item.name
    }
  }
  return ''
})

/** 侧边栏收起状态：true=窄图标栏，false=宽文字栏。持久化 localStorage（默认展开）。 */
const appMenuOpen = ref(false)

const collapsed = ref(localStorage.getItem('shell:sidebar') === 'collapsed')

/** 非主菜单页（diary/edit、profile/*、account/* 等子页）显示返回键 */
const showBack = computed(() => !mainMenuPaths.includes(route.path))

function goBack(): void {
  if (window.history.length > 1) {
    router.back()
  } else {
    void router.push('/')
  }
}

function go(path: string): void {
  appMenuOpen.value = false
  void router.push(path)
}

function toggleSidebar() {
  collapsed.value = !collapsed.value
  localStorage.setItem('shell:sidebar', collapsed.value ? 'collapsed' : 'expanded')
}
</script>

<template>
  <div class="window">
    <!-- 标题栏 44px：整条可拖动窗口（-webkit-app-region: drag），右侧为系统原生按钮留白 -->
    <header class="titlebar">
      <button v-if="showBack" type="button" class="back-btn" title="返回" @click="goBack">
        <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M19 12H5" />
          <path d="m12 19-7-7 7-7" />
        </svg>
      </button>
      <button type="button" class="collapse-btn" :title="collapsed ? '展开侧边栏' : '收起侧边栏'" @click="toggleSidebar">
        <svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <rect x="3" y="4" width="18" height="16" rx="2" />
          <path v-if="collapsed" d="M9 4v16" />
          <path v-else d="M9 4v16M15 4v16" />
        </svg>
      </button>

      <div class="brand">
        <div class="brand-logo">L</div>
        <span class="brand-name">Life Record</span>
        <button type="button" class="app-switch" title="应用菜单" @click="appMenuOpen = !appMenuOpen">
          <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M6 9l6 6 6-6" />
          </svg>
        </button>
        <transition name="fade">
          <div v-if="appMenuOpen" class="app-menu">
            <button type="button" class="app-menu-item" @click="go('/')">🏠 首页</button>
            <button type="button" class="app-menu-item" @click="go('/diary')">📔 我的日记</button>
            <button type="button" class="app-menu-item" @click="go('/ledger')">💴 记账</button>
            <button type="button" class="app-menu-item" @click="go('/checkin')">✅ 打卡</button>
            <button type="button" class="app-menu-item" @click="go('/memorial')">💝 纪念日</button>
            <button type="button" class="app-menu-item" @click="go('/discover')">🌐 大厅</button>
            <button type="button" class="app-menu-item" @click="go('/profile')">👤 我的</button>
            <div class="app-menu-sep" />
            <button type="button" class="app-menu-item" @click="go('/setting')">⚙️ 设置</button>
          </div>
        </transition>
      </div>

    </header>

    <div class="shell">
      <!-- 左侧侧边栏：展开 208px（图标+文字）/ 收起 68px（纯图标），宽度过渡动画 -->
      <nav class="sidebar" :class="{ collapsed }">
        <RouterLink
          v-for="item in navItems"
          :key="item.name"
          :to="item.path"
          class="nav-btn"
          :class="{ active: active === item.name }"
          :title="collapsed ? item.label : undefined"
        >
          <LineIcon :name="item.icon" />
          <span v-show="!collapsed">{{ item.label }}</span>
        </RouterLink>
        <div class="nav-spacer" />
        <RouterLink to="/setting" class="nav-btn" :class="{ active: active === 'setting' }" :title="collapsed ? '设置' : undefined">
          <LineIcon name="setting" />
          <span v-show="!collapsed">设置</span>
        </RouterLink>
      </nav>

      <!-- 内容区 -->
      <main class="content">
        <transition name="fade" mode="out-in"><RouterView /></transition>
      </main>
    </div>
  </div>
</template>

<style scoped>
.window {
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
  background:
    radial-gradient(1200px 500px at 0% -10%, rgb(99 102 241 / 6%), transparent 60%),
    var(--color-page);
}

/* ===== 标题栏（可拖动窗口） ===== */
.titlebar {
  position: relative;
  display: flex;
  flex: none;
  align-items: center;
  gap: 12px;
  height: 44px;
  padding: 0 16px;
  padding-right: 150px; /* 系统原生按钮留白 */
  background: #ffffff;
  border-bottom: 1px solid rgb(26 26 34 / 6%);
  -webkit-app-region: drag; /* 标准窗口拖动 */
  user-select: none;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand-logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  font-size: 14px;
  font-weight: 800;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #a855f7);
  border-radius: 8px;
  box-shadow: 0 4px 12px rgb(99 102 241 / 35%);
}

.brand-name {
  font-size: 13px;
  font-weight: 800;
  color: #1a1a22;
  letter-spacing: -0.2px;
}

.brand-tag {
  padding-left: 12px;
  font-size: 12px;
  color: rgb(26 26 34 / 40%);
  border-left: 1px solid rgb(26 26 34 / 8%);
}

/* 收起/展开按钮（标题栏右侧，no-drag 才能点击） */
.back-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 30px;
  height: 30px;
  margin-left: 8px;
  padding: 0;
  color: rgb(26 26 34 / 45%);
  background: transparent;
  border: none;
  border-radius: 6px;
  cursor: pointer;
  -webkit-app-region: no-drag;
  transition: color 120ms, background 120ms;
}

.back-btn:hover {
  color: rgb(26 26 34 / 75%);
  background: rgb(26 26 34 / 5%);
}

.collapse-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  margin-left: 0;
  color: rgb(26 26 34 / 45%);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 8px;
  transition:
    color 150ms ease,
    background 150ms ease;
  -webkit-app-region: no-drag;
}

.app-switch {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  margin-left: 2px;
  color: rgb(26 26 34 / 35%);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 8px;
  transition: color 150ms ease, background 150ms ease;
  -webkit-app-region: no-drag;
}

.app-switch:hover {
  color: #4f46e5;
  background: rgb(99 102 241 / 10%);
}

.app-menu {
  position: absolute;
  top: 44px;
  left: 108px;
  z-index: 100;
  display: flex;
  flex-direction: column;
  gap: 2px;
  width: 180px;
  padding: 8px;
  background: rgb(255 255 255 / 92%);
  border: 1px solid rgb(26 26 34 / 8%);
  border-radius: 14px;
  box-shadow: 0 18px 48px rgb(26 26 34 / 14%);
  backdrop-filter: blur(16px);
  -webkit-app-region: no-drag;
}

.app-menu-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 12px;
  font-size: 13px;
  font-weight: 600;
  color: rgb(26 26 34 / 65%);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 9px;
  transition: background 120ms ease, color 120ms ease;
}

.app-menu-item:hover {
  color: #4f46e5;
  background: rgb(99 102 241 / 8%);
}

.app-menu-sep {
  height: 1px;
  margin: 4px 6px;
  background: rgb(26 26 34 / 8%);
}

.collapse-btn:hover {
  color: #4f46e5;
  background: rgb(99 102 241 / 10%);
}

/* ===== 外壳 ===== */
.shell {
  display: flex;
  flex: 1;
  min-height: 0;
}

/* ===== 侧边栏 ===== */
/* 展开态：宽 208px，图标+文字（默认） */
.sidebar {
  display: flex;
  flex: none;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  width: 208px;
  padding: 16px 0;
  background: rgb(255 255 255 / 55%);
  border-right: 1px solid rgb(26 26 34 / 6%);
  transition: width 220ms cubic-bezier(0.4, 0, 0.2, 1);
  overflow: hidden;
}

/* 收起态：窄 68px，纯图标 + hover tooltip */
.sidebar.collapsed {
  width: 68px;
}

.nav-btn {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 12px;
  width: 176px;
  height: 42px;
  padding: 0 14px;
  font-size: 13px;
  font-weight: 600;
  color: rgb(26 26 34 / 45%);
  text-decoration: none;
  border-radius: 12px;
  transition:
    color 150ms ease,
    background 150ms ease,
    transform 150ms ease;
}

/* 收起态：居中图标 */
.sidebar.collapsed .nav-btn {
  flex-direction: column;
  gap: 4px;
  width: 48px;
  height: 48px;
  padding: 0;
  font-size: 10px;
}

.nav-btn:hover {
  color: rgb(26 26 34 / 75%);
  background: rgb(99 102 241 / 8%);
}

.nav-btn.active {
  color: #4f46e5;
  background: linear-gradient(135deg, rgb(99 102 241 / 14%), rgb(168 85 247 / 10%));
  box-shadow: inset 0 0 0 1px rgb(99 102 241 / 18%);
}

.nav-btn:active {
  transform: scale(0.96);
}

.nav-btn :deep(svg) {
  width: 21px;
  height: 21px;
  flex: none;
}

.nav-spacer {
  flex: 1;
}

/* ===== 内容区 ===== */
.content {
  flex: 1;
  min-width: 0;
  padding: 26px 30px;
  overflow-y: auto;
}
</style>

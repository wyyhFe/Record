import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

import { tokenStorage } from '@/utils/token-storage'

/**
 * lifeRecord-web 路由图（31 条，对应 docs/h5-refactor/01-改动清单.md §4.3）
 *
 * 结构：
 *   /login /register /forgot            —— 公共认证（手机号+密码）
 *   /auth/callback /auth/reset-password —— OAuth 回跳 / 找回密码重置（后端 302 落点）
 *   /account/*                          —— 已登录账号管理（绑定/设备/安全）
 *   / + /diary + /checkin + /profile    —— tabBar 四页
 *   其余业务页                           —— 日记/记账/打卡/纪念/回忆/大厅/通知/AI
 *
 * 页面迁移进度：组件仍指向 wip.vue 的路由 = 待开发（C 阶段逐页落盘时替换 import）。
 */
const routes: RouteRecordRaw[] = [
  // ==================== 认证（公共） ====================
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/login/index.vue'),
    meta: { public: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/register/index.vue'),
    meta: { public: true, title: '注册账号' }
  },
  {
    path: '/forgot',
    name: 'forgot',
    component: () => import('@/views/auth/forgot/index.vue'),
    meta: { public: true, title: '找回密码' }
  },
  {
    // OAuth 三意图（LOGIN/BIND/RESET_PASSWORD）回调的 query 都落在这页解析
    path: '/auth/callback',
    name: 'oauth-callback',
    component: () => import('@/views/auth/callback/index.vue'),
    meta: { public: true, title: '登录中' }
  },
  {
    // 找回密码第三步：?resetToken= 承接页
    path: '/auth/reset-password',
    name: 'reset-password',
    component: () => import('@/views/auth/reset-password/index.vue'),
    meta: { public: true, title: '设置新密码' }
  },

  // ==================== 账号管理（需登录） ====================
  {
    path: '/account/identities',
    name: 'identities',
    component: () => import('@/views/account/identities/index.vue'),
    meta: { title: '账号绑定' }
  },
  {
    path: '/account/devices',
    name: 'devices',
    component: () => import('@/views/account/devices/index.vue'),
    meta: { title: '登录设备' }
  },
  {
    path: '/account/security',
    name: 'account-security',
    component: () => import('@/views/account/security/index.vue'),
    meta: { title: '账号与安全' }
  },

  // ==================== tabBar 四页 ====================
  { path: '/', name: 'home', component: () => import('@/views/home/index.vue'), meta: { tabbar: true } },
  {
    path: '/diary',
    name: 'diary',
    component: () => import('@/views/diary/index.vue'),
    meta: { title: '我的日记', tabbar: true }
  },
  {
    path: '/checkin',
    name: 'checkin',
    component: () => import('@/views/checkin/index.vue'),
    meta: { title: '打卡', tabbar: true }
  },
  {
    path: '/profile',
    name: 'profile',
    component: () => import('@/views/profile/index.vue'),
    meta: { title: '我的', tabbar: true }
  },

  // ==================== 日记 ====================
  {
    path: '/diary/edit',
    name: 'diary-edit',
    component: () => import('@/views/diary/edit/index.vue'),
    meta: { title: '写日记' }
  },
  {
    path: '/diary/detail/:id',
    name: 'diary-detail',
    component: () => import('@/views/diary/detail/index.vue'),
    meta: { title: '日记详情' }
  },

  // ==================== 记账 ====================
  {
    path: '/ledger',
    name: 'ledger',
    component: () => import('@/views/ledger/index.vue'),
    meta: { title: '记账' }
  },
  {
    path: '/ledger/books',
    name: 'ledger-books',
    component: () => import('@/views/ledger/books/index.vue'),
    meta: { title: '账本管理' }
  },
  {
    path: '/ledger/monthly',
    name: 'ledger-monthly',
    component: () => import('@/views/ledger/monthly/index.vue'),
    meta: { title: '月度账单' }
  },

  // ==================== 打卡 ====================
  {
    path: '/checkin/edit',
    name: 'checkin-edit',
    component: () => import('@/views/checkin/edit/index.vue'),
    meta: { title: '新建打卡任务' }
  },
  {
    path: '/checkin/history',
    name: 'checkin-history',
    component: () => import('@/views/checkin/history/index.vue'),
    meta: { title: '打卡记录' }
  },
  {
    path: '/checkin/medals',
    name: 'checkin-medals',
    component: () => import('@/views/checkin/medals/index.vue'),
    meta: { title: '我的勋章' }
  },

  // ==================== 纪念日 / 回忆 ====================
  {
    path: '/memorial',
    name: 'memorial',
    component: () => import('@/views/memorial/index.vue'),
    meta: { title: '纪念日' }
  },
  {
    path: '/memorial/edit',
    name: 'memorial-edit',
    component: () => import('@/views/memorial/edit/index.vue'),
    meta: { title: '纪念日设置' }
  },
  {
    path: '/memory',
    name: 'memory',
    component: () => import('@/views/memory/index.vue'),
    meta: { title: '那年今日' }
  },
  {
    path: '/map',
    name: 'map',
    component: () => import('@/views/map/index.vue'),
    meta: { title: '我的足迹' }
  },

  // ==================== 大厅（公开日记） ====================
  {
    path: '/discover',
    name: 'discover',
    component: () => import('@/views/discover/index.vue'),
    meta: { title: '大厅' }
  },
  {
    path: '/discover/user-profile/:id',
    name: 'discover-user-profile',
    component: () => import('@/views/discover/user-profile/index.vue'),
    // 名片二维码/分享链接会直达这里，未登录也要能看公开主页
    meta: { public: true, title: 'TA 的主页' }
  },

  // ==================== 个人中心 ====================
  {
    path: '/profile/edit',
    name: 'profile-edit',
    component: () => import('@/views/profile/edit/index.vue'),
    meta: { title: '编辑资料' }
  },
  {
    path: '/profile/reminder',
    name: 'profile-reminder',
    component: () => import('@/views/profile/reminder/index.vue'),
    meta: { title: '提醒设置' }
  },
  {
    path: '/profile/recycle',
    name: 'profile-recycle',
    component: () => import('@/views/profile/recycle/index.vue'),
    meta: { title: '回收站' }
  },
  {
    path: '/profile/tags',
    name: 'profile-tags',
    component: () => import('@/views/profile/tags/index.vue'),
    meta: { title: '标签管理' }
  },
  {
    path: '/profile/card',
    name: 'profile-card',
    component: () => import('@/views/profile/card/index.vue'),
    meta: { title: '个人名片' }
  },

  // ==================== 通知中心（reminder v2 站内信） ====================
  {
    path: '/notifications',
    name: 'notifications',
    component: () => import('@/views/notifications/index.vue'),
    meta: { title: '通知中心' }
  },

  // ==================== AI ====================
  {
    path: '/ai',
    name: 'ai',
    component: () => import('@/views/ai/index.vue'),
    meta: { title: 'AI 助手' }
  },
  {
    path: '/ai/bill-analysis',
    name: 'ai-bill-analysis',
    component: () => import('@/views/ai/bill-analysis/index.vue'),
    meta: { title: 'AI 账单分析' }
  },
  {
    path: '/ai/bill-analysis/detail/:id',
    name: 'ai-bill-analysis-detail',
    component: () => import('@/views/ai/bill-analysis/detail.vue'),
    meta: { title: '分析详情' }
  },
  {
    path: '/ai/life-report',
    name: 'ai-life-report',
    component: () => import('@/views/ai/life-report/index.vue'),
    meta: { title: '生活周报' }
  },
  {
    path: '/ai/life-report/:id',
    name: 'ai-life-report-detail',
    component: () => import('@/views/ai/life-report/detail.vue'),
    meta: { title: '生活回顾' }
  },
  {
    path: '/ai/model-settings',
    name: 'ai-model-settings',
    component: () => import('@/views/ai/model-settings/index.vue'),
    meta: { title: '模型设置' }
  },

  // ==================== 兜底 ====================
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/not-found.vue'),
    meta: { public: true, title: '页面不存在' }
  }
]

export const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes
})

router.beforeEach((to) => {
  const isPublic = to.meta.public === true

  // 已登录访问登录页 → 直接回首页
  if (to.name === 'login' && tokenStorage.getAccessToken()) {
    return { name: 'home' }
  }

  if (!isPublic && !tokenStorage.getAccessToken()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

router.afterEach((to) => {
  const title = to.meta.title
  document.title = typeof title === 'string' ? `${title} · Life Record` : 'Life Record'
})

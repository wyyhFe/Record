<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Setting, User } from "@element-plus/icons-vue";
import { useUserStoreHook } from "@/store/modules/user";
import { usePermissionStoreHook } from "@/store/modules/permission";
import { useShellStoreHook } from "@/store/modules/shell";
import { useLoggedIn } from "@/composables/useLoggedIn";
import LrIcon from "@/components/lr/LrIcon.vue";
import NotificationBell from "@/layout/components/lay-notice/index.vue";
import ThemeModeToggle from "@/components/lr/ThemeModeToggle.vue";
import UserMenu from "@/layout/components/lay-notice/UserMenu.vue";
import LoginDialog from "@/components/lr/LoginDialog.vue";
import ThemeDrawer from "@/layout/components/lay-setting/index.vue";
import MenuSearch from "@/layout/components/lay-search/index.vue";
import AppFooter from "@/layout/components/lay-footer/index.vue";
import LayAiAssistant from "@/layout/components/lay-ai/index.vue";

defineOptions({ name: "UserShell" });

const route = useRoute();
const router = useRouter();
const userStore = useUserStoreHook();
const permissionStore = usePermissionStoreHook();
const shellStore = useShellStoreHook();
const siteName = "记录馆";
const brandMark = "记";

const loggedIn = useLoggedIn();
const canSwitchAdmin = computed(
  () => loggedIn.value && userStore.roles.includes("admin")
);
const loginVisible = ref(false);
const themeVisible = ref(false);
/** 发现页自己带页脚，壳层不再重复渲染；足迹页要占满一屏，也不挂页脚 */
const showFooter = computed(
  () => !route.path.startsWith("/explore") && route.path !== "/me/footprint"
);

/**
 * 右上角账号胶囊只在一级页面（列表、首页等）显示；
 * 进入详情 / 编辑这类二级页面时隐藏，把页面顶部空间让给内容。
 */
const showAccountCapsule = computed(
  () => !/\/(detail|edit)(\/|$)/.test(route.path)
);

/** AI 整页本身已经是聊天界面，不再叠一个悬浮球 */
const showAiAssistant = computed(
  () => loggedIn.value && route.path !== "/me/ai"
);

const navItems = computed<any[]>(() => {
  const discover = { path: "/explore", title: "发现", icon: "ep:compass" };
  if (!loggedIn.value) return [discover];
  // AI 助手是右下角常驻悬浮窗、消息中心走账号胶囊里的通知铃，都不占侧栏位置
  const railHidden = new Set(["/me/ai", "/me/notifications"]);
  const userMenus = (permissionStore.wholeMenus ?? []).filter(
    (item: any) =>
      item.meta?.layout === "user" &&
      item.meta?.showLink !== false &&
      !railHidden.has(item.path)
  );
  return [discover, ...userMenus];
});

const homePath = computed(() => {
  if (!loggedIn.value) return "/explore";
  return (
    navItems.value.find(item => item.path !== "/explore")?.path || "/me/home"
  );
});

function isActive(path?: string) {
  if (!path) return false;
  return route.path === path || route.path.startsWith(`${path}/`);
}

function openLogin() {
  loginVisible.value = true;
}

function switchToAdmin() {
  shellStore.setMode("admin");
  router.push("/dashboard");
}

watch(
  () => route.query.login,
  value => {
    if (value === "1" && !loggedIn.value) loginVisible.value = true;
  },
  { immediate: true }
);

watch(loginVisible, value => {
  if (!value && route.query.login && !loggedIn.value) {
    router.replace({
      path: route.path,
      query: { ...route.query, login: undefined }
    });
  }
});
</script>

<template>
  <div class="app-user uc-shell">
    <aside class="uc-rail" aria-label="我的记录">
      <router-link :to="homePath" class="uc-rail-brand" :aria-label="siteName">
        <span class="lr-mark">{{ brandMark }}</span>
      </router-link>

      <nav class="uc-rail-nav">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="uc-rail-item"
          :class="{ 'is-active': isActive(item.path) }"
        >
          <span class="uc-rail-icon">
            <LrIcon :name="item.meta?.icon || item.icon" :size="18" />
          </span>
          <span class="uc-rail-label">
            {{ item.meta?.title || item.title }}
          </span>
        </router-link>
      </nav>

      <div class="uc-rail-foot">{{ siteName }}</div>
    </aside>

    <div class="uc-main">
      <!-- 详情/编辑这类二级页面不挂右上角胶囊，只在列表等主页面展示 -->
      <div v-if="showAccountCapsule" class="uc-account">
        <MenuSearch mode="user" trigger-class="uc-icon-btn" />
        <button
          class="uc-icon-btn"
          type="button"
          aria-label="外观设置"
          @click="themeVisible = true"
        >
          <el-icon :size="15"><Setting /></el-icon>
        </button>
        <template v-if="!loggedIn">
          <button class="uc-login-btn" type="button" @click="openLogin">
            <el-icon :size="14"><User /></el-icon>
            登录
          </button>
        </template>
        <template v-else>
          <button
            v-if="canSwitchAdmin"
            class="uc-admin-btn"
            type="button"
            @click="switchToAdmin"
          >
            <el-icon :size="14"><Setting /></el-icon>
            管理台
          </button>
          <ThemeModeToggle small />
          <NotificationBell />
          <UserMenu mode="user" />
        </template>
      </div>

      <main class="uc-main-inner">
        <slot />
        <AppFooter v-if="showFooter" />
      </main>
    </div>

    <LayAiAssistant v-if="showAiAssistant" />
    <LoginDialog v-model="loginVisible" />
    <ThemeDrawer v-model="themeVisible" />
  </div>
</template>

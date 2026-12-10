<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Setting, User } from "@element-plus/icons-vue";
import { useUserStoreHook } from "@/store/modules/user";
import { usePermissionStoreHook } from "@/store/modules/permission";
import { useShellStoreHook } from "@/store/modules/shell";
import { useSiteConfigStore } from "@/store/modules/siteConfig";
import { useLoggedIn } from "@/composables/useLoggedIn";
import { transformI18n } from "@/plugins/i18n";
import LrIcon from "@/components/lr/LrIcon.vue";
import NotificationBell from "@/layout/shared/NotificationBell.vue";
import UserMenu from "@/layout/shared/UserMenu.vue";
import LoginDialog from "@/components/lr/LoginDialog.vue";
import ThemeDrawer from "@/components/lr/ThemeDrawer.vue";
import MenuSearch from "@/components/lr/MenuSearch.vue";
import AppFooter from "@/layout/shared/AppFooter.vue";

defineOptions({ name: "UserShell" });

const route = useRoute();
const router = useRouter();
const userStore = useUserStoreHook();
const permissionStore = usePermissionStoreHook();
const shellStore = useShellStoreHook();
const siteConfig = useSiteConfigStore();
const siteName = computed(() => siteConfig.pick("site.name", "记录馆"));
const brandMark = computed(() => siteConfig.pick("site.brandMark", "记"));

const loggedIn = useLoggedIn();
const canSwitchAdmin = computed(
  () => loggedIn.value && userStore.roles.includes("admin")
);
const loginVisible = ref(false);
const themeVisible = ref(false);
/** 发现页自己带页脚，壳层不再重复渲染 */
const showFooter = computed(() => !route.path.startsWith("/explore"));

const navItems = computed<any[]>(() => {
  const discover = { path: "/explore", title: "发现", icon: "ep:compass" };
  if (!loggedIn.value) return [discover];
  const userMenus = (permissionStore.wholeMenus ?? []).filter(
    (item: any) => item.meta?.layout === "user" && item.meta?.showLink !== false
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
            {{ transformI18n(item.meta?.title || item.title) }}
          </span>
        </router-link>
      </nav>

      <div class="uc-rail-foot">{{ siteName }}</div>
    </aside>

    <div class="uc-main">
      <div class="uc-account">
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
          <NotificationBell />
          <UserMenu mode="user" />
        </template>
      </div>

      <main class="uc-main-inner">
        <slot />
        <AppFooter v-if="showFooter" />
      </main>
    </div>

    <LoginDialog v-model="loginVisible" />
    <ThemeDrawer v-model="themeVisible" />
  </div>
</template>

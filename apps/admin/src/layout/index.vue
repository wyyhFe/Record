<script setup lang="ts">
// 注册本地图标（兼容仍在使用 iconify 离线图标的旧组件）
import "@/components/ReIcon/src/offlineIcon";
import { computed, watch } from "vue";
import { useRoute } from "vue-router";
import AdminShell from "./admin/AdminShell.vue";
import UserShell from "./user/UserShell.vue";
import { useUserStoreHook } from "@/store/modules/user";
import { usePermissionStoreHook } from "@/store/modules/permission";
import { useMultiTagsStoreHook } from "@/store/modules/multiTags";
import { hasAdminShell } from "@/utils/menu";

defineOptions({ name: "Layout" });

const route = useRoute();
const userStore = useUserStoreHook();
const permissionStore = usePermissionStoreHook();
const tagsStore = useMultiTagsStoreHook();

/**
 * 双形态：菜单 meta.layout 显式指定优先；否则按角色推断。
 * user 角色（以及无后台角色）使用 C 端排版；admin/editor 使用管理台排版。
 */
const isUserShell = computed(() => {
  const layout = (route.meta as any)?.layout;
  if (layout === "user") return true;
  if (layout === "admin") return false;
  return !hasAdminShell(userStore.roles);
});

const cachePageList = computed(() => permissionStore.cachePageList ?? []);

watch(
  () => route.fullPath,
  () => {
    const meta: any = route.meta ?? {};
    if (!meta.title || meta.showLink === false || meta.hiddenTag) return;
    if (!route.name) return;
    tagsStore.handleTags("push", {
      path: route.path,
      name: route.name,
      meta
    } as any);
  },
  { immediate: true }
);
</script>

<template>
  <component :is="isUserShell ? UserShell : AdminShell">
    <router-view v-slot="{ Component, route: current }">
      <transition name="lr-page" mode="out-in">
        <keep-alive :include="cachePageList">
          <component :is="Component" :key="current.path" />
        </keep-alive>
      </transition>
    </router-view>
  </component>
</template>

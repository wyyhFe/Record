<script setup lang="ts">
import { computed } from "vue";
import { useRoute } from "vue-router";
import { usePermissionStoreHook } from "@/store/modules/permission";
import { useAppStoreHook } from "@/store/modules/app";
import LayNavItem from "./LayNavItem.vue";

defineOptions({ name: "AdminSidebar" });

const props = withDefaults(
  defineProps<{ collapsed?: boolean; showLogo?: boolean }>(),
  { collapsed: false, showLogo: true }
);

const route = useRoute();
const permissionStore = usePermissionStoreHook();
const appStore = useAppStoreHook();

const siteName = "记录馆";
const tagline = "Life Record · 个人生活记录系统";
const brandMark = "记";

const adminMenus = computed<any[]>(() =>
  (permissionStore.wholeMenus ?? [])
    .filter(
      (item: any) =>
        item.meta?.layout !== "user" && item.meta?.showLink !== false
    )
    // 只有一个可见子项的目录（如「首页」→「仪表盘」）拍平，子项直接做一级菜单
    .flatMap((item: any) => {
      const kids = (item.children ?? []).filter(
        (child: any) => child.meta?.showLink !== false
      );
      if (kids.length === 1) {
        const only = kids[0];
        return [
          {
            ...only,
            meta: {
              ...only.meta,
              icon: only.meta?.icon ?? item.meta?.icon
            }
          }
        ];
      }
      return [item];
    })
);

/** 混合布局下只展示当前一级菜单的子项 */
const menus = computed<any[]>(() => {
  const all = adminMenus.value;
  if (appStore.layout !== "mix") return all;
  const active = all.find(
    (item: any) =>
      item.path === route.path || route.path.startsWith(`${item.path}/`)
  );
  if (!active) return all;
  const kids = (active.children ?? []).filter(
    (child: any) => child.meta?.showLink !== false
  );
  return kids.length ? kids : [active];
});
</script>

<template>
  <aside class="lr-rail" aria-label="管理台导航">
    <div v-if="props.showLogo" class="lr-brand">
      <div class="lr-mark">{{ brandMark }}</div>
      <div class="lr-brand-text">
        <div class="lr-brand-name">{{ siteName }}</div>
        <div class="lr-brand-sub">{{ tagline }}</div>
      </div>
    </div>

    <nav class="lr-nav">
      <LayNavItem
        v-for="item in menus"
        :key="item.path"
        :item="item"
        :collapsed="props.collapsed"
      />
      <div v-if="menus.length === 0" class="lr-nav-item" style="opacity: 0.5">
        <span class="lr-nav-label">暂无可用菜单</span>
      </div>
    </nav>

    <div class="lr-rail-foot">
      <span class="lr-dot" style="--dot-color: var(--lr-success)" />
      <span>生活记录 · 管理台</span>
    </div>
  </aside>
</template>

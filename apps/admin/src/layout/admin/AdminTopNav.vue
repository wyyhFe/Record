<script setup lang="ts">
import { computed } from "vue";
import { useRoute, useRouter } from "vue-router";
import { usePermissionStoreHook } from "@/store/modules/permission";
import { transformI18n } from "@/plugins/i18n";

defineOptions({ name: "AdminTopNav" });

const route = useRoute();
const router = useRouter();
const permissionStore = usePermissionStoreHook();

type Leaf = { path: string; title: string };

function leavesOf(item: any): Leaf[] {
  const out: Leaf[] = [];
  const walk = (node: any) => {
    if (!node || node.meta?.showLink === false) return;
    if (Array.isArray(node.children) && node.children.length) {
      node.children.forEach(walk);
      return;
    }
    if (node.path) {
      out.push({
        path: node.path,
        title: transformI18n(node.meta?.title ?? node.name ?? node.path)
      });
    }
  };
  walk(item);
  return out;
}

const navItems = computed(() =>
  (permissionStore.wholeMenus ?? [])
    .filter(
      (item: any) =>
        item.meta?.layout !== "user" && item.meta?.showLink !== false
    )
    .map((item: any) => ({
      path: item.path,
      title: transformI18n(item.meta?.title ?? item.name ?? item.path),
      leaves: leavesOf(item)
    }))
);

function isActive(item: { path: string }): boolean {
  if (item.path === "/") return route.path === "/";
  return route.path === item.path || route.path.startsWith(`${item.path}/`);
}

function go(path: string) {
  if (path && route.path !== path) router.push(path);
}
</script>

<template>
  <nav class="lr-topnav" aria-label="管理台横向导航">
    <template v-for="item in navItems" :key="item.path">
      <el-dropdown
        v-if="item.leaves.length > 1"
        trigger="hover"
        placement="bottom-start"
        @command="go"
      >
        <button
          class="lr-topnav-item"
          :class="{ 'is-active': isActive(item) }"
          type="button"
          @click="go(item.leaves[0]?.path ?? item.path)"
        >
          {{ item.title }}
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item
              v-for="leaf in item.leaves"
              :key="leaf.path"
              :command="leaf.path"
            >
              {{ leaf.title }}
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <button
        v-else
        class="lr-topnav-item"
        :class="{ 'is-active': isActive(item) }"
        type="button"
        @click="go(item.leaves[0]?.path ?? item.path)"
      >
        {{ item.title }}
      </button>
    </template>
  </nav>
</template>

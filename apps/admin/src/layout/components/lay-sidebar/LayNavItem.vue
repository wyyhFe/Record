<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowRight } from "@element-plus/icons-vue";
import { moduleColorOf } from "@/utils/moduleColor";
import LrNavIcon from "@/components/lr/LrNavIcon.vue";

defineOptions({ name: "AdminNavItem" });

const props = withDefaults(
  defineProps<{
    item: any;
    depth?: number;
    collapsed?: boolean;
  }>(),
  { depth: 0, collapsed: false }
);

const route = useRoute();
const router = useRouter();
const open = ref(false);

const children = computed<any[]>(() =>
  (props.item.children ?? []).filter(
    (child: any) => child.meta?.showLink !== false
  )
);
const isDirectory = computed(() => children.value.length > 0);
const title = computed(
  () => props.item.meta?.title ?? props.item.name ?? props.item.path
);
const active = computed(() => {
  if (isDirectory.value) {
    return containsPath(props.item, route.path);
  }
  return route.path === props.item.path;
});

function containsPath(item: any, path: string): boolean {
  if (item.path === path) return true;
  const kids = (item.children ?? []).filter(
    (child: any) => child.meta?.showLink !== false
  );
  return kids.some((child: any) => containsPath(child, path));
}

watch(
  active,
  value => {
    if (value) open.value = true;
  },
  { immediate: true }
);

function firstLeaf(item: any): string {
  const child = (item.children ?? []).find(
    (c: any) => c.meta?.showLink !== false
  );
  return child
    ? child.children?.length
      ? firstLeaf(child)
      : child.path
    : item.path;
}

function onDirectoryClick() {
  if (props.collapsed) {
    router.push(firstLeaf(props.item));
    return;
  }
  open.value = !open.value;
}
</script>

<template>
  <div>
    <div
      class="lr-nav-item"
      :class="{
        'is-active': isDirectory ? active && collapsed : active
      }"
      :style="{ '--dot-color': moduleColorOf(item.path) }"
      :title="collapsed ? title : undefined"
      @click="isDirectory ? onDirectoryClick() : undefined"
    >
      <template v-if="isDirectory">
        <span class="lr-nav-icon"
          ><LrNavIcon :name="item.meta?.icon" :size="17"
        /></span>
        <span class="lr-nav-label">{{ title }}</span>
        <el-icon class="lr-nav-chevron" :class="{ 'is-open': open }">
          <ArrowRight />
        </el-icon>
      </template>
      <router-link
        v-else
        :to="item.path"
        class="lr-row lr-gap-10"
        style="flex: 1; min-width: 0"
      >
        <span class="lr-nav-icon" :style="{ color: moduleColorOf(item.path) }">
          <LrNavIcon :name="item.meta?.icon" :size="17" />
        </span>
        <span class="lr-nav-label">{{ title }}</span>
      </router-link>
    </div>

    <div
      v-if="isDirectory && depth === 0"
      v-show="!collapsed && open"
      class="lr-nav-sub"
    >
      <AdminNavItem
        v-for="child in children"
        :key="child.path"
        :item="child"
        :depth="depth + 1"
      />
    </div>
  </div>
</template>

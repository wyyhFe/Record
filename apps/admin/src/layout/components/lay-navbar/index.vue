<script setup lang="ts">
import { computed, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import {
  ArrowDown,
  Fold,
  Expand,
  Setting,
  Switch as SwitchIcon
} from "@element-plus/icons-vue";
import { useUserStoreHook } from "@/store/modules/user";
import { useShellStoreHook } from "@/store/modules/shell";
import { firstMenuPath } from "@/utils/menu";
import { message } from "@/utils/message";
import { resolveImage } from "@/utils/image";
import NotificationBell from "@/layout/components/lay-notice/index.vue";
import ThemeModeToggle from "@/components/lr/ThemeModeToggle.vue";
import ThemeDrawer from "@/layout/components/lay-setting/index.vue";
import MenuSearch from "@/layout/components/lay-search/index.vue";
import EditProfileDialog from "@/components/lr/EditProfileDialog.vue";

defineOptions({ name: "AdminTopbar" });

const props = withDefaults(
  defineProps<{ collapsed?: boolean; showCollapse?: boolean }>(),
  { collapsed: false, showCollapse: true }
);
const emit = defineEmits<{ (e: "toggle"): void }>();

const route = useRoute();
const router = useRouter();
const userStore = useUserStoreHook();
const shellStore = useShellStoreHook();

const canSwitchShell = computed(() => userStore.roles.includes("admin"));
const themeVisible = ref(false);
const accountDialogVisible = ref(false);

function switchToUserShell() {
  const target = firstMenuPath("user");
  if (!target) {
    message("还没有可浏览的页面，请先在菜单里开启", {
      type: "warning"
    });
    return;
  }
  shellStore.setMode("user");
  router.push(target);
}

const crumbs = computed(() => {
  const list = route.matched.map(item => item.meta?.title).filter(Boolean);
  return list.length ? list : ["记录馆"];
});

const displayName = computed(
  () => userStore.nickname || userStore.username || "未登录"
);
const roleLabel = computed(() => {
  if (userStore.roles.includes("admin")) return "管理员";
  return "用户";
});
</script>

<template>
  <header class="lr-topbar">
    <button
      v-if="props.showCollapse"
      class="lr-icon-btn"
      type="button"
      aria-label="折叠导航"
      @click="emit('toggle')"
    >
      <el-icon :size="17">
        <Expand v-if="props.collapsed" />
        <Fold v-else />
      </el-icon>
    </button>

    <div class="lr-crumb">
      <template v-for="(crumb, index) in crumbs" :key="`${crumb}-${index}`">
        <span v-if="index > 0" style="opacity: 0.5">/</span>
        <b v-if="index === crumbs.length - 1">{{ crumb }}</b>
        <span v-else>{{ crumb }}</span>
      </template>
    </div>

    <div class="lr-top-actions">
      <MenuSearch mode="admin" />
      <el-tooltip v-if="canSwitchShell" content="浏览站点" placement="bottom">
        <button
          class="lr-icon-btn"
          type="button"
          aria-label="浏览站点"
          @click="switchToUserShell"
        >
          <el-icon :size="17"><SwitchIcon /></el-icon>
        </button>
      </el-tooltip>
      <el-tooltip content="外观设置" placement="bottom">
        <button
          class="lr-icon-btn"
          type="button"
          aria-label="外观设置"
          @click="themeVisible = true"
        >
          <el-icon :size="17"><Setting /></el-icon>
        </button>
      </el-tooltip>
      <ThemeModeToggle />
      <NotificationBell />
      <el-dropdown trigger="click" placement="bottom-end">
        <div class="lr-user-chip">
          <span class="lr-avatar">
            <img
              v-if="userStore.avatar"
              :src="resolveImage(userStore.avatar)"
              alt=""
            />
            <span v-else>{{ displayName.slice(0, 1) }}</span>
          </span>
          <span style="line-height: 1.25">
            <span style="display: block; font-size: 12.5px; font-weight: 600">
              {{ displayName }}
            </span>
            <span
              style="display: block; font-size: 10.5px; color: var(--lr-ink-3)"
            >
              {{ roleLabel }}
            </span>
          </span>
          <el-icon :size="12" style="color: var(--lr-ink-3)"
            ><ArrowDown
          /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item v-if="canSwitchShell" @click="switchToUserShell">
              浏览站点
            </el-dropdown-item>
            <el-dropdown-item @click="accountDialogVisible = true">
              账号设置
            </el-dropdown-item>
            <el-dropdown-item divided @click="userStore.logOut()">
              退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>

    <ThemeDrawer v-model="themeVisible" />
    <EditProfileDialog v-model="accountDialogVisible" mode="admin" />
  </header>
</template>

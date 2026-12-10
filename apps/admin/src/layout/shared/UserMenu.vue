<script setup lang="ts">
import { computed } from "vue";
import { useRouter } from "vue-router";
import { ArrowDown } from "@element-plus/icons-vue";
import { useUserStoreHook } from "@/store/modules/user";
import { resolveImage } from "@/utils/image";

defineOptions({ name: "UserMenu" });

const props = withDefaults(defineProps<{ mode?: "admin" | "user" }>(), {
  mode: "admin"
});

const router = useRouter();
const userStore = useUserStoreHook();

const displayName = computed(
  () => userStore.nickname || userStore.username || "未登录"
);
const profilePath = computed(() =>
  props.mode === "user" ? "/me/profile" : "/account-settings"
);
</script>

<template>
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
      <span
        class="lr-strong"
        style="
          font-size: 12.5px;
          max-width: 110px;
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
        "
      >
        {{ displayName }}
      </span>
      <el-icon :size="12" style="color: var(--lr-ink-3)"><ArrowDown /></el-icon>
    </div>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item @click="router.push(profilePath)">
          {{ mode === "user" ? "个人资料" : "账号设置" }}
        </el-dropdown-item>
        <el-dropdown-item divided @click="userStore.logOut()">
          退出登录
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { useUserStoreHook } from "@/store/modules/user";
import { resolveImage } from "@/utils/image";
import EditProfileDialog from "@/components/lr/EditProfileDialog.vue";

defineOptions({ name: "UserMenu" });

const props = withDefaults(defineProps<{ mode?: "admin" | "user" }>(), {
  mode: "user"
});

const userStore = useUserStoreHook();
const showEdit = ref(false);

const displayName = computed(
  () => userStore.nickname || userStore.username || "我"
);
const avatarSrc = computed(() => resolveImage(userStore.avatar));
</script>

<template>
  <!-- 头像即入口：点击直接打开账号设置弹窗，不再有下拉菜单；头像本身不做 hover 高亮 -->
  <button
    class="uc-rail-item uc-rail-action uc-rail-action--avatar"
    type="button"
    aria-label="账号设置"
    @click="showEdit = true"
  >
    <span class="uc-rail-icon">
      <span class="lr-avatar uc-rail-avatar">
        <img v-if="avatarSrc" :src="avatarSrc" alt="" />
        <span v-else>{{ displayName.slice(0, 1) }}</span>
      </span>
    </span>
  </button>

  <EditProfileDialog v-model="showEdit" :mode="props.mode" />
</template>

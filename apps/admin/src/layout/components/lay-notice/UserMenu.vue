<script setup lang="ts">
import { computed, ref } from "vue";
import { useRouter } from "vue-router";
import { ArrowDown } from "@element-plus/icons-vue";
import { useUserStoreHook } from "@/store/modules/user";
import { resolveImage } from "@/utils/image";
import { formatDate } from "@/utils/format";
import { getProfile, type UserProfileVO } from "@/api/profile";
import EditProfileDialog from "@/components/lr/EditProfileDialog.vue";
import LoginHistoryDialog from "@/components/lr/LoginHistoryDialog.vue";

defineOptions({ name: "UserMenu" });

const GENDER_LABELS: Record<number, string> = { 0: "未设置", 1: "男", 2: "女" };

const props = withDefaults(defineProps<{ mode?: "admin" | "user" }>(), {
  mode: "admin"
});

const router = useRouter();
const userStore = useUserStoreHook();

const profile = ref<UserProfileVO | null>(null);
const showEdit = ref(false);
const showHistory = ref(false);
const profileLoading = ref(false);

const isUserMode = computed(() => props.mode === "user");

const displayName = computed(
  () =>
    profile.value?.nickname ||
    userStore.nickname ||
    userStore.username ||
    "未登录"
);
const avatarSrc = computed(() =>
  resolveImage(profile.value?.avatarPath || userStore.avatar || "")
);
const signature = computed(() => profile.value?.signature || "还没有签名");
const profileMeta = computed(() => {
  const gender = GENDER_LABELS[Number(profile.value?.gender ?? 0)] ?? "未设置";
  const birthday = profile.value?.birthday
    ? formatDate(profile.value.birthday)
    : "未设置";
  return `${gender} · ${birthday}`;
});

/** 下拉展开时再拉资料：C 端个人信息的展示入口就在这个下拉里，不占页面 */
async function loadProfile() {
  if (!isUserMode.value) return;
  profileLoading.value = true;
  try {
    const { code, data } = await getProfile();
    if (code === 0) profile.value = data ?? null;
  } finally {
    profileLoading.value = false;
  }
}

function onVisibleChange(visible: boolean) {
  if (visible) loadProfile().catch(() => {});
}
</script>

<template>
  <el-dropdown
    trigger="click"
    placement="bottom-end"
    @visible-change="onVisibleChange"
  >
    <div class="lr-user-chip">
      <span class="lr-avatar">
        <img v-if="avatarSrc" :src="avatarSrc" alt="" />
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
      <div v-if="isUserMode" v-loading="profileLoading" class="user-menu-panel">
        <div class="user-menu-profile">
          <span class="lr-avatar user-menu-avatar">
            <img v-if="avatarSrc" :src="avatarSrc" alt="" />
            <span v-else>{{ displayName.slice(0, 1) }}</span>
          </span>
          <div class="user-menu-info">
            <div class="user-menu-name">{{ displayName }}</div>
            <div class="user-menu-signature">{{ signature }}</div>
            <div class="user-menu-meta">{{ profileMeta }}</div>
          </div>
        </div>
        <el-dropdown-menu>
          <el-dropdown-item @click="showEdit = true">
            编辑资料
          </el-dropdown-item>
          <el-dropdown-item @click="showHistory = true">
            登录历史
          </el-dropdown-item>
          <el-dropdown-item divided @click="userStore.logOut()">
            退出登录
          </el-dropdown-item>
        </el-dropdown-menu>
      </div>
      <el-dropdown-menu v-else>
        <el-dropdown-item @click="router.push('/account-settings')">
          账号设置
        </el-dropdown-item>
        <el-dropdown-item divided @click="userStore.logOut()">
          退出登录
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>

  <EditProfileDialog
    v-if="isUserMode"
    v-model="showEdit"
    @saved="loadProfile"
  />
  <LoginHistoryDialog v-if="isUserMode" v-model="showHistory" />
</template>

<style scoped lang="scss">
.user-menu-panel {
  min-width: 220px;
}

.user-menu-profile {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  padding: 12px 16px;
  border-bottom: 1px solid var(--lr-line);
}

/* 下拉里的头像比顶栏略大，与资料摘要形成层级 */
.user-menu-avatar {
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  font-size: 14px;
}

.user-menu-info {
  flex: 1;
  min-width: 0;
}

.user-menu-name {
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-menu-signature {
  margin-top: 2px;
  overflow: hidden;
  font-size: 11.5px;
  color: var(--lr-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-menu-meta {
  margin-top: 4px;
  font-size: 11px;
  color: var(--lr-ink-4);
}
</style>

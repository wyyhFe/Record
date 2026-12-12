<script setup lang="ts">
import { computed, reactive, ref, watch } from "vue";
import {
  User,
  Link as LinkIcon,
  Lock,
  Monitor,
  Camera,
  Loading,
  Bell,
  SwitchButton
} from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { useUserStoreHook } from "@/store/modules/user";
import { resolveImage } from "@/utils/image";
import { uploadToOss, toRelativePath, assertImageFile } from "@/utils/oss";
import { checkPassword, NICKNAME_MAX, SIGNATURE_MAX } from "@/utils/validate";
import {
  getProfile,
  updateProfile,
  changePassword,
  type UserProfileVO
} from "@/api/profile";
import {
  getReminderSettings,
  saveReminderSettings,
  type ReminderSettingsVO
} from "@/api/reminder";
import IdentityBindingPanel from "@/components/lr/IdentityBindingPanel.vue";
import DeviceList from "@/components/lr/DeviceList.vue";
import { useDevices } from "@/composables/useDevices";

defineOptions({ name: "EditProfileDialog" });

const props = withDefaults(
  defineProps<{ modelValue: boolean; mode?: "admin" | "user" }>(),
  { mode: "user" }
);
const emit = defineEmits<{
  (e: "update:modelValue", value: boolean): void;
  (e: "saved"): void;
}>();

type SectionKey = "profile" | "binding" | "password" | "device" | "reminder";

const userStore = useUserStoreHook();
const isAdmin = computed(() => props.mode === "admin");

const visible = computed({
  get: () => props.modelValue,
  set: value => emit("update:modelValue", value)
});

/** 左侧导航项：前后台完全一致，共用一个弹窗、一套组件。 */
const sections: Array<{ key: SectionKey; label: string; icon: typeof User }> = [
  { key: "profile", label: "个人资料", icon: User },
  { key: "binding", label: "第三方绑定", icon: LinkIcon },
  { key: "password", label: "修改密码", icon: Lock },
  { key: "device", label: "登录设备", icon: Monitor },
  { key: "reminder", label: "提醒设置", icon: Bell }
];
const activeSection = ref<SectionKey>("profile");

// ==================== 提醒（并入设置弹窗，不再单独入口） ====================
const reminderForm = reactive<ReminderSettingsVO>({
  diaryReminderEnabled: true,
  memorialReminderEnabled: true
});
const reminderLoading = ref(false);
const reminderSaving = ref(false);

async function loadReminders() {
  reminderLoading.value = true;
  try {
    const { code, data } = await getReminderSettings();
    if (code === 0 && data) {
      reminderForm.diaryReminderEnabled = data.diaryReminderEnabled !== false;
      reminderForm.memorialReminderEnabled =
        data.memorialReminderEnabled !== false;
    }
  } finally {
    reminderLoading.value = false;
  }
}

async function saveReminders() {
  reminderSaving.value = true;
  try {
    const { code, message: msg } = await saveReminderSettings({
      diaryReminderEnabled: reminderForm.diaryReminderEnabled,
      memorialReminderEnabled: reminderForm.memorialReminderEnabled
    });
    if (code === 0) {
      message("提醒设置已保存", { type: "success" });
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    reminderSaving.value = false;
  }
}

// ==================== 资料 ====================
const profile = ref<UserProfileVO | null>(null);
const form = reactive({
  nickname: "",
  birthday: "",
  gender: 0 as number,
  signature: ""
});
const loading = ref(false);
const saving = ref(false);

const displayName = computed(
  () => form.nickname || userStore.nickname || userStore.username || "我"
);
const avatarSrc = computed(() =>
  resolveImage(profile.value?.avatarPath || userStore.avatar || "")
);

// ==================== 头像更换 ====================
const avatarInput = ref<HTMLInputElement>();
const avatarUploading = ref(false);

function pickAvatar() {
  if (avatarUploading.value) return;
  avatarInput.value?.click();
}

async function onAvatarChange(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  // 清空 value，保证连续选同一个文件也能触发 change
  input.value = "";
  if (!file) return;

  try {
    assertImageFile(file, 5);
  } catch (error) {
    message((error as Error).message, { type: "warning" });
    return;
  }

  avatarUploading.value = true;
  try {
    const fullUrl = await uploadToOss(file, "avatar");
    const avatarPath = toRelativePath(fullUrl);
    const { code, message: msg } = await updateProfile({ avatarPath });
    if (code === 0) {
      if (profile.value) {
        profile.value = { ...profile.value, avatarPath };
      }
      if (avatarPath) userStore.SET_AVATAR(avatarPath);
      message("头像已更新", { type: "success" });
      emit("saved");
    } else {
      message(userFacingError(msg, "头像保存失败，请稍后重试"), {
        type: "error"
      });
    }
  } catch (error) {
    message((error as Error).message || "头像上传失败", { type: "error" });
  } finally {
    avatarUploading.value = false;
  }
}

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getProfile();
    if (code === 0 && data) {
      profile.value = data;
      form.nickname = data.nickname ?? "";
      form.birthday = data.birthday ?? "";
      form.gender = Number(data.gender ?? 0);
      form.signature = data.signature ?? "";
    }
  } finally {
    loading.value = false;
  }
}

async function saveProfile() {
  if (!form.nickname.trim()) {
    message("请输入昵称", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const {
      code,
      data,
      message: msg
    } = await updateProfile({
      nickname: form.nickname.trim(),
      birthday: form.birthday || undefined,
      gender: form.gender,
      signature: form.signature.trim() || undefined
    });
    if (code === 0) {
      if (data?.nickname) userStore.SET_NICKNAME(data.nickname);
      message("资料已更新", { type: "success" });
      emit("saved");
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

// ==================== 修改密码 ====================
const passwordForm = reactive({
  oldPassword: "",
  newPassword: "",
  confirmPassword: ""
});
const passwordSaving = ref(false);

async function savePassword() {
  const passwordProblem = checkPassword(passwordForm.newPassword);
  if (passwordProblem) {
    message(passwordProblem, { type: "warning" });
    return;
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    message("两次输入的新密码不一致", { type: "warning" });
    return;
  }
  passwordSaving.value = true;
  try {
    // 原密码选填：OAuth-only 账号首次设置密码时后端跳过旧密码校验
    const { code, message: msg } = await changePassword({
      oldPassword: passwordForm.oldPassword || undefined,
      newPassword: passwordForm.newPassword
    });
    if (code === 0) {
      message("密码已修改", { type: "success" });
      passwordForm.oldPassword = "";
      passwordForm.newPassword = "";
      passwordForm.confirmPassword = "";
    } else {
      message(userFacingError(msg, "修改失败，请稍后重试"), { type: "error" });
    }
  } finally {
    passwordSaving.value = false;
  }
}

// ==================== 登录设备 ====================
const {
  devices,
  loading: deviceLoading,
  load: loadDevices,
  remove: removeDevice
} = useDevices();

/** 退出入口固定在左栏底部；退出前二次确认，避免误触 */
async function onLogout() {
  const ok = await confirmAction(
    "退出后需要重新登录，确定退出吗？",
    "退出登录",
    "退出"
  );
  if (!ok) return;
  visible.value = false;
  userStore.logOut();
}

watch(
  () => props.modelValue,
  value => {
    if (value) {
      activeSection.value = "profile";
      load();
    }
  }
);

// 设备 / 提醒按需加载，避免每次打开弹窗都多一次请求
watch(activeSection, section => {
  if (section === "device" && props.modelValue) loadDevices();
  if (section === "reminder" && props.modelValue) loadReminders();
});
</script>

<template>
  <el-dialog
    v-model="visible"
    width="740px"
    align-center
    append-to-body
    draggable
    class="edit-profile-dialog"
  >
    <template #header>
      <span class="edit-profile-drag" />
    </template>
    <div class="profile-shell">
      <!-- 左侧导航 -->
      <aside class="profile-nav">
        <div class="profile-nav-user">
          <button
            type="button"
            class="profile-nav-avatar"
            :class="{ 'is-uploading': avatarUploading }"
            title="更换头像"
            @click="pickAvatar"
          >
            <img v-if="avatarSrc" :src="avatarSrc" alt="" />
            <span v-else>{{ displayName.slice(0, 1) }}</span>
            <span class="profile-avatar-mask">
              <el-icon :size="14">
                <Loading v-if="avatarUploading" class="is-spin" />
                <Camera v-else />
              </el-icon>
            </span>
          </button>
          <input
            ref="avatarInput"
            type="file"
            accept="image/*"
            class="profile-avatar-input"
            @change="onAvatarChange"
          />
          <span class="profile-nav-userinfo">
            <span class="profile-nav-name">{{ displayName }}</span>
            <span class="profile-nav-sub">{{
              isAdmin ? "管理台账号" : "我的账号"
            }}</span>
          </span>
        </div>
        <nav class="profile-nav-menu">
          <button
            v-for="item in sections"
            :key="item.key"
            type="button"
            class="profile-nav-item"
            :class="{ 'is-active': activeSection === item.key }"
            @click="activeSection = item.key"
          >
            <el-icon :size="15"><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
            <span
              v-if="item.key === 'device' && devices.length"
              class="profile-nav-count"
            >
              {{ devices.length }}
            </span>
          </button>
        </nav>
        <button
          type="button"
          class="profile-nav-item profile-nav-logout"
          @click="onLogout"
        >
          <el-icon :size="15"><SwitchButton /></el-icon>
          <span>退出登录</span>
        </button>
      </aside>

      <!-- 右侧内容 -->
      <div
        v-loading="loading && activeSection === 'profile'"
        class="profile-content"
      >
        <!-- 个人资料 -->
        <div v-if="activeSection === 'profile'" class="profile-section">
          <el-form label-position="top">
            <el-form-item label="昵称">
              <el-input
                v-model="form.nickname"
                :maxlength="NICKNAME_MAX"
                show-word-limit
              />
            </el-form-item>
            <el-form-item label="签名">
              <el-input
                v-model="form.signature"
                :maxlength="SIGNATURE_MAX"
                show-word-limit
                placeholder="一句话介绍自己"
              />
            </el-form-item>
            <div class="profile-field-row">
              <el-form-item label="生日">
                <el-date-picker
                  v-model="form.birthday"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="选择生日"
                  style="width: 100%"
                />
              </el-form-item>
              <el-form-item label="性别">
                <el-select v-model="form.gender" style="width: 100%">
                  <el-option label="未设置" :value="0" />
                  <el-option label="男" :value="1" />
                  <el-option label="女" :value="2" />
                </el-select>
              </el-form-item>
            </div>
          </el-form>
          <div class="profile-meta">
            <div class="profile-meta-row">
              <span class="profile-meta-label">手机号</span>
              <span class="profile-meta-value">{{
                profile?.phone || "未绑定"
              }}</span>
            </div>
            <div class="profile-meta-row">
              <span class="profile-meta-label">时区</span>
              <span class="profile-meta-value">{{
                profile?.timezone || "—"
              }}</span>
            </div>
          </div>
          <div class="profile-content-actions">
            <el-button type="primary" :loading="saving" @click="saveProfile">
              保存资料
            </el-button>
          </div>
        </div>

        <!-- 第三方绑定 -->
        <div v-else-if="activeSection === 'binding'" class="profile-section">
          <IdentityBindingPanel />
        </div>

        <!-- 修改密码 -->
        <div v-else-if="activeSection === 'password'" class="profile-section">
          <p class="profile-section-hint">
            新密码须为 8-32
            位且同时包含字母和数字；若账号从未设置过密码（仅第三方登录），原密码可留空。
          </p>
          <el-form label-position="top">
            <el-form-item label="原密码（选填）">
              <el-input
                v-model="passwordForm.oldPassword"
                type="password"
                show-password
                placeholder="仅第三方登录的账号可留空"
              />
            </el-form-item>
            <div class="profile-field-row">
              <el-form-item label="新密码">
                <el-input
                  v-model="passwordForm.newPassword"
                  type="password"
                  show-password
                />
              </el-form-item>
              <el-form-item label="确认新密码">
                <el-input
                  v-model="passwordForm.confirmPassword"
                  type="password"
                  show-password
                />
              </el-form-item>
            </div>
          </el-form>
          <div class="profile-content-actions">
            <el-button
              type="primary"
              :loading="passwordSaving"
              @click="savePassword"
            >
              更新密码
            </el-button>
          </div>
        </div>

        <!-- 提醒设置（原 C 端独立页并入此处） -->
        <div
          v-else-if="activeSection === 'reminder'"
          v-loading="reminderLoading"
          class="profile-section"
        >
          <el-form label-position="left" label-width="120px">
            <el-form-item label="每日日记提醒">
              <el-switch v-model="reminderForm.diaryReminderEnabled" />
              <span class="profile-switch-hint">
                每晚 22:00，当天没写日记时提醒
              </span>
            </el-form-item>
            <el-form-item label="纪念日提醒">
              <el-switch v-model="reminderForm.memorialReminderEnabled" />
              <span class="profile-switch-hint"> 当天 08:05 提醒重要日子 </span>
            </el-form-item>
          </el-form>
          <div class="profile-content-actions">
            <el-button
              type="primary"
              :loading="reminderSaving"
              @click="saveReminders"
            >
              保存提醒设置
            </el-button>
          </div>
        </div>

        <!-- 登录设备 -->
        <div v-else-if="activeSection === 'device'" class="profile-section">
          <DeviceList
            :devices="devices"
            :loading="deviceLoading"
            @remove="removeDevice"
          />
        </div>
      </div>
    </div>
  </el-dialog>
</template>

<style scoped lang="scss">
.profile-shell {
  display: grid;
  grid-template-columns: 168px minmax(0, 1fr);
  height: 400px;
}

.profile-nav {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  padding: 8px;
  overflow-y: auto;
  background: var(--lr-surface-soft);
  border-right: 1px solid var(--lr-line);
}

.profile-switch-hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--lr-ink-3);
}

.profile-nav-user {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 0 4px 12px;
  border-bottom: 1px solid var(--lr-line);
}

.profile-nav-avatar {
  position: relative;
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 40px;
  height: 40px;
  padding: 0;
  overflow: hidden;
  font-size: 16px;
  font-weight: 600;
  color: #fff;
  cursor: pointer;
  background: linear-gradient(135deg, #4f46e5, #7c6cf2);
  border: 0;
  border-radius: 50%;

  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }

  &:focus-visible {
    outline: 2px solid #4f46e5;
    outline-offset: 2px;
  }
}

/* 悬浮才出现的更换头像遮罩 */
.profile-avatar-mask {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  color: #fff;
  background: rgb(0 0 0 / 45%);
  opacity: 0;
  transition: opacity 0.15s ease;
}

.profile-nav-avatar:hover .profile-avatar-mask,
.profile-nav-avatar:focus-visible .profile-avatar-mask,
.profile-nav-avatar.is-uploading .profile-avatar-mask {
  opacity: 1;
}

.is-spin {
  animation: profile-spin 0.9s linear infinite;
}

@keyframes profile-spin {
  to {
    transform: rotate(360deg);
  }
}

.profile-avatar-input {
  display: none;
}

.profile-nav-userinfo {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.profile-nav-name {
  overflow: hidden;
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.profile-nav-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--lr-ink-4);
}

.profile-nav-menu {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.profile-nav-item {
  display: flex;
  gap: 8px;
  align-items: center;
  width: 100%;
  padding: 8px 10px;
  font-size: 12px;
  color: var(--lr-ink-2);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: 7px;

  &:hover {
    background: var(--lr-line);
  }

  &.is-active {
    font-weight: 600;
    color: #4f46e5;
    background: rgb(79 70 229 / 10%);
  }
}

/* 退出固定在左侧区域底部 */
.profile-nav-logout {
  margin-top: auto;
  color: var(--lr-danger);

  &:hover {
    color: var(--lr-danger);
    background: rgb(229 72 77 / 8%);
  }
}

.profile-content {
  min-height: 0;
  /* 顶部留出的 28px 正好是 header 拖拽热区的高度，热区不会盖住第一条内容 */
  padding: 28px 20px 18px;
  overflow-y: auto;
}

.profile-content :deep(.el-form-item) {
  margin-bottom: 14px;
}
.profile-nav-count {
  margin-left: auto;
  padding: 0 6px;
  font-size: 10.5px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  line-height: 16px;
  color: var(--lr-ink-4);
  background: var(--lr-surface, #fff);
  border-radius: 8px;
}
.profile-section {
  height: 100%;
}

.profile-section-hint {
  margin: 0 0 12px;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--lr-ink-4);
}

.profile-field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.profile-meta {
  padding-top: 10px;
  border-top: 1px solid var(--lr-line);
}

.profile-meta-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 0;
  font-size: 12px;
}

.profile-meta-label {
  color: var(--lr-ink-4);
}

.profile-meta-value {
  color: var(--lr-ink-2);
  font-variant-numeric: tabular-nums;
}

.profile-content-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

@media (width <= 720px) {
  .profile-shell {
    grid-template-columns: 1fr;
    height: auto;
  }

  .profile-nav {
    border-right: 0;
    border-bottom: 1px solid var(--lr-line);
  }

  .profile-nav-menu {
    flex-direction: row;
    flex-wrap: wrap;
  }

  .profile-nav-logout {
    margin-top: 6px;
  }
}
</style>

<!--
  非 scoped：el-dialog 走 append-to-body，scoped 的 data 属性加不到弹窗根节点，
  压不住 design.scss 里的全局 padding。这里把 header 收成纯拖拽条（标题已去掉）、
  body 贴边、关闭按钮收紧，整体不再有 24px 大边距。
-->
<style lang="scss">
.edit-profile-dialog {
  &.el-dialog {
    position: relative;
    padding: 0;
    overflow: hidden;

    /*
      header 不占位：绝对定位悬浮成一条透明的拖拽热区，视觉上完全不可见，
      所以左侧导航的浅底能直接顶到弹窗圆角，顶部不会再出现白色条。
      left 与 .profile-shell 左栏宽度（168px）一致，避开头像区不被热区盖住。
    */
    .el-dialog__header {
      position: absolute;
      top: 0;
      right: 0;
      left: 168px;
      z-index: 10;
      height: 28px;
      padding: 0;
      margin: 0;
      cursor: grab;
      user-select: none;
      background: transparent;

      &:active {
        cursor: grabbing;
      }
    }

    .el-dialog__headerbtn {
      top: 7px;
      right: 14px;
      z-index: 11;
      width: 22px;
      height: 22px;
      font-size: 14px;
      border-radius: 6px;

      &:hover {
        background: rgb(0 0 0 / 5%);
      }
    }

    .edit-profile-drag {
      display: block;
      width: 100%;
      height: 100%;
    }

    .el-dialog__body {
      padding: 0;
    }
  }
}
</style>

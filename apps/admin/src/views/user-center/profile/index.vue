<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate, formatDateTime } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import { useUserStoreHook } from "@/store/modules/user";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getProfile,
  updateProfile,
  changePassword,
  getDevices,
  removeDevice,
  unbindIdentity,
  type UserProfileVO,
  type DeviceVO
} from "@/api/profile";

defineOptions({ name: "MeProfile" });

const userStore = useUserStoreHook();
const loading = ref(false);
const profile = ref<UserProfileVO | null>(null);
const devices = ref<DeviceVO[]>([]);

const displayName = ref("");
const signature = ref("");
const birthday = ref("");
const gender = ref(0);

async function load() {
  loading.value = true;
  try {
    const [profileRes, deviceRes] = await Promise.all([
      getProfile(),
      getDevices()
    ]);
    if (profileRes.code === 0 && profileRes.data) {
      profile.value = profileRes.data;
      displayName.value = profileRes.data.nickname ?? "";
      signature.value = profileRes.data.signature ?? "";
      birthday.value = profileRes.data.birthday ?? "";
      gender.value = Number(profileRes.data.gender ?? 0);
    }
    if (deviceRes.code === 0) devices.value = deviceRes.data ?? [];
  } finally {
    loading.value = false;
  }
}

const savingProfile = ref(false);

async function saveProfile() {
  savingProfile.value = true;
  try {
    const { code, data } = await updateProfile({
      nickname: displayName.value.trim() || undefined,
      signature: signature.value || undefined,
      birthday: birthday.value || undefined,
      gender: gender.value
    });
    if (code === 0) {
      message("资料已更新", { type: "success" });
      if (data) {
        profile.value = { ...profile.value, ...data };
        userStore.SET_NICKNAME(data.nickname ?? displayName.value);
      }
    } else {
      message("保存失败", { type: "error" });
    }
  } finally {
    savingProfile.value = false;
  }
}

// ==================== 密码 ====================

const passwordForm = reactive({
  oldPassword: "",
  newPassword: "",
  confirmPassword: ""
});
const passwordSaving = ref(false);

async function savePassword() {
  if (!passwordForm.oldPassword || !passwordForm.newPassword) {
    message("请填写原密码与新密码", { type: "warning" });
    return;
  }
  if (passwordForm.newPassword.length < 6) {
    message("新密码至少 6 位", { type: "warning" });
    return;
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    message("两次输入的新密码不一致", { type: "warning" });
    return;
  }
  passwordSaving.value = true;
  try {
    const { code, message: msg } = await changePassword({
      oldPassword: passwordForm.oldPassword,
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

// ==================== 设备 / 身份 ====================

async function dropDevice(item: DeviceVO) {
  const ok = await confirmAction(
    `移除设备「${item.deviceName || item.id}」后，该设备需要重新登录。`,
    "移除设备",
    "移除"
  );
  if (!ok) return;
  const { code } = await removeDevice(item.id);
  if (code === 0) {
    message("设备已移除", { type: "success" });
    load();
  }
}

async function dropIdentity(provider: string, platformName?: string) {
  const ok = await confirmAction(
    `解绑 ${platformName || provider} 后，将无法再使用该方式登录。`,
    "解绑第三方账号",
    "解绑"
  );
  if (!ok) return;
  const { code, message: msg } = await unbindIdentity(provider);
  if (code === 0) {
    message("已解绑", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "解绑失败，请稍后重试"), { type: "error" });
  }
}

onMounted(load);
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">我的</h1>
        <p class="uc-subtitle">账号资料、登录设备与安全设置。</p>
      </div>
    </div>

    <div v-loading="loading" class="uc-grid">
      <section class="uc-card uc-span-5">
        <div class="uc-card-pad">
          <div class="profile-hero">
            <span class="profile-avatar">
              <img
                v-if="profile?.avatarPath"
                :src="resolveImage(profile.avatarPath)"
                alt=""
              />
              <span v-else>{{
                (profile?.nickname || userStore.nickname || "我").slice(0, 1)
              }}</span>
            </span>
            <div>
              <div class="profile-name">
                {{ profile?.nickname || userStore.nickname }}
              </div>
              <div class="uc-list-meta">
                {{ profile?.phone || "未绑定手机号" }}
              </div>
            </div>
          </div>

          <div class="profile-fields">
            <div class="profile-field">
              <span class="uc-list-meta">时区</span>
              <span>{{ profile?.timezone || "—" }}</span>
            </div>
            <div class="profile-field">
              <span class="uc-list-meta">密码</span>
              <span>{{
                profile?.hasPassword === false ? "未设置" : "已设置"
              }}</span>
            </div>
            <div class="profile-field">
              <span class="uc-list-meta">个人简介</span>
              <span>{{ profile?.signature || "—" }}</span>
            </div>
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-7">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:edit" :size="16" />
              编辑资料
            </div>
          </div>
          <el-form label-position="top">
            <div
              style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px"
            >
              <el-form-item label="昵称">
                <el-input v-model="displayName" maxlength="30" />
              </el-form-item>
              <el-form-item label="生日">
                <el-date-picker
                  v-model="birthday"
                  type="date"
                  value-format="YYYY-MM-DD"
                  style="width: 100%"
                />
              </el-form-item>
            </div>
            <div
              style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px"
            >
              <el-form-item label="性别">
                <el-select v-model="gender" style="width: 100%">
                  <el-option label="未设置" :value="0" />
                  <el-option label="男" :value="1" />
                  <el-option label="女" :value="2" />
                </el-select>
              </el-form-item>
              <el-form-item label="签名">
                <el-input v-model="signature" maxlength="80" />
              </el-form-item>
            </div>
            <el-button
              type="primary"
              round
              :loading="savingProfile"
              @click="saveProfile"
            >
              保存资料
            </el-button>
          </el-form>
        </div>
      </section>

      <section class="uc-card uc-span-6">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:star" :size="16" />
              修改密码
            </div>
          </div>
          <el-form label-position="top">
            <el-form-item label="原密码">
              <el-input
                v-model="passwordForm.oldPassword"
                type="password"
                show-password
              />
            </el-form-item>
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
            <el-button round :loading="passwordSaving" @click="savePassword">
              更新密码
            </el-button>
          </el-form>
        </div>
      </section>

      <section class="uc-card uc-span-6">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:cpu" :size="16" />
              登录设备
            </div>
            <span class="lr-muted lr-num" style="font-size: 11.5px">
              {{ devices.length }} 台
            </span>
          </div>
          <div
            v-if="devices.length === 0"
            class="uc-empty"
            style="padding: 24px 6px"
          >
            <div class="uc-empty-title">没有其他设备</div>
            <p class="uc-empty-desc">当前会话设备会显示在这里。</p>
          </div>
          <div v-else class="uc-list">
            <div v-for="item in devices" :key="item.id" class="uc-list-row">
              <div style="flex: 1; min-width: 0">
                <div class="uc-list-title">
                  {{ item.deviceName || "未知设备" }}
                </div>
                <div class="uc-list-meta">
                  {{ item.platform || "—" }} ·
                  {{ formatDateTime(item.lastActiveAt) }}
                </div>
              </div>
              <el-button link type="danger" @click="dropDevice(item)"
                >移除</el-button
              >
            </div>
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-12">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:user" :size="16" />
              第三方账号
            </div>
          </div>
          <div
            v-if="!profile?.identities?.length"
            class="uc-empty"
            style="padding: 24px 6px"
          >
            <div class="uc-empty-title">没有绑定第三方账号</div>
            <p class="uc-empty-desc">可以使用手机号 + 密码登录。</p>
          </div>
          <div v-else class="uc-list">
            <div
              v-for="identity in profile.identities"
              :key="identity.provider"
              class="uc-list-row"
            >
              <div style="flex: 1">
                <div class="uc-list-title">
                  {{ identity.platformName || identity.provider }}
                </div>
                <div class="uc-list-meta">
                  {{ identity.nickname || "—" }} ·
                  {{ formatDate(identity.boundAt) }}
                </div>
              </div>
              <el-button
                link
                type="danger"
                @click="
                  dropIdentity(identity.provider || '', identity.platformName)
                "
              >
                解绑
              </el-button>
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped lang="scss">
.profile-hero {
  display: flex;
  gap: 16px;
  align-items: center;
  padding-bottom: 18px;
  border-bottom: 1px solid #f0f1f6;
}

.profile-avatar {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 64px;
  height: 64px;
  overflow: hidden;
  font-size: 24px;
  font-weight: 650;
  color: #fff;
  background: linear-gradient(135deg, #4f46e5, #8b7bf5);
  border-radius: 20px;
}

.profile-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.profile-name {
  font-size: 20px;
  font-weight: 650;
  color: var(--lr-ink);
}

.profile-fields {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 18px;
}

.profile-field {
  display: flex;
  gap: 12px;
  justify-content: space-between;
  font-size: 13px;
}
</style>

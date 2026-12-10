<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDateTime } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import { useUserStoreHook } from "@/store/modules/user";
import LrPage from "@/components/lr/LrPage.vue";
import {
  getProfile,
  updateProfile,
  changePassword,
  getDevices,
  removeDevice,
  getIdentities,
  unbindIdentity,
  type UserProfileVO,
  type DeviceVO
} from "@/api/profile";

defineOptions({ name: "AccountSettings" });

const userStore = useUserStoreHook();
const loading = ref(false);
const profile = ref<UserProfileVO | null>(null);
const devices = ref<DeviceVO[]>([]);
const identities = ref<NonNullable<UserProfileVO["identities"]>>([]);

const form = reactive({
  nickname: "",
  signature: "",
  birthday: "",
  gender: 0 as number | string
});
const saving = ref(false);

async function load() {
  loading.value = true;
  try {
    const [profileRes, deviceRes, identityRes] = await Promise.all([
      getProfile(),
      getDevices(),
      getIdentities()
    ]);
    if (profileRes.code === 0 && profileRes.data) {
      profile.value = profileRes.data;
      form.nickname = profileRes.data.nickname ?? "";
      form.signature = profileRes.data.signature ?? "";
      form.birthday = profileRes.data.birthday ?? "";
      form.gender = profileRes.data.gender ?? 0;
    }
    if (deviceRes.code === 0) devices.value = deviceRes.data ?? [];
    if (identityRes.code === 0) identities.value = identityRes.data ?? [];
  } finally {
    loading.value = false;
  }
}

async function save() {
  saving.value = true;
  try {
    const { code, data } = await updateProfile({
      nickname: form.nickname.trim() || undefined,
      signature: form.signature || undefined,
      birthday: form.birthday || undefined,
      gender: form.gender
    });
    if (code === 0) {
      message("资料已更新", { type: "success" });
      if (data?.nickname) userStore.SET_NICKNAME(data.nickname);
      load();
    }
  } finally {
    saving.value = false;
  }
}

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

async function dropIdentity(provider?: string, platformName?: string) {
  if (!provider) return;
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
  <LrPage
    title="账号设置"
    description="管理台账号的资料、密码与登录设备；普通用户请到「我的」页面。"
    accent="var(--lr-system)"
  >
    <div v-loading="loading" class="settings-grid">
      <section class="lr-surface settings-card">
        <div class="settings-head">
          <span class="settings-avatar">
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
            <div class="lr-strong" style="font-size: 16px">
              {{ profile?.nickname || userStore.nickname }}
            </div>
            <div class="lr-muted" style="margin-top: 2px; font-size: 12px">
              {{ profile?.phone || "未绑定手机号" }} ·
              {{ userStore.roles.join("、") }}
            </div>
          </div>
        </div>

        <el-form label-position="top" style="margin-top: 16px">
          <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
            <el-form-item label="昵称">
              <el-input v-model="form.nickname" maxlength="30" />
            </el-form-item>
            <el-form-item label="生日">
              <el-date-picker
                v-model="form.birthday"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </div>
          <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
            <el-form-item label="性别">
              <el-select v-model="form.gender" style="width: 100%">
                <el-option label="未设置" :value="0" />
                <el-option label="男" :value="1" />
                <el-option label="女" :value="2" />
              </el-select>
            </el-form-item>
            <el-form-item label="签名">
              <el-input v-model="form.signature" maxlength="80" />
            </el-form-item>
          </div>
          <el-button type="primary" :loading="saving" @click="save">
            保存资料
          </el-button>
        </el-form>
      </section>

      <section class="lr-surface settings-card">
        <div class="settings-title">修改密码</div>
        <el-form label-position="top" style="margin-top: 12px">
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
          <el-button :loading="passwordSaving" @click="savePassword">
            更新密码
          </el-button>
        </el-form>
      </section>

      <section class="lr-surface settings-card">
        <div class="settings-title">
          登录设备
          <span
            class="lr-muted lr-num"
            style="font-size: 11.5px; font-weight: 400"
          >
            {{ devices.length }} 台
          </span>
        </div>
        <div v-if="devices.length === 0" class="settings-empty">
          没有其他设备
        </div>
        <div v-else>
          <div v-for="item in devices" :key="item.id" class="settings-row">
            <div>
              <div class="lr-strong" style="font-size: 13px">
                {{ item.deviceName || "未知设备" }}
              </div>
              <div class="lr-muted" style="margin-top: 2px; font-size: 11.5px">
                {{ item.platform || "—" }} ·
                {{ formatDateTime(item.lastActiveAt) }}
              </div>
            </div>
            <el-button link type="danger" @click="dropDevice(item)"
              >移除</el-button
            >
          </div>
        </div>
      </section>

      <section class="lr-surface settings-card">
        <div class="settings-title">第三方账号</div>
        <div v-if="identities.length === 0" class="settings-empty">
          没有绑定第三方账号
        </div>
        <div v-else>
          <div
            v-for="item in identities"
            :key="item.provider"
            class="settings-row"
          >
            <div>
              <div class="lr-strong" style="font-size: 13px">
                {{ item.platformName || item.provider }}
              </div>
              <div class="lr-muted" style="margin-top: 2px; font-size: 11.5px">
                {{ item.nickname || "—" }} · {{ formatDateTime(item.boundAt) }}
              </div>
            </div>
            <el-button
              link
              type="danger"
              @click="dropIdentity(item.provider, item.platformName)"
            >
              解绑
            </el-button>
          </div>
        </div>
      </section>
    </div>
  </LrPage>
</template>

<style scoped lang="scss">
.settings-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.settings-card {
  padding: 20px 22px;
}

.settings-head {
  display: flex;
  gap: 14px;
  align-items: center;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--lr-line);
}

.settings-avatar {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  overflow: hidden;
  font-size: 20px;
  font-weight: 650;
  color: #fff;
  background: linear-gradient(135deg, #4f46e5, #7c6cf2);
  border-radius: 15px;
}

.settings-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.settings-title {
  display: flex;
  gap: 8px;
  align-items: baseline;
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-ink);
}

.settings-empty {
  padding: 22px 0;
  font-size: 12.5px;
  color: var(--lr-ink-3);
}

.settings-row {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding: 12px 0;
  border-bottom: 1px solid var(--lr-line);
}

.settings-row:last-child {
  border-bottom: 0;
}

@media (width <= 1100px) {
  .settings-grid {
    grid-template-columns: 1fr;
  }
}
</style>

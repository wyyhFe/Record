<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { registerAccount } from "@/api/user";
import { useUserStoreHook } from "@/store/modules/user";
import { useSiteConfigStore } from "@/store/modules/siteConfig";
import { initRouter } from "@/router/utils";
import { defaultEntryPath } from "@/utils/menu";
import { getDeviceId, getDeviceName } from "@/utils/device";
import { checkPassword, checkPhone } from "@/utils/validate";

defineOptions({ name: "LoginDialog" });

const props = defineProps<{ modelValue: boolean }>();
const emit = defineEmits<{
  (e: "update:modelValue", value: boolean): void;
  (e: "success"): void;
}>();

const router = useRouter();
const userStore = useUserStoreHook();
const siteConfig = useSiteConfigStore();

const loginTitle = "登录记录馆";
const loginSubtitle = "登录后继续记录，管理员默认进入管理台。";
const loginHint = "没有账号？点击上方「注册」即可创建。";
const showGithub = computed(() => siteConfig.bool("login.githubEnabled", true));
const showGoogle = computed(() => siteConfig.bool("login.googleEnabled", true));
const showOAuth = computed(() => showGithub.value || showGoogle.value);

const visible = computed({
  get: () => props.modelValue,
  set: value => emit("update:modelValue", value)
});

const mode = ref<"account" | "phone" | "register">("account");
const loading = ref(false);
const remember = ref(true);

const accountForm = reactive({ username: "", password: "" });
const phoneForm = reactive({ phone: "", password: "" });
const registerForm = reactive({
  phone: "",
  password: "",
  confirm: "",
  nickname: ""
});

const canSubmit = computed(() => {
  if (mode.value === "account") {
    return Boolean(accountForm.username.trim() && accountForm.password);
  }
  if (mode.value === "phone") {
    return Boolean(phoneForm.phone.trim() && phoneForm.password);
  }
  return Boolean(
    registerForm.phone.trim() && registerForm.password && registerForm.confirm
  );
});

/** 校验规则统一来自 utils/validate（与后端 RegisterRequest 一致） */
function registerProblem(): string {
  const phoneProblem = checkPhone(registerForm.phone.trim());
  if (phoneProblem) return phoneProblem;
  const passwordProblem = checkPassword(registerForm.password);
  if (passwordProblem) return passwordProblem;
  if (registerForm.password !== registerForm.confirm)
    return "两次输入的密码不一致";
  return "";
}

async function submit() {
  if (loading.value) return;
  const hintMap: Record<string, string> = {
    account: "请输入账号和密码",
    phone: "请输入手机号和密码",
    register: "请填写手机号和密码"
  };
  if (!canSubmit.value) {
    message(hintMap[mode.value], { type: "warning" });
    return;
  }

  if (mode.value === "register") {
    const problem = registerProblem();
    if (problem) {
      message(problem, { type: "warning" });
      return;
    }
  }

  loading.value = true;
  try {
    userStore.SET_ISREMEMBERED(remember.value);

    if (mode.value === "register") {
      const res = await registerAccount({
        phone: registerForm.phone.trim(),
        password: registerForm.password,
        nickname: registerForm.nickname.trim() || undefined
      });
      if (res.code !== 0) {
        message(userFacingError(res.message, "注册失败，请稍后重试"), {
          type: "error"
        });
        return;
      }
      // 注册成功后自动登录
      await userStore.loginByPhone({
        phone: registerForm.phone.trim(),
        password: registerForm.password
      });
    } else if (mode.value === "account") {
      await userStore.loginByUsername({
        username: accountForm.username.trim(),
        password: accountForm.password
      });
    } else {
      await userStore.loginByPhone({
        phone: phoneForm.phone.trim(),
        password: phoneForm.password
      });
    }

    await initRouter();
    const target = defaultEntryPath();
    visible.value = false;
    emit("success");
    accountForm.password = "";
    phoneForm.password = "";
    registerForm.password = "";
    registerForm.confirm = "";
    await router.push(target === "/login" ? "/explore" : target);
    message(mode.value === "register" ? "注册成功，已自动登录" : "登录成功", {
      type: "success"
    });
  } catch (error: any) {
    const raw = typeof error === "string" ? error : error?.message;
    message(userFacingError(raw, "登录失败，请检查账号或密码"), {
      type: "error"
    });
  } finally {
    loading.value = false;
  }
}

/** OAuth 走整页跳转；client=ADMIN 让后端回跳管理后台回调页；设备标识随 state 带回，否则回调只能随机建设备。 */
function oauthLogin(provider: "github" | "google") {
  const params = new URLSearchParams({
    client: "ADMIN",
    clientDevice: getDeviceId(),
    clientPlatform: "WEB",
    clientDeviceName: getDeviceName()
  });
  window.location.href = `/api/auth/${provider}/authorize?${params.toString()}`;
}
</script>

<template>
  <el-dialog
    v-model="visible"
    width="430px"
    align-center
    :show-close="true"
    class="login-dialog"
  >
    <div class="login-dialog-head">
      <span class="lr-mark" style="width: 36px; height: 36px; font-size: 14px">
        记
      </span>
      <div>
        <h2>{{ loginTitle }}</h2>
        <p v-if="loginSubtitle">{{ loginSubtitle }}</p>
      </div>
    </div>

    <el-tabs v-model="mode" class="login-dialog-tabs">
      <el-tab-pane label="账号登录" name="account">
        <el-form label-position="top" @submit.prevent="submit">
          <el-form-item label="账号">
            <el-input
              v-model="accountForm.username"
              size="large"
              placeholder="用户名"
              autocomplete="username"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="accountForm.password"
              size="large"
              type="password"
              show-password
              placeholder="密码"
              autocomplete="current-password"
              @keyup.enter="submit"
            />
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="手机登录" name="phone">
        <el-form label-position="top" @submit.prevent="submit">
          <el-form-item label="手机号">
            <el-input
              v-model="phoneForm.phone"
              size="large"
              placeholder="11 位手机号"
              autocomplete="tel"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="phoneForm.password"
              size="large"
              type="password"
              show-password
              placeholder="密码"
              autocomplete="current-password"
              @keyup.enter="submit"
            />
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="注册" name="register">
        <el-form label-position="top" @submit.prevent="submit">
          <el-form-item label="手机号">
            <el-input
              v-model="registerForm.phone"
              size="large"
              placeholder="11 位手机号"
              autocomplete="tel"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="registerForm.password"
              size="large"
              type="password"
              show-password
              placeholder="8-32 位，需包含字母和数字"
              autocomplete="new-password"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="确认密码">
            <el-input
              v-model="registerForm.confirm"
              size="large"
              type="password"
              show-password
              placeholder="再输入一次密码"
              autocomplete="new-password"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="昵称（可选）">
            <el-input
              v-model="registerForm.nickname"
              size="large"
              placeholder="不填则使用手机号"
              @keyup.enter="submit"
            />
          </el-form-item>
        </el-form>
      </el-tab-pane>
    </el-tabs>

    <div class="login-dialog-row">
      <el-checkbox v-model="remember">在此设备保持登录</el-checkbox>
    </div>

    <el-button
      type="primary"
      size="large"
      class="login-dialog-submit"
      :loading="loading"
      :disabled="!canSubmit"
      @click="submit"
    >
      {{ mode === "register" ? "注册并登录" : "登录" }}
    </el-button>

    <template v-if="showOAuth">
      <div class="login-dialog-divider"><span>或使用第三方账号</span></div>

      <div class="login-dialog-oauth">
        <button v-if="showGithub" type="button" @click="oauthLogin('github')">
          <svg
            viewBox="0 0 24 24"
            width="15"
            height="15"
            fill="none"
            stroke="currentColor"
            stroke-width="1.7"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path
              d="M9 19c-5 1.5-5-2.5-7-3m14 6v-3.9a3.4 3.4 0 0 0-.8-2.7c2.7-.3 5.5-1.3 5.5-6a4.6 4.6 0 0 0-1.2-3.2 4.2 4.2 0 0 0-.1-3.2s-1-.3-3.4 1.3a11.8 11.8 0 0 0-6.2 0C7.6 3.7 6.6 4 6.6 4a4.2 4.2 0 0 0-.1 3.2A4.6 4.6 0 0 0 5.3 10.4c0 4.7 2.8 5.7 5.5 6a3.4 3.4 0 0 0-.8 2.7V22"
            />
          </svg>
          GitHub
        </button>
        <button v-if="showGoogle" type="button" @click="oauthLogin('google')">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor">
            <path
              d="M12 11v2.5h5.2a4.8 4.8 0 0 1-2 3.2 6 6 0 1 1 1.7-8.3l1.9-1.9A8 8 0 1 0 12 20a7.6 7.6 0 0 0 5.5-2.2c1.6-1.6 2.4-3.9 2-6.8z"
            />
          </svg>
          Google
        </button>
      </div>
    </template>

    <p v-if="loginHint" class="login-dialog-hint">
      {{ loginHint }}
    </p>
  </el-dialog>
</template>

<style scoped lang="scss">
.login-dialog-head {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 4px 0 10px;
}

.login-dialog-head h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 650;
  color: var(--lr-ink);
  letter-spacing: -0.01em;
}

.login-dialog-head p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--lr-ink-3);
}

.login-dialog-tabs {
  margin-top: 6px;
}

.login-dialog-tabs :deep(.el-tabs__header) {
  margin-bottom: 16px;
}

.login-dialog-tabs :deep(.el-tabs__item) {
  font-size: 13.5px;
  font-weight: 500;
}

.login-dialog-row {
  margin: 2px 0 16px;
}

.login-dialog-submit {
  width: 100%;
  height: 44px;
  font-size: 14px;
  font-weight: 600;
  border-radius: 12px;
}

.login-dialog-hint {
  margin: 14px 0 0;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--lr-ink-3);
  text-align: center;
}

.login-dialog-divider {
  position: relative;
  display: flex;
  justify-content: center;
  margin: 18px 0 12px;
  font-size: 11px;
  color: var(--lr-ink-4);
}

.login-dialog-divider::before {
  position: absolute;
  top: 50%;
  right: 0;
  left: 0;
  height: 1px;
  content: "";
  background: var(--lr-line);
}

.login-dialog-divider span {
  position: relative;
  padding: 0 10px;
  background: var(--lr-surface);
}

.login-dialog-oauth {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

/* 只开了一个第三方登录时铺满整行 */
.login-dialog-oauth:has(> button:only-child) {
  grid-template-columns: 1fr;
}

.login-dialog-oauth button {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: center;
  height: 40px;
  font-size: 12.5px;
  font-weight: 500;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: 12px;
  transition:
    background 140ms ease,
    border-color 140ms ease,
    color 140ms ease;
}

.login-dialog-oauth button:hover {
  color: var(--lr-ink);
  background: var(--lr-surface-2);
  border-color: var(--lr-line-strong);
}
</style>

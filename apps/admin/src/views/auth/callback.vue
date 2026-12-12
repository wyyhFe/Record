<script setup lang="ts">
import { ref, onMounted } from "vue";
import { useRouter, useRoute } from "vue-router";
import { message } from "@/utils/message";
import { setToken } from "@/utils/auth";
import { initRouter } from "@/router/utils";
import { defaultEntryPath } from "@/utils/menu";
import { useUserStoreHook } from "@/store/modules/user";

defineOptions({
  name: "AuthCallback"
});

const router = useRouter();
const route = useRoute();
const loading = ref(true);

function parseList(value: unknown): string[] {
  if (!value) return [];
  try {
    const parsed = JSON.parse(String(value));
    return Array.isArray(parsed) ? parsed.map(String) : [String(value)];
  } catch {
    return String(value)
      .split(",")
      .map(item => item.trim())
      .filter(Boolean);
  }
}

onMounted(async () => {
  const {
    intent,
    accessToken,
    refreshToken,
    provider,
    roles,
    expiresIn,
    nickname,
    accountId,
    success,
    message: callbackMessage
  } = route.query;

  // 第三方绑定回调（client=ADMIN）：后端带 intent=bind 回跳，提示结果后直接回首页
  if (intent === "bind") {
    const providerLabel =
      String(provider ?? "").toLowerCase() === "github"
        ? "GitHub"
        : String(provider ?? "").toLowerCase() === "google"
          ? "Google"
          : "";
    if (success === "true") {
      message(`${providerLabel} 绑定成功`, { type: "success" });
    } else {
      message(
        typeof callbackMessage === "string" && callbackMessage
          ? callbackMessage
          : "绑定失败",
        { type: "error" }
      );
    }
    loading.value = false;
    router.replace(defaultEntryPath());
    return;
  }

  if (!accessToken || !refreshToken) {
    message("授权失败，未获取到登录信息", { type: "error" });
    router.push("/explore");
    return;
  }

  try {
    // 过期时间从后端参数计算，默认兜底 4 小时
    const expiresInSeconds = expiresIn ? Number(expiresIn) : 4 * 60 * 60;
    const expires = new Date(Date.now() + expiresInSeconds * 1000);

    // 复用现有 token 存储机制（含角色与账号 ID）
    setToken({
      accessToken: accessToken as string,
      refreshToken: refreshToken as string,
      expires,
      roles: parseList(roles),
      nickname: nickname ? String(nickname) : "",
      accountId: accountId ? String(accountId) : ""
    } as any);

    // 获取后端路由并跳转首页
    await initRouter();
    const providerLabel =
      provider === "github" ? "GitHub" : provider === "google" ? "Google" : "";
    message(providerLabel ? `已通过 ${providerLabel} 登录` : "登录成功", {
      type: "success"
    });
    router.push(defaultEntryPath());
  } catch (err) {
    message("登录处理失败", { type: "error" });
    router.push("/explore");
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <div class="w-full h-screen flex-c flex-col gap-4">
    <el-icon class="is-loading" :size="32" color="var(--el-color-primary)">
      <svg viewBox="0 0 1024 1024" xmlns="http://www.w3.org/2000/svg">
        <path
          d="M512 64a32 32 0 0 1 32 32v192a32 32 0 0 1-64 0V96a32 32 0 0 1 32-32zm0 640a32 32 0 0 1 32 32v192a32 32 0 0 1-64 0V736a32 32 0 0 1 32-32zm448-192a32 32 0 0 1-32 32H736a32 32 0 0 1 0-64h192a32 32 0 0 1 32 32zM288 512a32 32 0 0 1-32 32H64a32 32 0 0 1 0-64h192a32 32 0 0 1 32 32z"
          fill="currentColor"
        />
      </svg>
    </el-icon>
    <p class="text-gray-500 text-sm">正在处理登录...</p>
  </div>
</template>

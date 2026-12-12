<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDateTime } from "@/utils/format";
import {
  getIdentities,
  unbindIdentity,
  getBindAuthorizeUrl,
  type UserProfileVO
} from "@/api/profile";

defineOptions({ name: "IdentityBindingPanel" });

/** 可绑定的第三方平台（与后端 OAuthProviderRegistry 一致）。 */
const PROVIDERS = [
  { key: "github", label: "GitHub" },
  { key: "google", label: "Google" }
] as const;

const identities = ref<NonNullable<UserProfileVO["identities"]>>([]);
const loading = ref(false);
const binding = ref(false);

const boundProviders = computed(
  () =>
    new Set((identities.value ?? []).map(item => item.provider?.toLowerCase()))
);
const bindable = computed(() =>
  PROVIDERS.filter(item => !boundProviders.value.has(item.key))
);

function providerLabel(provider?: string): string {
  const key = provider?.toLowerCase();
  return (
    PROVIDERS.find(item => item.key === key)?.label ?? provider ?? "第三方"
  );
}

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getIdentities();
    if (code === 0) identities.value = data ?? [];
  } finally {
    loading.value = false;
  }
}

async function onBind(provider: string) {
  binding.value = true;
  try {
    const {
      code,
      data,
      message: msg
    } = await getBindAuthorizeUrl(provider, "ADMIN");
    if (code === 0 && data?.authorizeUrl) {
      window.location.href = data.authorizeUrl;
      return;
    }
    message(userFacingError(msg, "无法发起绑定"), { type: "error" });
  } catch (e: any) {
    message(userFacingError(e?.message, "无法发起绑定"), { type: "error" });
  } finally {
    binding.value = false;
  }
}

async function onUnbind(provider?: string) {
  if (!provider) return;
  const ok = await confirmAction(
    `解绑 ${providerLabel(provider)} 后，将无法再用该方式登录。`,
    "解绑第三方账号",
    "解绑"
  );
  if (!ok) return;
  const { code, message: msg } = await unbindIdentity(provider);
  if (code === 0) {
    message("已解绑", { type: "success" });
    await load();
  } else {
    message(userFacingError(msg, "解绑失败，请稍后重试"), { type: "error" });
  }
}

// OAuth 绑定回调统一由 /auth/callback（intent=bind）处理并回跳首页，本面板只负责列表与解绑
onMounted(load);
</script>

<template>
  <div v-loading="loading" class="identity-panel">
    <div class="identity-section-title">已绑定</div>
    <div v-if="!identities?.length" class="identity-empty">
      还没有绑定第三方账号
    </div>
    <div v-else class="identity-list">
      <div v-for="item in identities" :key="item.provider" class="identity-row">
        <div class="identity-info">
          <div class="identity-name">{{ providerLabel(item.provider) }}</div>
          <div class="identity-meta">
            {{ item.nickname || item.providerUserId || "—" }} ·
            {{ formatDateTime(item.boundAt) }}
          </div>
        </div>
        <el-button link type="danger" @click="onUnbind(item.provider)">
          解绑
        </el-button>
      </div>
    </div>

    <div
      v-if="bindable.length"
      class="identity-section-title identity-bind-title"
    >
      绑定新账号
    </div>
    <div v-if="bindable.length" class="identity-bind-list">
      <el-button
        v-for="item in bindable"
        :key="item.key"
        :loading="binding"
        @click="onBind(item.key)"
      >
        <svg
          v-if="item.key === 'github'"
          viewBox="0 0 24 24"
          width="14"
          height="14"
          fill="none"
          stroke="currentColor"
          stroke-width="1.7"
          stroke-linecap="round"
          stroke-linejoin="round"
          style="margin-right: 6px"
        >
          <path
            d="M9 19c-5 1.5-5-2.5-7-3m14 6v-3.9a3.4 3.4 0 0 0-.8-2.7c2.7-.3 5.5-1.3 5.5-6a4.6 4.6 0 0 0-1.2-3.2 4.2 4.2 0 0 0-.1-3.2s-1-.3-3.4 1.3a11.8 11.8 0 0 0-6.2 0C7.6 3.7 6.6 4 6.6 4a4.2 4.2 0 0 0-.1 3.2A4.6 4.6 0 0 0 5.3 10.4c0 4.7 2.8 5.7 5.5 6a3.4 3.4 0 0 0-.8 2.7V22"
          />
        </svg>
        <svg
          v-else
          viewBox="0 0 24 24"
          width="14"
          height="14"
          fill="currentColor"
          style="margin-right: 6px"
        >
          <path
            d="M12 11v2.5h5.2a4.8 4.8 0 0 1-2 3.2 6 6 0 1 1 1.7-8.3l1.9-1.9A8 8 0 1 0 12 20a7.6 7.6 0 0 0 5.5-2.2c1.6-1.6 2.4-3.9 2-6.8z"
          />
        </svg>
        绑定 {{ item.label }}
      </el-button>
    </div>
  </div>
</template>

<style scoped lang="scss">
.identity-panel {
  min-height: 40px;
}

.identity-section-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-3);
  margin-bottom: 8px;
}

.identity-bind-title {
  margin-top: 16px;
}

.identity-empty {
  padding: 12px 0;
  font-size: 12.5px;
  color: var(--lr-ink-4);
}

.identity-list {
  display: flex;
  flex-direction: column;
}

.identity-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px solid var(--lr-line);

  &:last-child {
    border-bottom: 0;
  }
}

.identity-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink);
}

.identity-meta {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.identity-bind-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>

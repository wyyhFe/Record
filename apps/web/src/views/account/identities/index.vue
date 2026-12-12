<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { buildBindAuthorizeUrl, fetchIdentities, unbindIdentity } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { OAUTH_PROVIDERS } from '@/constants/enums'
import type { IdentityItem } from '@/types/api'
import { confirmAction } from '@/utils/dialog'
import { formatShortDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const PROVIDER_LABELS: Record<string, string> = Object.fromEntries(
  OAUTH_PROVIDERS.map((item) => [item.provider, item.label])
)

const PROVIDER_ICONS: Record<string, string> = {
  github: 'github',
  google: 'google',
  wechat: 'wechat'
}

const identities = ref<IdentityItem[]>([])
const loading = ref(false)
const binding = ref(false)

const bindable = computed(() =>
  OAUTH_PROVIDERS.filter(
    (provider) => !identities.value.some((identity) => identity.provider === provider.provider)
  )
)

function providerLabel(provider: string): string {
  return PROVIDER_LABELS[provider] ?? provider
}

async function load(): Promise<void> {
  loading.value = true
  try {
    identities.value = await fetchIdentities()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onUnbind(identity: IdentityItem): Promise<void> {
  const ok = await confirmAction({
    title: '解绑第三方账号',
    message: `解绑后 ${providerLabel(identity.provider)} 将不能再用于登录，确定继续吗？`,
    confirmText: '解绑',
    danger: true
  })
  if (!ok) {
    return
  }
  try {
    await unbindIdentity(identity.provider)
    showSuccessToast('已解绑')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '解绑失败')
  }
}

async function onBind(provider: string): Promise<void> {
  binding.value = true
  try {
    const { authorizeUrl } = await buildBindAuthorizeUrl(provider.toLowerCase())
    window.location.href = authorizeUrl
  } catch (error) {
    binding.value = false
    showFailToast(error instanceof ApiError ? error.message : '无法发起绑定')
  }
}

onMounted(() => {
  // OAuth 绑定回调：后端 302 落回本页带 success / provider / message query
  const { success, provider, message } = route.query
  if (success === 'true' && typeof provider === 'string') {
    showSuccessToast(`${PROVIDER_LABELS[provider.toUpperCase()] ?? provider} 绑定成功`)
    // 清掉 query，防止刷新页面重复弹 toast
    router.replace({ query: {} })
  } else if (success === 'false') {
    showFailToast(typeof message === 'string' && message ? message : '绑定失败')
    router.replace({ query: {} })
  }
  void load()
})
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="账号绑定" />

    <van-loading v-if="loading && identities.length === 0" class="py-16" vertical>
      加载中…
    </van-loading>

    <template v-else>
      <section class="mt-3">
        <p class="section-title mb-2">已绑定</p>
        <EmptyState
          v-if="identities.length === 0"
          emoji="🔗"
          title="还没有绑定第三方账号"
          description="绑定后可用 GitHub / Google 快捷登录"
        />
        <div v-else class="flex flex-col gap-3">
          <article v-for="identity in identities" :key="identity.provider" class="card">
            <div class="flex items-center gap-3.5">
              <span class="tint-box tint-box--lg tint--indigo">
                <LineIcon :name="PROVIDER_ICONS[identity.provider] ?? 'link'" :size="22" />
              </span>
              <div class="min-w-0 flex-1">
                <p class="text-body font-bold text-ink">{{ providerLabel(identity.provider) }}</p>
                <p class="mt-0.5 text-meta text-ink-3">{{ identity.providerUserId }}</p>
                <p class="mt-0.5 text-meta text-ink-4">
                  绑定于 {{ formatShortDateTime(identity.boundAt) }}
                </p>
              </div>
              <AppButton variant="outline" size="small" tone="danger" @click="onUnbind(identity)">
                解绑
              </AppButton>
            </div>
          </article>
        </div>
      </section>

      <section v-if="bindable.length > 0" class="mt-6">
        <p class="section-title mb-2">绑定新账号</p>
        <div class="flex flex-col gap-3">
          <AppButton
            v-for="provider in bindable"
            :key="provider.provider"
            block
            variant="outline"
            :loading="binding"
            @click="onBind(provider.provider)"
          >
            <template #icon>
              <LineIcon :name="PROVIDER_ICONS[provider.provider] ?? 'link'" :size="16" />
            </template>
            绑定 {{ provider.label }}
          </AppButton>
        </div>
      </section>
    </template>
  </div>
</template>

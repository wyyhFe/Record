<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { buildBindAuthorizeUrl, fetchIdentities, unbindIdentity } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { OAUTH_PROVIDERS } from '@/constants/enums'
import type { IdentityItem } from '@/types/api'
import { formatShortDateTime } from '@/utils/format'
import { confirmAction } from '@/utils/dialog'
import { ElMessage } from 'element-plus'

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
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onUnbind(identity: IdentityItem): Promise<void> {
  if (
    !(await confirmAction({
      title: '解除绑定',
      message: `解绑后 ${providerLabel(identity.provider)} 将不能再用于登录，确定继续吗？`,
      danger: true
    }))
  ) {
    return
  }
  try {
    await unbindIdentity(identity.provider)
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '解绑失败')
  }
}

async function onBind(provider: string): Promise<void> {
  binding.value = true
  try {
    const { authorizeUrl } = await buildBindAuthorizeUrl(provider.toLowerCase())
    window.location.href = authorizeUrl
  } catch (error) {
    binding.value = false
    ElMessage(error instanceof ApiError ? error.message : '无法发起绑定')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'账号绑定'" sub="绑定后可用 GitHub / Google 快捷登录">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <AppEmpty v-if="loading && identities.length === 0" text="加载中…" icon="⏳" />

    <div v-else class="flex max-w-2xl flex-col gap-5">
      <section>
        <div class="section-row">
          <h3 class="text-headline font-bold text-ink">已绑定</h3>
          <span class="text-meta text-ink-3">共 {{ identities.length }} 项</span>
        </div>
        <AppEmpty v-if="identities.length === 0" text="还没有绑定第三方账号" icon="🔗" />
        <div v-else class="mt-3 flex flex-col gap-3">
          <AppCard v-for="identity in identities" :key="identity.provider">
            <div class="flex items-center gap-3.5">
              <AppTintBox tone="indigo" :size="40">
                <LineIcon :name="PROVIDER_ICONS[identity.provider] ?? 'link'" :size="22" />
              </AppTintBox>
              <div class="min-w-0 flex-1">
                <p class="text-body font-bold text-ink">{{ providerLabel(identity.provider) }}</p>
                <p class="mt-0.5 text-meta text-ink-3">{{ identity.providerUserId }}</p>
                <p class="mt-0.5 text-meta text-ink-4">
                  绑定于 {{ formatShortDateTime(identity.boundAt) }}
                </p>
              </div>
              <el-button plain class="text-danger" @click="onUnbind(identity)">解绑</el-button>
            </div>
          </AppCard>
        </div>
      </section>

      <section v-if="bindable.length > 0">
        <div class="section-row">
          <h3 class="text-headline font-bold text-ink">绑定新账号</h3>
        </div>
        <div class="mt-3 flex flex-col gap-3">
          <el-button
            v-for="provider in bindable"
            :key="provider.provider"
            plain
            :disabled="binding"
            @click="onBind(provider.provider)"
          >
            <LineIcon :name="PROVIDER_ICONS[provider.provider] ?? 'link'" :size="16" />
            绑定 {{ provider.label }}
          </el-button>
        </div>
      </section>
    </div>
  </div>
</template>

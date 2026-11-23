<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import { fetchDevices, removeDevice } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { DeviceItem } from '@/types/api'
import { confirmAction } from '@/utils/dialog'
import { formatShortDateTime } from '@/utils/format'

const devices = ref<DeviceItem[]>([])
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    devices.value = await fetchDevices()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onRemove(device: DeviceItem): Promise<void> {
  const ok = await confirmAction({
    title: '强制下线',
    message: `将「${device.deviceName}」强制下线，确定吗？`,
    confirmText: '下线',
    danger: true
  })
  if (!ok) {
    return
  }
  try {
    await removeDevice(device.id)
    showSuccessToast('已下线')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '操作失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="登录设备" />

    <van-loading v-if="loading && devices.length === 0" class="py-16" vertical>
      加载中…
    </van-loading>

    <EmptyState
      v-else-if="devices.length === 0"
      emoji="💻"
      title="暂无在线设备"
      description="登录后会在这里展示"
    />

    <div v-else class="mt-3 flex flex-col gap-3 pb-8">
      <article v-for="device in devices" :key="device.id" class="card">
        <div class="flex items-center gap-3.5">
          <span class="tint-box tint-box--lg" :class="device.current ? 'tint--indigo' : 'tint--green'">
            <LineIcon name="phone" :size="22" />
          </span>
          <div class="min-w-0 flex-1">
            <div class="flex items-center gap-2">
              <p class="truncate text-body font-bold text-ink">{{ device.deviceName }}</p>
              <span v-if="device.current" class="chip chip--primary shrink-0">当前设备</span>
            </div>
            <p class="mt-0.5 text-meta text-ink-3">
              {{ device.platformName }} · {{ device.lastIp || '未知 IP' }}
            </p>
            <p class="mt-0.5 text-meta text-ink-4">
              最近登录 {{ formatShortDateTime(device.lastLoginAt) }}
            </p>
          </div>
          <AppButton
            v-if="!device.current"
            variant="outline"
            size="small"
            tone="danger"
            @click="onRemove(device)"
          >
            下线
          </AppButton>
        </div>
      </article>
    </div>
  </div>
</template>

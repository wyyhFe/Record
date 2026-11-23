<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchDevices, removeDevice } from '@/api/auth'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { DeviceItem } from '@/types/api'
import { formatShortDateTime } from '@/utils/format'
import { confirmAction } from '@/utils/dialog'
import { ElMessage } from 'element-plus'

const router = useRouter()

const devices = ref<DeviceItem[]>([])
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    devices.value = await fetchDevices()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onRemove(device: DeviceItem): Promise<void> {
  if (!(await confirmAction({ title: '强制下线', message: `将「${device.deviceName}」强制下线，确定吗？`, danger: true }))) {
    return
  }
  try {
    await removeDevice(device.id)
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '操作失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'登录设备'" sub="登录后会在这里展示">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <AppEmpty v-if="loading && devices.length === 0" text="加载中…" icon="⏳" />
    <AppEmpty v-else-if="devices.length === 0" text="暂无在线设备" icon="📱" />

    <div v-else class="flex max-w-2xl flex-col gap-3">
      <AppCard v-for="device in devices" :key="device.id">
        <div class="flex items-center gap-3.5">
          <AppTintBox :tone="device.current ? 'indigo' : 'green'" :size="40">
            <LineIcon name="phone" :size="22" />
          </AppTintBox>
          <div class="min-w-0 flex-1">
            <div class="flex items-center gap-2">
              <p class="truncate text-body font-bold text-ink">{{ device.deviceName }}</p>
              <el-tag v-if="device.current" type="primary" size="small">当前设备</el-tag>
            </div>
            <p class="mt-0.5 text-meta text-ink-3">
              {{ device.platformName }} · {{ device.lastIp || '未知 IP' }}
            </p>
            <p class="mt-0.5 text-meta text-ink-4">
              最近登录 {{ formatShortDateTime(device.lastLoginAt) }}
            </p>
          </div>
          <el-button
            v-if="!device.current"
            plain
            class="text-danger"
            @click="onRemove(device)"
          >
            下线
          </el-button>
        </div>
      </AppCard>
    </div>
  </div>
</template>

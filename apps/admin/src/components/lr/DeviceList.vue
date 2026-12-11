<script setup lang="ts">
import { formatDateTime } from "@/utils/format";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import type { DeviceVO } from "@/api/profile";

defineOptions({ name: "DeviceList" });

withDefaults(
  defineProps<{
    devices: DeviceVO[];
    loading?: boolean;
  }>(),
  { loading: false }
);

const emit = defineEmits<{ (e: "remove", item: DeviceVO): void }>();

/** 平台 code → 展示名（后端 platformName 只有枚举名，中文在前端收敛） */
const PLATFORM_LABELS: Record<number, string> = {
  1: "网页端",
  2: "管理后台",
  3: "安卓"
};

function platformLabel(item: DeviceVO): string {
  return PLATFORM_LABELS[item.platform ?? 0] || item.platformName || "未知平台";
}
</script>

<template>
  <div v-loading="loading" class="lr-device-list">
    <LrEmpty
      v-if="devices.length === 0"
      title="暂无登录记录"
      description="当前设备会显示在这里。"
    />
    <div v-for="item in devices" :key="item.id" class="lr-device-row">
      <div class="lr-device-main">
        <div class="lr-device-name">
          <span class="lr-device-text">{{
            item.deviceName || "未知设备"
          }}</span>
          <span v-if="item.current" class="lr-device-tag">当前设备</span>
        </div>
        <div class="lr-device-meta">
          {{ platformLabel(item) }} · {{ item.lastIp || "未知 IP" }} ·
          {{ formatDateTime(item.lastLoginAt) }}
        </div>
      </div>
      <el-button
        v-if="!item.current"
        link
        type="danger"
        @click="emit('remove', item)"
      >
        移除
      </el-button>
    </div>
  </div>
</template>

<style scoped lang="scss">
/* 设备多时仅列表内部滚动，弹窗/卡片不再被撑高；底部留白避免最后一行贴着页脚 */
.lr-device-list {
  max-height: 260px;
  padding-bottom: 6px;
  overflow-y: auto;
}

.lr-device-row {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 10px 0;
  border-bottom: 1px solid var(--lr-line);

  &:last-child {
    border-bottom: none;
  }
}

.lr-device-main {
  flex: 1;
  min-width: 0;
}

.lr-device-name {
  display: flex;
  gap: 8px;
  align-items: center;
}

.lr-device-text {
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.lr-device-tag {
  flex: 0 0 auto;
  padding: 1px 6px;
  font-size: 10.5px;
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
  border-radius: 6px;
}

.lr-device-meta {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}
</style>

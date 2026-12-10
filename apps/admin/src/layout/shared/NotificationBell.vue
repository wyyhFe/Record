<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { Bell } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { getToken } from "@/utils/auth";
import {
  getNotifications,
  getUnreadCount,
  markAllNotificationsRead,
  type NotificationVO
} from "@/api/reminder";

defineOptions({ name: "NotificationBell" });

const badge = ref(0);
const loading = ref(false);
const notifications = ref<NotificationVO[]>([]);
const loaded = ref(false);

const hasUnread = computed(() => badge.value > 0);

async function refreshBadge() {
  if (!getToken()) return;
  try {
    const { code, data } = await getUnreadCount();
    if (code === 0) badge.value = Number(data ?? 0);
  } catch {
    // 通知不是关键路径，失败静默
  }
}

async function loadList() {
  if (loaded.value) return;
  loading.value = true;
  try {
    const { code, data } = await getNotifications({
      unreadOnly: false,
      limit: 6
    });
    if (code === 0) notifications.value = data ?? [];
    loaded.value = true;
  } finally {
    loading.value = false;
  }
}

async function onReadAll() {
  const { code } = await markAllNotificationsRead();
  if (code === 0) {
    message("已全部标记为已读", { type: "success" });
    badge.value = 0;
    notifications.value = notifications.value.map(item => ({
      ...item,
      readFlag: true
    }));
  }
}

function timeOf(value?: string) {
  return value ? dayjs(value).format("MM-DD HH:mm") : "";
}

onMounted(refreshBadge);
</script>

<template>
  <el-popover
    trigger="click"
    placement="bottom-end"
    :width="340"
    popper-class="lr-notice-pop"
    @show="loadList"
  >
    <template #reference>
      <button class="lr-icon-btn" type="button" aria-label="站内通知">
        <el-badge :is-dot="hasUnread" :offset="[-2, 2]">
          <el-icon :size="17"><Bell /></el-icon>
        </el-badge>
      </button>
    </template>

    <div style="padding: 4px 2px 0">
      <div
        class="lr-row"
        style="justify-content: space-between; margin-bottom: 6px"
      >
        <strong style="font-size: 13px">站内通知</strong>
        <el-button
          v-if="hasUnread"
          link
          type="primary"
          size="small"
          @click="onReadAll"
        >
          全部已读
        </el-button>
      </div>
      <div v-loading="loading">
        <div
          v-if="notifications.length === 0"
          class="lr-empty"
          style="padding: 28px 8px"
        >
          <div class="lr-empty-title">暂时没有通知</div>
          <div class="lr-empty-desc">提醒触达后会出现在这里。</div>
        </div>
        <div
          v-for="item in notifications"
          :key="item.id"
          style="padding: 9px 2px; border-bottom: 1px solid var(--lr-line)"
        >
          <div class="lr-row" style="justify-content: space-between; gap: 8px">
            <span
              class="lr-strong"
              style="font-size: 12.5px"
              :style="{
                color: item.readFlag ? 'var(--lr-ink-2)' : 'var(--lr-ink)'
              }"
            >
              {{ item.title }}
            </span>
            <span class="lr-muted lr-nowrap" style="font-size: 11px">
              {{ timeOf(item.createdAt) }}
            </span>
          </div>
          <div
            class="lr-muted"
            style="margin-top: 3px; font-size: 12px; line-height: 1.6"
          >
            {{ item.content }}
          </div>
        </div>
      </div>
    </div>
  </el-popover>
</template>

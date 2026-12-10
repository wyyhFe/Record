<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import {
  getNotifications,
  getUnreadCount,
  markAllNotificationsRead,
  markNotificationRead,
  type NotificationVO
} from "@/api/reminder";

defineOptions({ name: "MeNotifications" });

const loading = ref(false);
const rows = ref<NotificationVO[]>([]);
const unread = ref(0);

const hasUnread = computed(() => unread.value > 0);

async function load() {
  loading.value = true;
  try {
    const [listRes, countRes] = await Promise.all([
      getNotifications({ unreadOnly: false, limit: 100 }),
      getUnreadCount()
    ]);
    if (listRes.code === 0) rows.value = listRes.data ?? [];
    if (countRes.code === 0) unread.value = Number(countRes.data ?? 0);
  } finally {
    loading.value = false;
  }
}

async function readOne(item: NotificationVO) {
  if (item.readFlag) return;
  const { code } = await markNotificationRead(item.id);
  if (code === 0) {
    item.readFlag = true;
    unread.value = Math.max(0, unread.value - 1);
  }
}

async function readAll() {
  const { code } = await markAllNotificationsRead();
  if (code === 0) {
    message("已全部标记为已读", { type: "success" });
    rows.value = rows.value.map(row => ({ ...row, readFlag: true }));
    unread.value = 0;
  }
}

function timeOf(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm") : "";
}

onMounted(load);
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">消息中心</h1>
        <p class="uc-subtitle">提醒、月报与纪念日通知都会汇总在这里。</p>
      </div>
      <el-button v-if="hasUnread" round @click="readAll">全部已读</el-button>
    </div>

    <div v-loading="loading">
      <div v-if="rows.length === 0" class="uc-card uc-empty">
        <div class="uc-empty-title">暂时没有通知</div>
        <p class="uc-empty-desc">提醒触达后会出现在这里。</p>
      </div>

      <div v-else class="notice-list">
        <article
          v-for="item in rows"
          :key="item.id"
          class="uc-card notice-row"
          :class="{ 'is-unread': !item.readFlag }"
          @click="readOne(item)"
        >
          <div class="notice-main">
            <div class="notice-title">
              <span v-if="!item.readFlag" class="notice-dot" />
              {{ item.title }}
            </div>
            <p class="notice-content">{{ item.content }}</p>
          </div>
          <span class="notice-time lr-num">{{ timeOf(item.createdAt) }}</span>
        </article>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.notice-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.notice-row {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  justify-content: space-between;
  padding: 16px 18px;
  cursor: pointer;
  transition: box-shadow 160ms ease;
}

.notice-row:hover {
  box-shadow: var(--lr-shadow-float);
}

.notice-row.is-unread {
  border-color: rgb(79 70 229 / 28%);
}

.notice-main {
  min-width: 0;
}

.notice-title {
  display: flex;
  gap: 7px;
  align-items: center;
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-ink);
}

.notice-row:not(.is-unread) .notice-title {
  color: var(--lr-ink-2);
  font-weight: 500;
}

.notice-dot {
  width: 7px;
  height: 7px;
  background: var(--lr-primary);
  border-radius: 50%;
}

.notice-content {
  margin: 6px 0 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lr-ink-3);
}

.notice-time {
  flex: 0 0 auto;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}
</style>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { Bell } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { getToken } from "@/utils/auth";
import { useLoggedIn } from "@/composables/useLoggedIn";
import {
  getNotifications,
  getUnreadCount,
  markAllNotificationsRead,
  notificationStreamUrl,
  type NotificationVO
} from "@/api/reminder";

defineOptions({ name: "NotificationBell" });

/** 轮询回退间隔：SSE 没连上时按这个频率刷新未读数 */
const POLL_INTERVAL_MS = 30_000;
/** SSE 重连退避：3s 起翻倍，封顶 30s */
const RECONNECT_BASE_MS = 3_000;
const RECONNECT_MAX_MS = 30_000;
/** 弹层里展示的条数 */
const LIST_LIMIT = 6;

const loggedIn = useLoggedIn();
const router = useRouter();
const popoverRef = ref();

/** 弹层只看最新几条，完整列表在消息中心整页 */
function openAll() {
  popoverRef.value?.hide();
  router.push("/me/notifications");
}

const badge = ref(0);
const loading = ref(false);
const notifications = ref<NotificationVO[]>([]);
const loaded = ref(false);

const hasUnread = computed(() => badge.value > 0);

/** 首次点铃铛时申请桌面通知权限；用户拒绝或浏览器不支持都静默跳过 */
function ensureDesktopPermission() {
  if (typeof Notification === "undefined") return;
  if (Notification.permission !== "default") return;
  Notification.requestPermission().catch(() => {});
}

function notifyDesktop(item: NotificationVO) {
  if (typeof Notification === "undefined") return;
  if (Notification.permission !== "granted") return;
  // 页面在前台时不打扰，铃铛本身已经变红
  if (!document.hidden) return;
  try {
    new Notification(item.title || "站内通知", {
      body: item.content ?? "",
      tag: String(item.id)
    });
  } catch {
    // 桌面通知失败不影响站内提示
  }
}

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
      limit: LIST_LIMIT
    });
    if (code === 0) notifications.value = data ?? [];
    loaded.value = true;
  } catch {
    // 失败提示由请求拦截器统一弹，这里只保证不抛未处理的 rejection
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

function openPanel() {
  ensureDesktopPermission();
  loadList();
}

function timeOf(value?: string) {
  return value ? dayjs(value).format("MM-DD HH:mm") : "";
}

// ==================== 轮询回退 ====================
let pollTimer: ReturnType<typeof setInterval> | null = null;

function startPolling() {
  if (pollTimer) return;
  pollTimer = setInterval(refreshBadge, POLL_INTERVAL_MS);
}

function stopPolling() {
  if (!pollTimer) return;
  clearInterval(pollTimer);
  pollTimer = null;
}

// ==================== SSE 长连接 ====================
let source: EventSource | null = null;
let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
let reconnectDelay = RECONNECT_BASE_MS;
/** 主动关闭（登出/卸载）时不再重连 */
let closedByUs = false;

function onNotificationEvent(event: MessageEvent) {
  let payload: NotificationVO | null = null;
  try {
    payload = JSON.parse(event.data) as NotificationVO;
  } catch {
    payload = null;
  }
  // 未读数直接 +1，不依赖 payload：推送顺序与轮询刷新可能交错，以服务端计数为准的那次刷新会覆盖它
  badge.value += 1;
  if (payload) {
    notifications.value = [payload, ...notifications.value].slice(
      0,
      LIST_LIMIT
    );
    loaded.value = true;
    notifyDesktop(payload);
  }
}

function closeStream() {
  closedByUs = true;
  if (reconnectTimer) {
    clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
  if (source) {
    source.close();
    source = null;
  }
}

function scheduleReconnect() {
  if (closedByUs || reconnectTimer) return;
  const delay = reconnectDelay;
  reconnectDelay = Math.min(reconnectDelay * 2, RECONNECT_MAX_MS);
  reconnectTimer = setTimeout(() => {
    reconnectTimer = null;
    if (!getToken()) return;
    connectStream();
  }, delay);
}

function connectStream() {
  const token = getToken();
  // 访客不建连接；环境不支持 EventSource 就只能靠轮询
  if (!token?.accessToken || typeof EventSource === "undefined") {
    startPolling();
    return;
  }

  closeStream();
  closedByUs = false;

  const es = new EventSource(notificationStreamUrl(token.accessToken));
  source = es;

  es.addEventListener("ready", () => {
    // 通道通了就停轮询；顺手对齐一次未读数，避免断线期间漏掉的计数
    reconnectDelay = RECONNECT_BASE_MS;
    stopPolling();
    refreshBadge();
  });

  es.addEventListener("notification", onNotificationEvent);

  es.onerror = () => {
    es.close();
    if (source === es) source = null;
    // 断开期间退回轮询，保证未读数不掉队
    startPolling();
    scheduleReconnect();
  };
}

function start() {
  refreshBadge();
  // 先轮询兜底，SSE 收到 ready 后自动停掉
  startPolling();
  connectStream();
}

function stop() {
  stopPolling();
  closeStream();
  badge.value = 0;
  notifications.value = [];
  loaded.value = false;
}

watch(
  loggedIn,
  value => {
    if (value) start();
    else stop();
  },
  { immediate: true }
);

onBeforeUnmount(() => {
  stopPolling();
  closeStream();
});
</script>

<template>
  <el-popover
    ref="popoverRef"
    trigger="click"
    placement="bottom-end"
    :width="340"
    popper-class="lr-notice-pop"
    @show="openPanel"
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
      <div
        v-if="loggedIn"
        style="
          display: flex;
          justify-content: center;
          padding-top: 10px;
          border-top: 1px solid var(--lr-line);
        "
      >
        <el-button link type="primary" size="small" @click="openAll">
          查看全部
        </el-button>
      </div>
    </div>
  </el-popover>
</template>

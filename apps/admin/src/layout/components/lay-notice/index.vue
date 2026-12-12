<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { Bell } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { getToken } from "@/utils/auth";
import { useLoggedIn } from "@/composables/useLoggedIn";
import {
  getNotifications,
  getUnreadCount,
  markAllNotificationsRead,
  markNotificationRead,
  notificationStreamUrl,
  type NotificationVO
} from "@/api/reminder";

defineOptions({ name: "NotificationBell" });

type PopoverPlacement =
  | "auto"
  | "left"
  | "right"
  | "bottom"
  | "top"
  | "auto-start"
  | "auto-end"
  | "top-start"
  | "top-end"
  | "bottom-start"
  | "bottom-end"
  | "right-start"
  | "right-end"
  | "left-start"
  | "left-end";

const props = withDefaults(
  defineProps<{
    /** 左侧栏快捷项形态：图标 + 文字 */
    rail?: boolean;
    /** 普通按钮形态的 class */
    triggerClass?: string;
    iconSize?: number;
    /** 铃铛在页面底部时用 right-end，弹层向右上方展开 */
    placement?: PopoverPlacement;
  }>(),
  {
    rail: false,
    triggerClass: "lr-icon-btn",
    iconSize: 17,
    placement: "bottom-end"
  }
);

/** 轮询回退间隔：SSE 没连上时按这个频率刷新未读数 */
const POLL_INTERVAL_MS = 30_000;
/** SSE 重连退避：3s 起翻倍，封顶 30s */
const RECONNECT_BASE_MS = 3_000;
const RECONNECT_MAX_MS = 30_000;
/** 气泡里展示的条数（合并独立消息页后适当放大） */
const LIST_LIMIT = 20;

const loggedIn = useLoggedIn();
const popoverRef = ref();

const badge = ref(0);
const loading = ref(false);
const notifications = ref<NotificationVO[]>([]);
const filter = ref<"all" | "unread">("all");

const tabs = [
  { key: "all" as const, label: "全部" },
  { key: "unread" as const, label: "未读" }
];

/**
 * 气泡挂在页面左下/右下的固定栏里，默认按 clippingParents 计算边界时，
 * 弹层自身撑宽文档会让首次定位误判「右边还有空间」而不翻转。
 * 这里显式以 viewport 为边界，窄屏时自动翻到左侧/上方。
 */
const popperOptions = {
  modifiers: [
    {
      name: "preventOverflow",
      options: { boundary: "viewport", rootBoundary: "viewport", padding: 10 }
    },
    {
      name: "flip",
      options: {
        fallbackPlacements: ["left-end", "top-end", "bottom-end"]
      }
    }
  ]
};

const hasUnread = computed(() => badge.value > 0);
const visibleNotifications = computed(() =>
  filter.value === "unread"
    ? notifications.value.filter(item => !item.readFlag)
    : notifications.value
);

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
  loading.value = true;
  try {
    const { code, data } = await getNotifications({
      unreadOnly: false,
      limit: LIST_LIMIT
    });
    if (code === 0) notifications.value = data ?? [];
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

/** 点单条即已读；通知没有跳转目标，只更新状态 */
async function onReadOne(item: NotificationVO) {
  if (item.readFlag) return;
  const { code } = await markNotificationRead(item.id);
  if (code === 0) {
    item.readFlag = true;
    badge.value = Math.max(0, badge.value - 1);
  }
}

function openPanel() {
  ensureDesktopPermission();
  refreshBadge();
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
    :placement="props.placement"
    :popper-options="popperOptions"
    :width="360"
    popper-class="lr-notice-pop"
    @show="openPanel"
  >
    <template #reference>
      <button
        :class="props.rail ? 'uc-rail-item uc-rail-action' : props.triggerClass"
        type="button"
        aria-label="站内通知"
      >
        <template v-if="props.rail">
          <span class="uc-rail-icon">
            <el-badge :is-dot="hasUnread" :offset="[-2, 2]">
              <el-icon :size="18"><Bell /></el-icon>
            </el-badge>
          </span>
          <span class="uc-rail-label">通知</span>
        </template>
        <el-badge v-else :is-dot="hasUnread" :offset="[-2, 2]">
          <el-icon :size="props.iconSize"><Bell /></el-icon>
        </el-badge>
      </button>
    </template>

    <div class="notice-panel">
      <div class="notice-head">
        <div class="notice-title">
          通知
          <span v-if="hasUnread" class="notice-unread">{{ badge }}</span>
        </div>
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

      <div class="notice-tabs">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="notice-tab"
          :class="{ 'is-active': filter === tab.key }"
          @click="filter = tab.key"
        >
          {{ tab.label }}
        </button>
      </div>

      <div v-loading="loading" class="notice-list">
        <div
          v-if="visibleNotifications.length === 0"
          class="lr-empty"
          style="padding: 28px 8px"
        >
          <div class="lr-empty-title">
            {{ filter === "unread" ? "没有未读通知" : "暂时没有通知" }}
          </div>
          <div class="lr-empty-desc">提醒触达后会出现在这里。</div>
        </div>
        <button
          v-for="item in visibleNotifications"
          :key="item.id"
          type="button"
          class="notice-item"
          :class="{ 'is-unread': !item.readFlag }"
          @click="onReadOne(item)"
        >
          <span v-if="!item.readFlag" class="notice-dot" />
          <span class="notice-item-main">
            <span class="notice-item-title">{{ item.title }}</span>
            <span class="notice-item-content">{{ item.content }}</span>
          </span>
          <span class="notice-item-time">
            {{ timeOf(item.createdAt) }}
          </span>
        </button>
      </div>
    </div>
  </el-popover>
</template>

<style scoped lang="scss">
.notice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.notice-title {
  display: flex;
  gap: 6px;
  align-items: center;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink);
}

.notice-unread {
  min-width: 16px;
  height: 16px;
  padding: 0 5px;
  font-size: 10.5px;
  font-variant-numeric: tabular-nums;
  line-height: 16px;
  color: #fff;
  text-align: center;
  background: var(--lr-danger);
  border-radius: 999px;
}

.notice-tabs {
  display: flex;
  gap: 4px;
  padding: 3px;
  margin-bottom: 6px;
  background: var(--lr-surface-soft);
  border-radius: 9px;
}

.notice-tab {
  flex: 1;
  height: 26px;
  font-size: 12px;
  color: var(--lr-ink-3);
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: 7px;
}

.notice-tab:hover {
  color: var(--lr-ink);
}

.notice-tab.is-active {
  color: var(--lr-primary);
  background: var(--lr-surface);
  box-shadow: 0 1px 2px rgb(20 23 42 / 8%);
}

.notice-list {
  max-height: 340px;
  overflow-y: auto;
}

.notice-item {
  display: flex;
  gap: 9px;
  align-items: flex-start;
  width: 100%;
  padding: 9px 6px;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-bottom: 1px solid var(--lr-line);
}

.notice-item:hover {
  background: var(--lr-surface-soft);
}

.notice-dot {
  flex: 0 0 auto;
  width: 7px;
  height: 7px;
  margin-top: 5px;
  background: var(--lr-primary);
  border-radius: 50%;
}

.notice-item-main {
  flex: 1;
  min-width: 0;
}

.notice-item-title {
  display: block;
  overflow: hidden;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--lr-ink-2);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notice-item.is-unread .notice-item-title {
  color: var(--lr-ink);
}

.notice-item-content {
  display: block;
  margin-top: 3px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--lr-ink-3);
}

.notice-item-time {
  flex: 0 0 auto;
  font-size: 11px;
  color: var(--lr-ink-4);
}
</style>

import { http } from "@/utils/http";
import type { ApiResult } from "./diary";

export type NotificationVO = {
  id: number | string;
  businessType?: number;
  businessDate?: string;
  targetId?: number | string;
  title: string;
  content: string;
  readFlag?: boolean;
  createdAt?: string;
};

export type ReminderSettingsVO = {
  diaryReminderEnabled?: boolean;
  ledgerDailyReminderEnabled?: boolean;
  ledgerMonthlyReminderEnabled?: boolean;
  memorialReminderEnabled?: boolean;
};

/** 当前账号站内通知 */
export const getNotifications = (params?: {
  unreadOnly?: boolean;
  limit?: number;
}) => {
  return http.request<ApiResult<NotificationVO[]>>("get", "/notifications", {
    params
  });
};

/** 轮询/心跳这类后台请求：失败不弹全局提示，否则服务不可用时会反复打扰 */
export const getUnreadCount = () => {
  return http.request<ApiResult<number>>(
    "get",
    "/notifications/unread-count",
    undefined,
    { silent: true }
  );
};

export const markNotificationRead = (id: number | string) => {
  return http.request<ApiResult<void>>("put", `/notifications/${id}/read`);
};

export const markAllNotificationsRead = () => {
  return http.request<ApiResult<number>>("put", "/notifications/read-all");
};

/**
 * 站内通知 SSE 长连接地址。
 *
 * 浏览器 EventSource 不能自定义请求头，accessToken 只能放查询参数；
 * 后端 JwtAuthenticationFilter 仅对 `/notifications/stream` 接受 `?token=`。
 */
export const notificationStreamUrl = (accessToken: string) => {
  return `/api/notifications/stream?token=${encodeURIComponent(accessToken)}`;
};

export const getReminderSettings = () => {
  return http.request<ApiResult<ReminderSettingsVO>>(
    "get",
    "/reminders/settings"
  );
};

export const saveReminderSettings = (data: ReminderSettingsVO) => {
  return http.request<ApiResult<ReminderSettingsVO>>(
    "put",
    "/reminders/settings",
    { data }
  );
};

export const triggerMyReminder = (
  scene: "diary" | "ledger" | "monthly" | "memorial"
) => {
  return http.request<ApiResult<any>>("post", `/reminders/trigger/${scene}`);
};

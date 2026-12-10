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

export const getUnreadCount = () => {
  return http.request<ApiResult<number>>("get", "/notifications/unread-count");
};

export const markNotificationRead = (id: number | string) => {
  return http.request<ApiResult<void>>("put", `/notifications/${id}/read`);
};

export const markAllNotificationsRead = () => {
  return http.request<ApiResult<number>>("put", "/notifications/read-all");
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

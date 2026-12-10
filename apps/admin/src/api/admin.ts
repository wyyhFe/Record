import { http } from "@/utils/http";
import type {
  ApiResult,
  PageResult,
  DiaryVO,
  DiarySaveRequest,
  TagRef
} from "./diary";
import type { CheckinRecordVO, CheckinTaskVO } from "./checkin";
import type { LedgerBookVO, LedgerEntryVO } from "./ledger";
import type { MemorialVO } from "./memorial";

export type AccountOption = {
  id: string;
  nickname: string;
  avatarPath?: string;
  status?: string;
};

export type TagVO = TagRef & {
  templateId?: string;
  icon?: string;
  moduleType?: number;
  ledgerType?: number;
};

export type RecycleItemVO = {
  id: number | string;
  /** 1=日记 2=记账流水 */
  resourceType: number;
  resourceId: number | string;
  deletedAt?: string;
  expireAt?: string;
  title?: string;
  subtitle?: string;
};

type PageQuery = { current?: number; size?: number };

// ==================== 账号 ====================

export const getAdminAccounts = (params?: {
  keyword?: string;
  limit?: number;
}) => {
  return http.request<ApiResult<AccountOption[]>>("get", "/admin/accounts", {
    params
  });
};

// ==================== 日记 ====================

export const getAdminDiaries = (
  params: PageQuery & {
    accountId: string | number;
    keyword?: string;
    visibility?: string;
    tagId?: string | number;
  }
) => {
  return http.request<PageResult<DiaryVO>>("get", "/admin/diaries", { params });
};

export const getAdminDiaryDetail = (
  accountId: string | number,
  id: string | number
) => {
  return http.request<ApiResult<DiaryVO>>("get", `/admin/diaries/${id}`, {
    params: { accountId }
  });
};

export const deleteAdminDiary = (
  accountId: string | number,
  id: string | number
) => {
  return http.request<ApiResult<void>>("delete", `/admin/diaries/${id}`, {
    params: { accountId }
  });
};

/** 跨账号新建日记（管理员/编辑者代账号写） */
export const createAdminDiary = (
  accountId: string | number,
  data: DiarySaveRequest
) => {
  return http.request<ApiResult<DiaryVO>>("post", "/admin/diaries", {
    params: { accountId },
    data
  });
};

/** 跨账号更新日记 */
export const updateAdminDiary = (
  accountId: string | number,
  id: string | number,
  data: DiarySaveRequest
) => {
  return http.request<ApiResult<DiaryVO>>("put", `/admin/diaries/${id}`, {
    params: { accountId },
    data
  });
};

// ==================== 打卡 ====================

export const getAdminCheckinTasks = (
  params: PageQuery & { accountId: string | number; name?: string }
) => {
  return http.request<PageResult<CheckinTaskVO>>(
    "get",
    "/admin/checkin/tasks",
    {
      params
    }
  );
};

export const createAdminCheckinTask = (
  accountId: string | number,
  data: { name: string; description?: string; startDate?: string }
) => {
  return http.request<ApiResult<CheckinTaskVO>>(
    "post",
    "/admin/checkin/tasks",
    {
      params: { accountId },
      data
    }
  );
};

export const updateAdminCheckinTask = (
  accountId: string | number,
  taskId: string | number,
  data: { name: string; description?: string; startDate?: string }
) => {
  return http.request<ApiResult<CheckinTaskVO>>(
    "put",
    `/admin/checkin/tasks/${taskId}`,
    { params: { accountId }, data }
  );
};

export const deleteAdminCheckinTask = (
  accountId: string | number,
  taskId: string | number
) => {
  return http.request<ApiResult<void>>(
    "delete",
    `/admin/checkin/tasks/${taskId}`,
    { params: { accountId } }
  );
};

export const getAdminCheckinRecords = (
  params: PageQuery & {
    accountId: string | number;
    taskName?: string;
    checkinDate?: string;
  }
) => {
  return http.request<PageResult<CheckinRecordVO>>(
    "get",
    "/admin/checkin/records",
    { params }
  );
};

// ==================== 记账 ====================

export const getAdminLedgerBooks = (
  params: PageQuery & { accountId: string | number }
) => {
  return http.request<PageResult<LedgerBookVO>>("get", "/admin/ledger/books", {
    params
  });
};

export const createAdminLedgerBook = (
  accountId: string | number,
  data: { name: string; description?: string }
) => {
  return http.request<ApiResult<LedgerBookVO>>("post", "/admin/ledger/books", {
    params: { accountId },
    data
  });
};

export const getAdminLedgerEntries = (
  params: PageQuery & {
    accountId: string | number;
    year: number;
    month?: number;
    bookId?: string | number;
  }
) => {
  return http.request<PageResult<LedgerEntryVO>>(
    "get",
    "/admin/ledger/entries",
    { params }
  );
};

export const createAdminLedgerEntry = (
  accountId: string | number,
  data: {
    bookId: string | number;
    type: 1 | 2;
    amount: number;
    entryDate: string;
    remark?: string;
    tagIds?: Array<string | number>;
  }
) => {
  return http.request<ApiResult<LedgerEntryVO>>(
    "post",
    "/admin/ledger/entries",
    { params: { accountId }, data }
  );
};

export const updateAdminLedgerEntry = (
  accountId: string | number,
  id: string | number,
  data: {
    bookId: string | number;
    type: 1 | 2;
    amount: number;
    entryDate: string;
    remark?: string;
    tagIds?: Array<string | number>;
  }
) => {
  return http.request<ApiResult<LedgerEntryVO>>(
    "put",
    `/admin/ledger/entries/${id}`,
    { params: { accountId }, data }
  );
};

export const deleteAdminLedgerEntry = (
  accountId: string | number,
  id: string | number
) => {
  return http.request<ApiResult<void>>(
    "delete",
    `/admin/ledger/entries/${id}`,
    { params: { accountId } }
  );
};

// ==================== 纪念日 ====================

export const getAdminMemorials = (
  params: PageQuery & { accountId: string | number }
) => {
  return http.request<PageResult<MemorialVO>>("get", "/admin/memorials", {
    params
  });
};

export const createAdminMemorial = (
  accountId: string | number,
  data: {
    title: string;
    type?: string;
    memorialDate: string;
    annualRepeat?: boolean;
    remark?: string;
  }
) => {
  return http.request<ApiResult<MemorialVO>>("post", "/admin/memorials", {
    params: { accountId },
    data
  });
};

export const updateAdminMemorial = (
  accountId: string | number,
  id: string | number,
  data: {
    title: string;
    type?: string;
    memorialDate: string;
    annualRepeat?: boolean;
    remark?: string;
  }
) => {
  return http.request<ApiResult<MemorialVO>>("put", `/admin/memorials/${id}`, {
    params: { accountId },
    data
  });
};

export const deleteAdminMemorial = (
  accountId: string | number,
  id: string | number
) => {
  return http.request<ApiResult<void>>("delete", `/admin/memorials/${id}`, {
    params: { accountId }
  });
};

// ==================== 回收站 ====================

export const getAdminRecycleBin = (accountId: string | number) => {
  return http.request<ApiResult<RecycleItemVO[]>>("get", "/admin/recycle-bin", {
    params: { accountId }
  });
};

export const restoreAdminRecycle = (
  accountId: string | number,
  recycleId: string | number
) => {
  return http.request<ApiResult<void>>(
    "post",
    `/admin/recycle-bin/${recycleId}/restore`,
    { params: { accountId } }
  );
};

export const forceDeleteAdminRecycle = (
  accountId: string | number,
  recycleId: string | number
) => {
  return http.request<ApiResult<void>>(
    "delete",
    `/admin/recycle-bin/${recycleId}`,
    { params: { accountId } }
  );
};

// ==================== 标签 ====================

export const getAdminTags = (params: {
  accountId: string | number;
  moduleType?: number;
  ledgerType?: number;
}) => {
  return http.request<ApiResult<TagVO[]>>("get", "/admin/tags", { params });
};

export const getAdminTagTemplates = (params?: {
  moduleType?: number;
  ledgerType?: number;
}) => {
  return http.request<ApiResult<TagVO[]>>("get", "/admin/tag-templates", {
    params
  });
};

export const createAdminTag = (
  accountId: string | number,
  data: {
    name: string;
    color?: string;
    icon?: string;
    moduleType: number;
    ledgerType?: number;
  }
) => {
  return http.request<ApiResult<TagVO>>("post", "/admin/tags", {
    params: { accountId },
    data
  });
};

export const createAdminTagFromTemplate = (
  accountId: string | number,
  data: {
    templateId: string | number;
    name?: string;
    color?: string;
    icon?: string;
  }
) => {
  return http.request<ApiResult<TagVO>>("post", "/admin/tags/from-template", {
    params: { accountId },
    data
  });
};

export const updateAdminTag = (
  accountId: string | number,
  id: string | number,
  data: { name?: string; color?: string; icon?: string; ledgerType?: number }
) => {
  return http.request<ApiResult<TagVO>>("put", `/admin/tags/${id}`, {
    params: { accountId },
    data
  });
};

export const deleteAdminTag = (
  accountId: string | number,
  id: string | number
) => {
  return http.request<ApiResult<void>>("delete", `/admin/tags/${id}`, {
    params: { accountId }
  });
};

// ==================== 提醒 / 通知 ====================

export type ReminderSettingsVO = {
  diaryReminderEnabled?: boolean;
  ledgerDailyReminderEnabled?: boolean;
  ledgerMonthlyReminderEnabled?: boolean;
  memorialReminderEnabled?: boolean;
};

export const getAdminReminderSettings = (accountId: string | number) => {
  return http.request<ApiResult<ReminderSettingsVO>>(
    "get",
    "/admin/reminder-settings",
    { params: { accountId } }
  );
};

export const saveAdminReminderSettings = (
  accountId: string | number,
  data: ReminderSettingsVO
) => {
  return http.request<ApiResult<ReminderSettingsVO>>(
    "put",
    "/admin/reminder-settings",
    { params: { accountId }, data }
  );
};

export type AdminNotificationVO = {
  id: number | string;
  title: string;
  content: string;
  readFlag?: boolean;
  createdAt?: string;
  businessDate?: string;
};

export const getAdminNotifications = (params: {
  accountId: string | number;
  unreadOnly?: boolean;
  limit?: number;
}) => {
  return http.request<ApiResult<AdminNotificationVO[]>>(
    "get",
    "/admin/notifications",
    { params }
  );
};

export const markAdminNotificationRead = (
  accountId: string | number,
  id: string | number
) => {
  return http.request<ApiResult<void>>(
    "put",
    `/admin/notifications/${id}/read`,
    { params: { accountId } }
  );
};

export const markAllAdminNotificationsRead = (accountId: string | number) => {
  return http.request<ApiResult<number>>(
    "put",
    "/admin/notifications/read-all",
    { params: { accountId } }
  );
};

export const triggerReminder = (
  scene: "diary" | "ledger" | "monthly" | "memorial"
) => {
  return http.request<
    ApiResult<{ success: number; failed: number; total: number }>
  >("post", `/admin/reminders/trigger/${scene}`);
};

import { http } from "@/utils/http";
import type { ApiResult, PageResult } from "./diary";

export type CheckinTaskVO = {
  id: number | string;
  name: string;
  description?: string;
  startDate?: string;
  totalCount: number;
  latestCheckedAt?: string;
  remark?: string;
  mood?: string;
  mediaPaths?: string[];
  tagNames?: string[];
};

export type CheckinRecordVO = {
  id: number | string;
  taskId: number | string;
  taskName: string;
  checkinDate: string;
  remark?: string;
  mood?: string;
  mediaPaths?: string[];
  tagNames?: string[];
  isMend?: boolean;
  createdAt?: string;
};

export type HeatmapVO = {
  year: number;
  month: number;
  currentStreak: number;
  bestStreak: number;
  monthCheckinDays: number;
  monthTotalDays: number;
  days: Array<{ date: string; totalTasks: number; completedTasks: number }>;
};

/** 当前账号打卡任务 */
export const getCheckinTaskList = (params?: {
  current?: number;
  size?: number;
  name?: string;
}) => {
  return http.request<PageResult<CheckinTaskVO>>("get", "/checkin/tasks/list", {
    params
  });
};

export const createCheckinTask = (data: {
  name: string;
  description?: string;
  startDate?: string;
}) => {
  return http.request<ApiResult<CheckinTaskVO>>(
    "post",
    "/checkin/tasks/create",
    {
      data
    }
  );
};

export const updateCheckinTask = (
  id: number | string,
  data: { name: string; description?: string; startDate?: string }
) => {
  return http.request<ApiResult<CheckinTaskVO>>(
    "put",
    `/checkin/tasks/update/${id}`,
    { data }
  );
};

export const deleteCheckinTask = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/checkin/tasks/delete/${id}`);
};

/** 当前账号打卡记录 */
export const getCheckinRecordList = (params?: {
  current?: number;
  size?: number;
  taskName?: string;
  checkinDate?: string;
}) => {
  return http.request<PageResult<CheckinRecordVO>>(
    "get",
    "/checkin/records/list",
    { params }
  );
};

export const checkinTask = (
  taskId: number | string,
  data: {
    checkinDate?: string;
    remark?: string;
    mood?: string;
    tagIds?: Array<number | string>;
  }
) => {
  return http.request<ApiResult<void>>(
    "post",
    `/checkin/records/check/${taskId}`,
    { data }
  );
};

export const getCheckinHeatmap = (year: number, month: number) => {
  return http.request<ApiResult<HeatmapVO>>("get", "/checkin/heatmap", {
    params: { year, month }
  });
};

export const getCheckinDayTimeline = (date: string) => {
  return http.request<ApiResult<any>>("get", "/checkin/day/timeline", {
    params: { date }
  });
};

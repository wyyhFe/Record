import { http } from "@/utils/http";
import type { ApiResult, PageResult } from "./diary";

export type MemorialVO = {
  id: number | string;
  title: string;
  type?: string;
  memorialDate: string;
  annualRepeat?: boolean;
  remark?: string;
  remindAt?: string;
};

export type MemorialSaveRequest = {
  title: string;
  type?: string;
  memorialDate: string;
  annualRepeat?: boolean;
  remark?: string;
  remindAt?: string;
};

export const getMemorialList = (params?: {
  current?: number;
  size?: number;
}) => {
  return http.request<PageResult<MemorialVO>>("get", "/memorial-days/list", {
    params
  });
};

export const createMemorial = (data: MemorialSaveRequest) => {
  return http.request<ApiResult<MemorialVO>>("post", "/memorial-days/create", {
    data
  });
};

export const updateMemorial = (
  id: number | string,
  data: MemorialSaveRequest
) => {
  return http.request<ApiResult<MemorialVO>>(
    "put",
    `/memorial-days/update/${id}`,
    { data }
  );
};

export const deleteMemorial = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/memorial-days/delete/${id}`);
};

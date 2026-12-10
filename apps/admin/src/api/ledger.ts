import { http } from "@/utils/http";
import type { ApiResult, PageResult, TagRef } from "./diary";

/** 1=收入 2=支出（后端枚举按 code 下发） */
export type LedgerType = 1 | 2;

export type LedgerEntryVO = {
  id: number | string;
  bookId?: number | string;
  type: LedgerType;
  amount: number;
  entryDate: string;
  remark?: string;
  imagePath?: string;
  tagIds?: Array<number | string>;
  tags?: TagRef[];
};

export type LedgerBookVO = {
  id: number | string;
  name: string;
  description?: string;
  entryCount?: number;
  monthExpense?: number;
};

export type LedgerEntrySaveRequest = {
  bookId: number | string;
  type: LedgerType;
  amount: number;
  entryDate: string;
  remark?: string;
  tagIds?: Array<number | string>;
};

export type PeriodStatisticsVO = {
  startDate: string;
  endDate: string;
  type: string;
  totalAmount: number;
  dailyAverage: number;
  previousTotal: number;
  balance: number;
  dailyTrend?: Array<{ date: string; amount: number }>;
  categories?: Array<{
    tagId: number | string;
    tagName: string;
    amount: number;
    ratio: number;
  }>;
};

export const getLedgerBookList = (params?: {
  current?: number;
  size?: number;
}) => {
  return http.request<PageResult<LedgerBookVO>>("get", "/books/list", {
    params
  });
};

export const createLedgerBook = (data: {
  name: string;
  description?: string;
}) => {
  return http.request<ApiResult<LedgerBookVO>>("post", "/books/create", {
    data
  });
};

/** 某年/某月流水；month 为空表示整年 */
export const getLedgerEntryList = (params?: {
  current?: number;
  size?: number;
  year?: number;
  month?: number;
  bookId?: number | string;
}) => {
  return http.request<PageResult<LedgerEntryVO>>(
    "get",
    "/ledger/entries/month",
    { params }
  );
};

export const createLedgerEntry = (data: LedgerEntrySaveRequest) => {
  return http.request<ApiResult<LedgerEntryVO>>(
    "post",
    "/ledger/entries/create",
    { data }
  );
};

export const updateLedgerEntry = (
  id: number | string,
  data: LedgerEntrySaveRequest
) => {
  return http.request<ApiResult<LedgerEntryVO>>(
    "put",
    `/ledger/entries/update/${id}`,
    { data }
  );
};

export const deleteLedgerEntry = (id: number | string) => {
  return http.request<ApiResult<void>>(
    "delete",
    `/ledger/entries/delete/${id}`
  );
};

export const getPeriodStatistics = (params: {
  startDate: string;
  endDate: string;
  type?: LedgerType;
  bookId?: number | string;
}) => {
  return http.request<ApiResult<PeriodStatisticsVO>>(
    "get",
    "/ledger/statistics/period",
    { params }
  );
};

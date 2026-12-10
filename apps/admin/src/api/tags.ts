import { http } from "@/utils/http";
import type { TagVO } from "./admin";
import type { ApiResult } from "./diary";
export type { TagVO };

export type TagModuleType = 1 | 2;
export type LedgerTagType = 1 | 2;
export type TagCreateRequest = {
  name: string;
  color?: string;
  icon?: string;
  moduleType: TagModuleType;
  ledgerType?: LedgerTagType;
};

/** 当前账号标签 */
export const getTagList = (params?: {
  moduleType?: TagModuleType;
  ledgerType?: LedgerTagType;
}) => {
  return http.request<ApiResult<TagVO[]>>("get", "/tags/list", { params });
};

export const getTagTemplates = (params?: {
  moduleType?: TagModuleType;
  ledgerType?: LedgerTagType;
}) => {
  return http.request<ApiResult<TagVO[]>>("get", "/tag-templates/list", {
    params
  });
};

export const createTag = (data: TagCreateRequest) => {
  return http.request<ApiResult<TagVO>>("post", "/tags/create", { data });
};

export const createTagFromTemplate = (data: {
  templateId: string | number;
  name?: string;
  color?: string;
  icon?: string;
}) => {
  return http.request<ApiResult<TagVO>>("post", "/tags/create-from-template", {
    data
  });
};

export const updateTag = (
  id: string | number,
  data: {
    name?: string;
    color?: string;
    icon?: string;
    ledgerType?: LedgerTagType;
  }
) => {
  return http.request<ApiResult<TagVO>>("put", `/tags/update/${id}`, { data });
};

export const deleteTag = (id: string | number) => {
  return http.request<ApiResult<void>>("delete", `/tags/delete/${id}`);
};

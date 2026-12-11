import { http } from "@/utils/http";
import type { ApiResult } from "./diary";

/** 配置项类型：文本 / 多行文本 / 多语言文本 / 开关 / 日期 */
export type ConfigValueType = "text" | "textarea" | "i18n" | "switch" | "date";

export type PublicConfig = {
  version: number;
  values: Record<string, string>;
};

export type ConfigItem = {
  id?: number | string;
  configKey: string;
  configValue?: string | null;
  valueType: ConfigValueType;
  groupKey: string;
  label: string;
  hint?: string | null;
  isPublic?: boolean;
  sortOrder?: number;
  updatedAt?: string;
  updatedBy?: number | string;
};

/**
 * 匿名可读的站点配置（版本号用于轮询比较）。
 *
 * 刻意不走 `@/utils/http`：那条链路上的 401 会触发清 token / 跳转，
 * 而后端未部署新接口时轮询会反复 401，把用户踢回发现页。
 */
export const getPublicConfig = async (): Promise<ApiResult<PublicConfig>> => {
  const res = await fetch("/api/config/public", {
    headers: { Accept: "application/json" },
    credentials: "include"
  });
  if (!res.ok) throw new Error(`config request failed: ${res.status}`);
  return (await res.json()) as ApiResult<PublicConfig>;
};

/** 后台：全量配置 */
export const getConfigList = () => {
  return http.request<ApiResult<ConfigItem[]>>("get", "/system/config/list");
};

/** 后台：批量保存 */
export const saveConfigBatch = (
  data: Array<{ key: string; value: string }>
) => {
  return http.request<ApiResult<number>>("put", "/system/config/batch", {
    data
  });
};

import { http } from "@/utils/http";
import type { ApiResult } from "./diary";

export type MenuType = 1 | 2 | 3;

export type MenuVO = {
  id: number | string;
  parentId?: number | string | null;
  name: string;
  path: string;
  component?: string | null;
  redirect?: string | null;
  meta?: Record<string, any> | null;
  menuType: MenuType;
  status: number;
  createdAt?: string;
  updatedAt?: string;
};

export type SystemUserVO = {
  id: string;
  nickname?: string;
  avatarPath?: string;
  gender?: number;
  birthday?: string;
  signature?: string;
  status?: number;
  timezone?: string;
  createdAt?: string;
  mergedIntoAccountId?: string;
  isAdmin?: boolean;
};

export type IdentityVO = {
  id?: number | string;
  provider?: string;
  platformName?: string;
  nickname?: string;
  boundAt?: string;
};

export type UserPageResult = ApiResult<{
  list: SystemUserVO[];
  total: number;
  pageNum: number;
  pageSize: number;
}>;

// ==================== 菜单 ====================

export const getMenuList = () => {
  return http.request<ApiResult<MenuVO[]>>("get", "/system/menu/list");
};

export const saveMenu = (data: Partial<MenuVO>) => {
  return http.request<ApiResult<MenuVO>>("post", "/system/menu/save", { data });
};

export const deleteMenu = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/system/menu/${id}`);
};

// ==================== 账号菜单分配 ====================

export const getAccountMenuIds = (accountId: number | string) => {
  return http.request<ApiResult<Array<number>>>(
    "get",
    "/system/menu/account-menu-ids",
    { params: { accountId } }
  );
};

export const assignAccountMenus = (
  accountId: number | string,
  menuIds: Array<number | string>
) => {
  return http.request<ApiResult<void>>(
    "post",
    `/system/menu/assign-account-menus?accountId=${accountId}`,
    { data: menuIds }
  );
};

export const setUserAdmin = (userId: number | string, admin: boolean) => {
  return http.request<ApiResult<void>>("put", `/system/user/${userId}/admin`, {
    data: { admin }
  });
};

// ==================== 用户 ====================

export const getUserList = (params?: {
  currentPage?: number;
  pageSize?: number;
  keyword?: string;
  status?: number;
  includeMerged?: boolean;
}) => {
  return http.request<UserPageResult>("get", "/system/user/list", { params });
};

export const updateUserStatus = (userId: number | string, status: number) => {
  return http.request<ApiResult<void>>("put", `/system/user/${userId}/status`, {
    data: { status }
  });
};

export const getUserIdentities = (accountId: number | string) => {
  return http.request<ApiResult<IdentityVO[]>>(
    "get",
    `/system/user/${accountId}/identities`
  );
};

export const forceUnbindIdentity = (
  accountId: number | string,
  bindingId: number | string
) => {
  return http.request<ApiResult<void>>(
    "delete",
    `/system/user/${accountId}/identities/${bindingId}`
  );
};

export const mergeUsers = (sourceUserId: string, targetUserId: string) => {
  return http.request<ApiResult<void>>("post", "/system/user/merge", {
    data: { sourceUserId, targetUserId }
  });
};

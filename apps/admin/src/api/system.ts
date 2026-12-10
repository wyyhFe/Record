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

export type RoleVO = {
  id: number | string;
  name: string;
  label: string;
  status: number;
  remark?: string;
  createdAt?: string;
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
  roles?: string[];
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

// ==================== 角色 ====================

export const getRoleList = () => {
  return http.request<ApiResult<RoleVO[]>>("get", "/system/role/list");
};

export const saveRole = (data: Partial<RoleVO>) => {
  return http.request<ApiResult<RoleVO>>("post", "/system/role/save", { data });
};

export const deleteRole = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/system/role/${id}`);
};

export const getRoleMenuIds = (roleId: number | string) => {
  return http.request<ApiResult<Array<number | string>>>(
    "get",
    "/system/role/menu-ids",
    { params: { id: roleId } }
  );
};

export const assignRoleMenus = (
  roleId: number | string,
  menuIds: Array<number | string>
) => {
  return http.request<ApiResult<void>>(
    "post",
    `/system/role/assign-menus?roleId=${roleId}`,
    { data: menuIds }
  );
};

export const getAllRoleList = getRoleList;

// ==================== 用户 ====================

export const getUserList = (params?: {
  currentPage?: number;
  pageSize?: number;
  keyword?: string;
  status?: number;
}) => {
  return http.request<UserPageResult>("get", "/system/user/list", { params });
};

export const getRoleIds = (userId: number | string) => {
  return http.request<ApiResult<Array<number | string>>>(
    "get",
    "/system/user/role-ids",
    { params: { userId } }
  );
};

export const assignUserRoles = (
  userId: number | string,
  roleIds: Array<number | string>
) => {
  return http.request<ApiResult<void>>(
    "post",
    `/system/user/${userId}/assign-roles`,
    { data: roleIds }
  );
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

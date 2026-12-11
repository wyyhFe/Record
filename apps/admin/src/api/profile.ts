import { http } from "@/utils/http";
import type { ApiResult } from "./diary";

export type UserProfileVO = {
  accountId?: string;
  id?: string;
  nickname?: string;
  avatarPath?: string;
  gender?: number | string;
  birthday?: string;
  signature?: string;
  phone?: string;
  timezone?: string;
  hasPassword?: boolean;
  identities?: Array<{
    provider?: string;
    platformName?: string;
    nickname?: string;
    boundAt?: string;
  }>;
};

/** 登录设备项（后端 DeviceVO：platform 为 1=WEB 2=ADMIN 3=ANDROID） */
export type DeviceVO = {
  id: number | string;
  platform?: number;
  platformName?: string;
  deviceName?: string;
  lastIp?: string;
  lastLoginAt?: string;
  current?: boolean;
};

export const getProfile = () => {
  return http.request<ApiResult<UserProfileVO>>("get", "/users/profile");
};

export const updateProfile = (data: {
  nickname?: string;
  avatarPath?: string;
  gender?: number | string;
  birthday?: string;
  signature?: string;
}) => {
  return http.request<ApiResult<UserProfileVO>>(
    "put",
    "/users/profile/update",
    {
      data
    }
  );
};

export const getMe = () => {
  return http.request<ApiResult<UserProfileVO>>("get", "/auth/me");
};

export const changePassword = (data: {
  oldPassword: string;
  newPassword: string;
}) => {
  return http.request<ApiResult<void>>("put", "/auth/password/change", {
    data
  });
};

export const getDevices = () => {
  return http.request<ApiResult<DeviceVO[]>>("get", "/auth/devices");
};

export const removeDevice = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/auth/devices/${id}`);
};

export const getIdentities = () => {
  return http.request<ApiResult<UserProfileVO["identities"]>>(
    "get",
    "/auth/identities"
  );
};

export const unbindIdentity = (provider: string) => {
  return http.request<ApiResult<void>>(
    "delete",
    `/auth/identities/${provider}`
  );
};

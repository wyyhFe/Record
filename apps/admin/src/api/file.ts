import { http } from "@/utils/http";

type ApiResult<T> = {
  code: number;
  message: string;
  data: T;
};

/** OSS 上传签名（后端签发，前端表单直传） */
export interface UploadPolicyResult {
  accessKeyId: string;
  policy: string;
  signature: string;
  dir: string;
  host: string;
  expire: number;
}

/** 获取 OSS 上传签名（对应后端 POST /files/upload-policy） */
export const fetchUploadPolicy = (dir: string, expireSeconds = 300) => {
  return http.request<ApiResult<UploadPolicyResult>>(
    "post",
    "/files/upload-policy",
    { data: { dir, expireSeconds } }
  );
};

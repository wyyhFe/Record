import { request } from '@/api/request'

/** OSS 上传签名（后端签发，前端表单直传） */
export interface UploadPolicyResult {
  accessKeyId: string
  policy: string
  signature: string
  dir: string
  host: string
  expire: number
}

/** 获取 OSS 上传签名 */
export function fetchUploadPolicy(dir: string, expireSeconds = 300) {
  return request<UploadPolicyResult>({
    url: '/files/upload-policy',
    method: 'POST',
    data: { dir, expireSeconds }
  })
}

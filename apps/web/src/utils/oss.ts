import { fetchUploadPolicy } from '@/api/file'

/**
 * OSS 访问约定：
 * - 业务字段（avatarPath / mediaPath / imagePath 等）只存 OSS 相对路径（key），
 *   如 avatar/xxx.jpg、diary/xxx.jpg、checkin/xxx.jpg；
 * - 展示时由前端通过 ossUrl() 拼接 OSS 域名；
 * - 上传到 OSS 时仍返回完整 URL 供本地预览，落库前用 toRelativePath() 转回相对路径。
 */
const DEFAULT_OSS_HOST = 'https://wyhosskey.oss-cn-hangzhou.aliyuncs.com'

/** OSS 访问域名，优先取环境变量 VITE_OSS_HOST */
export const OSS_HOST =
  (import.meta.env.VITE_OSS_HOST as string | undefined)?.replace(/\/+$/, '') || DEFAULT_OSS_HOST

/** 相对路径 → 可展示的完整 URL；已是完整 URL 的原样返回（兼容历史数据） */
export function ossUrl(path?: string | null): string {
  if (!path) {
    return ''
  }
  if (/^https?:\/\//i.test(path)) {
    return path
  }
  return `${OSS_HOST}/${path.replace(/^\/+/, '')}`
}

/** 是否启用 OSS 图片处理出缩略图（线上异常时可设 VITE_OSS_THUMB=off 一键降级） */
const OSS_THUMB_ENABLED = (import.meta.env.VITE_OSS_THUMB as string | undefined) !== 'off'

function ossHost(): string {
  try {
    return new URL(OSS_HOST).host
  } catch {
    return ''
  }
}

/** 只给本站 OSS 域名的图片加处理参数（历史数据可能是外链） */
function isOssUrl(url: string): boolean {
  try {
    return new URL(url).host === ossHost()
  } catch {
    return false
  }
}

/**
 * 缩略图 URL：按宽度等比缩放 + 质量 80（阿里云 OSS 图片处理参数，不额外存储）。
 * 列表/头像用它，点开预览时再用 ossUrl() 拿原图。
 */
export function ossThumb(path?: string | null, width = 480): string {
  const url = ossUrl(path)
  if (!url || !OSS_THUMB_ENABLED || !isOssUrl(url)) {
    return url
  }
  const params = `x-oss-process=image/resize,m_lfit,w_${Math.round(width)}/quality,q_80`
  return url.includes('?') ? `${url}&${params}` : `${url}?${params}`
}

/** 完整 URL → 业务字段可存的相对路径；已是相对路径的原样返回 */
export function toRelativePath(url?: string | null): string | undefined {
  if (!url) {
    return undefined
  }
  return /^https?:\/\//i.test(url) ? url.replace(/^https?:\/\/[^/]+\//i, '') : url
}

/** MIME → 后缀：压缩后文件名可能与实际格式不一致，key 后缀优先按类型推导 */
const MIME_SUFFIX: Record<string, string> = {
  'image/jpeg': '.jpg',
  'image/png': '.png',
  'image/webp': '.webp',
  'image/gif': '.gif'
}

function suffixOf(file: File): string {
  const byMime = MIME_SUFFIX[file.type]
  if (byMime) {
    return byMime
  }
  return file.name.includes('.') ? file.name.slice(file.name.lastIndexOf('.')) : ''
}

/**
 * OSS 表单直传（后端签发 policy + signature，前端 FormData 直传）。
 * 返回值是完整 URL，仅用于本地预览；落库请先 toRelativePath()。
 */
export async function uploadToOss(file: File, dir: string): Promise<string> {
  const policy = await fetchUploadPolicy(dir, 300)

  const suffix = suffixOf(file)
  const key = `${policy.dir}/${Date.now()}-${Math.random().toString(36).slice(2, 10)}${suffix}`

  const form = new FormData()
  form.append('key', key)
  form.append('policy', policy.policy)
  form.append('OSSAccessKeyId', policy.accessKeyId)
  form.append('signature', policy.signature)
  form.append('success_action_status', '200')
  form.append('file', file)

  const response = await fetch(policy.host, { method: 'POST', body: form })
  if (!response.ok) {
    throw new Error(`上传失败（HTTP ${response.status}）`)
  }
  return `${policy.host}/${key}`
}

/** 图片文件守卫：选择/拖入前统一校验（>2 处使用故收敛于此） */
export function assertImageFile(file: File, maxMb = 10): void {
  if (!file.type.startsWith('image/')) {
    throw new Error('只能上传图片文件')
  }
  if (file.size > maxMb * 1024 * 1024) {
    throw new Error(`图片不能超过 ${maxMb}MB`)
  }
}

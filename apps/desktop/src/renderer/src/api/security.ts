import { request } from '@/api/request'
import type { ContentCheckResult } from '@/types/domain'

/** 文本内容安全检测（scene：1=资料 2=评论 3=标题 4=正文，默认 4） */
export function checkContentSecurity(content: string, scene: number = 4) {
  return request<ContentCheckResult>({
    url: '/security/check',
    method: 'POST',
    data: { content, scene }
  })
}

/** 图片内容安全检测（mediaUrl 为 OSS 完整地址） */
export function checkImageSecurity(mediaUrl: string) {
  return request<ContentCheckResult>({
    url: '/security/check-image',
    method: 'POST',
    data: { mediaUrl }
  })
}

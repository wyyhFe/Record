import { request } from '@/api/request'
import type { Id, TagItem } from '@/types/domain'

/** 查询当前用户标签（moduleType 1=日记） */
export function fetchUserTags(moduleType: number) {
  const query = new URLSearchParams({ moduleType: String(moduleType) })
  return request<TagItem[]>({ url: `/tags/list?${query.toString()}`, method: 'GET' })
}

/** 查询系统标签模板 */
export function fetchTagTemplates(moduleType: number) {
  const query = new URLSearchParams({ moduleType: String(moduleType) })
  return request<TagItem[]>({ url: `/tag-templates/list?${query.toString()}`, method: 'GET' })
}

/** 基于模板创建用户标签 */
export function createTagFromTemplate(templateId: Id, moduleType: number) {
  return request<TagItem>({
    url: '/tags/create-from-template',
    method: 'POST',
    data: { templateId, moduleType }
  })
}

/** 创建自定义标签 */
export function createTag(data: {
  name: string
  color?: string
  icon?: string
  moduleType: number
}) {
  return request<TagItem>({ url: '/tags/create', method: 'POST', data })
}

/** 删除标签 */
export function deleteTag(id: Id) {
  return request<null>({ url: `/tags/delete/${id}`, method: 'DELETE' })
}

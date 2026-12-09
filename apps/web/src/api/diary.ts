import { request } from '@/api/request'
import type { Pagination } from '@/types/api'
import type { CreateDiaryPayload, DiaryComment, DiaryItem, DiaryMapPoint, Id } from '@/types/domain'

export interface DiaryListQuery {
  keyword?: string
  /** 1=私有 2=共享 3=公开（筛选值） */
  visibility?: number
  tagId?: Id
  current?: number
  size?: number
}

/** 查询我的日记列表（分页） */
export function fetchDiaryList(params?: DiaryListQuery) {
  const query = new URLSearchParams()
  query.set('current', String(params?.current ?? 1))
  query.set('size', String(params?.size ?? 10))
  if (params?.keyword) query.set('keyword', params.keyword)
  if (params?.visibility) query.set('visibility', String(params.visibility))
  if (params?.tagId) query.set('tagId', params.tagId)
  return request<Pagination<DiaryItem>>({
    url: `/diaries/list?${query.toString()}`,
    method: 'GET'
  })
}

/** 创建日记 */
export function createDiary(data: CreateDiaryPayload) {
  return request<DiaryItem>({ url: '/diaries/create', method: 'POST', data })
}

/** 更新日记 */
export function updateDiary(id: Id, data: CreateDiaryPayload) {
  return request<DiaryItem>({ url: `/diaries/update/${id}`, method: 'PUT', data })
}

/** 日记详情 */
export function fetchDiaryDetail(id: Id) {
  return request<DiaryItem>({ url: `/diaries/detail/${id}`, method: 'GET' })
}

/** 软删除（进回收站） */
export function deleteDiary(id: Id) {
  return request<null>({ url: `/diaries/delete/${id}`, method: 'DELETE' })
}

/** 日记大厅：所有用户公开日记 */
export function fetchDiaryHall(params?: { current?: number; size?: number }) {
  const query = `current=${params?.current ?? 1}&size=${params?.size ?? 10}`
  return request<Pagination<DiaryItem>>({ url: `/diaries/hall?${query}`, method: 'GET' })
}

/** 指定用户公开日记 */
export function fetchUserPublicDiaries(accountId: Id, params?: { current?: number; size?: number }) {
  const query = `current=${params?.current ?? 1}&size=${params?.size ?? 10}`
  return request<Pagination<DiaryItem>>({ url: `/diaries/public/${accountId}?${query}`, method: 'GET' })
}

/** 公开日记详情 */
export function fetchPublicDiaryDetail(id: Id) {
  return request<DiaryItem>({ url: `/diaries/public-detail/${id}`, method: 'GET' })
}

// ==================== 互动：点赞 + 评论 ====================

/** 点赞/取消点赞（toggle） */
export function toggleLike(diaryId: Id) {
  return request<null>({ url: `/diaries/${diaryId}/like`, method: 'POST' })
}

/** 发表评论 */
export function addComment(diaryId: Id, data: { content: string; parentId?: Id }) {
  return request<null>({ url: `/diaries/${diaryId}/comments`, method: 'POST', data })
}

/** 评论列表（分页） */
export function fetchComments(diaryId: Id, page = 1, size = 10) {
  return request<Pagination<DiaryComment>>({
    url: `/diaries/${diaryId}/comments?page=${page}&size=${size}`,
    method: 'GET'
  })
}

/** 删除自己的评论 */
export function deleteComment(commentId: Id) {
  return request<null>({ url: `/diaries/comments/${commentId}`, method: 'DELETE' })
}

// ==================== 足迹地图 ====================

/** 足迹点位（当前账号、有坐标的日记，上限 500 条） */
export function fetchDiaryMapPoints(params?: { startDate?: string; endDate?: string }) {
  const query = new URLSearchParams()
  if (params?.startDate) query.set('startDate', params.startDate)
  if (params?.endDate) query.set('endDate', params.endDate)
  const suffix = query.toString() ? `?${query.toString()}` : ''
  return request<DiaryMapPoint[]>({ url: `/diaries/map-points${suffix}`, method: 'GET' })
}

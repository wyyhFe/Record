import { request } from '@/api/request'
import type { Pagination } from '@/types/api'
import type {
  ArticleCategoryItem,
  ArticleComment,
  ArticleItem,
  Id
} from '@/types/domain'

export interface ArticleListQuery {
  categoryId?: Id
  keyword?: string
  current?: number
  size?: number
}

/** 公开分类列表（仅启用；sort_order 升序） */
export function fetchArticleCategories() {
  return request<ArticleCategoryItem[]>({
    url: '/articles/categories',
    method: 'GET'
  })
}

/** 公开文章流（仅已发布；置顶优先，发布时间倒序） */
export function fetchArticleList(params?: ArticleListQuery) {
  const query = new URLSearchParams()
  query.set('current', String(params?.current ?? 1))
  query.set('size', String(params?.size ?? 10))
  if (params?.categoryId) query.set('categoryId', String(params.categoryId))
  if (params?.keyword) query.set('keyword', params.keyword)
  return request<Pagination<ArticleItem>>({
    url: `/articles?${query.toString()}`,
    method: 'GET'
  })
}

/** 文章详情（浏览量 +1） */
export function fetchArticleDetail(id: Id) {
  return request<ArticleItem>({ url: `/articles/${id}`, method: 'GET' })
}

// ==================== 互动：点赞 + 评论 ====================

/** 点赞/取消点赞（toggle） */
export function toggleArticleLike(articleId: Id) {
  return request<null>({ url: `/articles/${articleId}/like`, method: 'POST' })
}

/** 发表评论（parentId：回复某条评论时传） */
export function addArticleComment(
  articleId: Id,
  data: { content: string; parentId?: Id }
) {
  return request<null>({
    url: `/articles/${articleId}/comments`,
    method: 'POST',
    data
  })
}

/** 评论列表（分页，楼中楼扁平返回） */
export function fetchArticleComments(articleId: Id, page = 1, size = 10) {
  return request<Pagination<ArticleComment>>({
    url: `/articles/${articleId}/comments?page=${page}&size=${size}`,
    method: 'GET'
  })
}

/** 删除评论（评论者本人或文章作者） */
export function deleteArticleComment(commentId: Id) {
  return request<null>({
    url: `/articles/comments/${commentId}`,
    method: 'DELETE'
  })
}

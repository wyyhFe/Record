import { http } from "@/utils/http";
import type { ApiResult, PageResult } from "./diary";

/** 文章分类（扁平：只有名称 + 排序 + 状态） */
export type ArticleCategoryVO = {
  id: string;
  name: string;
  sortOrder?: number;
  /** 1=启用 0=停用 */
  status?: number;
};

/** 文章 */
export type ArticleVO = {
  id: string;
  authorId?: string;
  authorNickname?: string;
  authorAvatar?: string;
  categoryId?: string;
  categoryName?: string;
  title: string;
  summary?: string;
  /** 正文（Markdown 源文；列表不返回） */
  content?: string;
  coverPath?: string;
  /** 0=未发布 1=已发布（发布即公开） */
  published?: number;
  publishedAt?: string;
  /** 1=置顶 0=否 */
  pinned?: number;
  viewCount?: number;
  likeCount?: number;
  liked?: boolean;
  commentCount?: number;
  tagIds?: Array<number | string>;
  createdAt?: string;
};

/** 创建/更新文章请求体，对齐后端 ArticleUpsertRequest */
export type ArticleSaveRequest = {
  title: string;
  summary?: string;
  content: string;
  categoryId?: string;
  coverPath?: string;
  pinned?: number;
  /** true=立即发布 false=存为未发布 */
  published?: boolean;
  tagIds?: Array<number | string>;
};

export type ArticleQuery = {
  current?: number;
  size?: number;
  categoryId?: string;
  published?: number;
  pinned?: number;
  keyword?: string;
};

/** 管理端文章分页 */
export const getArticleList = (params?: ArticleQuery) => {
  return http.request<PageResult<ArticleVO>>("get", "/admin/articles", {
    params
  });
};

export const getArticleDetail = (id: number | string) => {
  return http.request<ApiResult<ArticleVO>>("get", `/admin/articles/${id}`);
};

export const createArticle = (data: ArticleSaveRequest) => {
  return http.request<ApiResult<ArticleVO>>("post", "/admin/articles", {
    data
  });
};

export const updateArticle = (
  id: number | string,
  data: ArticleSaveRequest
) => {
  return http.request<ApiResult<ArticleVO>>("put", `/admin/articles/${id}`, {
    data
  });
};

export const deleteArticle = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/admin/articles/${id}`);
};

// ==================== 文章分类（扁平） ====================

export type CategorySaveRequest = {
  name: string;
  sortOrder?: number;
  status?: number;
};

export const getArticleCategories = () => {
  return http.request<ApiResult<ArticleCategoryVO[]>>(
    "get",
    "/admin/article-categories"
  );
};

export const createArticleCategory = (data: CategorySaveRequest) => {
  return http.request<ApiResult<ArticleCategoryVO>>(
    "post",
    "/admin/article-categories",
    {
      data
    }
  );
};

export const updateArticleCategory = (
  id: number | string,
  data: CategorySaveRequest
) => {
  return http.request<ApiResult<ArticleCategoryVO>>(
    "put",
    `/admin/article-categories/${id}`,
    { data }
  );
};

export const deleteArticleCategory = (id: number | string) => {
  return http.request<ApiResult<void>>(
    "delete",
    `/admin/article-categories/${id}`
  );
};

import { http } from "@/utils/http";

export type ApiResult<T> = {
  code: number;
  message: string;
  data: T;
  timestamp?: string;
};

export type PageResult<T> = ApiResult<{
  list: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}>;

export type TagRef = { id: number | string; name: string; color?: string };

export type DiaryVO = {
  id: number | string;
  authorId?: string;
  authorNickname?: string;
  authorAvatar?: string;
  title: string;
  content: string;
  recordDate: string;
  weather?: string;
  mood?: string;
  visibility?: 1 | 2 | 3 | number;
  locationName?: string;
  address?: string;
  latitude?: number;
  longitude?: number;
  likeCount?: number;
  commentCount?: number;
  viewCount?: number;
  mediaPaths?: string[];
  tagIds?: Array<number | string>;
  tags?: TagRef[];
  ageLabel?: string;
};

export type DiarySaveRequest = {
  title: string;
  content: string;
  recordDate: string;
  weather?: string;
  mood?: string;
  visibility?: number;
  locationName?: string;
  tagIds?: Array<number | string>;
};

export type DiaryQuery = {
  current?: number;
  size?: number;
  keyword?: string;
  visibility?: string;
  tagId?: number | string;
};

/** 当前账号日记分页 */
export const getDiaryList = (params?: DiaryQuery) => {
  return http.request<PageResult<DiaryVO>>("get", "/diaries/list", { params });
};

/** 公开日记大厅（免登录；仅返回 visibility=PUBLIC 的内容） */
export const getDiaryHall = (params?: { current?: number; size?: number }) => {
  return http.request<PageResult<DiaryVO>>("get", "/diaries/hall", { params });
};

export const getDiaryDetail = (id: number | string) => {
  return http.request<ApiResult<DiaryVO>>("get", `/diaries/detail/${id}`);
};

export const createDiary = (data: DiarySaveRequest) => {
  return http.request<ApiResult<DiaryVO>>("post", "/diaries/create", { data });
};

export const updateDiary = (id: number | string, data: DiarySaveRequest) => {
  return http.request<ApiResult<DiaryVO>>("put", `/diaries/update/${id}`, {
    data
  });
};

export const deleteDiary = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/diaries/delete/${id}`);
};

export const restoreDiary = (id: number | string) => {
  return http.request<ApiResult<void>>("post", `/diaries/restore/${id}`);
};

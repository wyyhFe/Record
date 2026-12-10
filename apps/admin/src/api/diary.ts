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

/** 定位信息，对齐后端 DiaryLocationDTO */
export type DiaryLocationInput = {
  locationName?: string;
  address?: string;
  province?: string;
  city?: string;
  district?: string;
  latitude?: number;
  longitude?: number;
  sourceType?: number;
};

/** 附件，对齐后端 DiaryMediaDTO */
export type DiaryMediaInput = {
  mediaType: string;
  filePath: string;
  sortOrder?: number;
};

/**
 * 创建/更新日记请求体。
 *
 * 后端 update 是「先删后插」：mediaList / tagIds 传 null 会把已有的清空，
 * 因此编辑时必须把原有附件与标签一起回传。
 */
export type DiarySaveRequest = {
  title: string;
  content: string;
  recordDate: string;
  weather?: string;
  mood?: string;
  visibility?: number;
  location?: DiaryLocationInput;
  mediaList?: DiaryMediaInput[];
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

/** 足迹地图点位（只返回带坐标的日记） */
export type DiaryMapPoint = {
  id: number | string;
  title?: string;
  recordDate?: string;
  latitude?: number;
  longitude?: number;
  locationName?: string;
  city?: string;
  coverImage?: string;
};

export const getDiaryMapPoints = (params?: {
  startDate?: string;
  endDate?: string;
}) => {
  return http.request<ApiResult<DiaryMapPoint[]>>(
    "get",
    "/diaries/map-points",
    {
      params
    }
  );
};

export const deleteDiary = (id: number | string) => {
  return http.request<ApiResult<void>>("delete", `/diaries/delete/${id}`);
};

export const restoreDiary = (id: number | string) => {
  return http.request<ApiResult<void>>("post", `/diaries/restore/${id}`);
};

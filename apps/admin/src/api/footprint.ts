import { http } from "@/utils/http";
import type { ApiResult } from "@/api/diary";

/** 足迹点位：只包含有坐标的日记；placeKey 相同的点视为同一地点 */
export type FootprintPoint = {
  id: number | string;
  title?: string;
  recordDate?: string;
  latitude: number;
  longitude: number;
  /** 1=当前定位（WGS-84）2=手动填写；地图展示前按它决定是否转 GCJ-02 */
  locationSourceType?: number;
  locationName?: string;
  address?: string;
  province?: string;
  city?: string;
  district?: string;
  /** 后端归一化后的地点键 */
  placeKey: string;
  coverImage?: string | null;
  images?: string[];
  imageCount?: number;
  videoCount?: number;
};

/** 统计：前三项是全量口径，filteredCount 是当前筛选下的日记数 */
export type FootprintStats = {
  locatedCount: number;
  cityCount: number;
  placeCount: number;
  filteredCount: number;
};

export type FootprintCityFacet = {
  name: string;
  province?: string;
  count: number;
};

export type DiaryFootprint = {
  stats: FootprintStats;
  provinces: string[];
  cities: FootprintCityFacet[];
  truncated: boolean;
  points: FootprintPoint[];
};

export type FootprintContentType = "ALL" | "IMAGE" | "VIDEO";

export type FootprintQuery = {
  startDate?: string;
  endDate?: string;
  province?: string;
  city?: string;
  contentType?: FootprintContentType;
};

/** 足迹地图数据（统计 + 分面 + 点位，一次请求保证三处口径一致） */
export const getDiaryFootprint = (params?: FootprintQuery) => {
  return http.request<ApiResult<DiaryFootprint>>("get", "/diaries/footprint", {
    params
  });
};

/** 相册弹窗按需数据：正文摘要 + 全部图片 */
export type FootprintDetail = {
  id: string;
  excerpt?: string;
  images?: string[];
};

/** 只在打开相册弹窗时调用，避免地图 payload 带上正文和全量图片 */
export const getFootprintDetails = (ids: Array<number | string>) => {
  return http.request<ApiResult<FootprintDetail[]>>(
    "get",
    "/diaries/footprint/details",
    { params: { ids: ids.map(id => String(id)).join(",") } }
  );
};

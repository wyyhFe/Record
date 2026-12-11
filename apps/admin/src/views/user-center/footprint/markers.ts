/**
 * 足迹地图的覆盖物构造：DOM 自定义标记（照片/圆点）+ 聚合簇图标 + 按缩放的网格聚合。
 *
 * SDK 的 MarkerCluster 会用自己的默认样式渲染，无法显示照片标记，因此这里用
 * 「视野内网格聚合 + MultiMarker 画聚合簇 + DOMOverlay 画单点」的组合方案。
 */
import "./markers.css";
import type {
  TMapDomOverlay,
  TMapDomOverlayOptions,
  TMapSdk
} from "@/utils/tencent-map";

/** 品牌色，与 design.scss 的共享主色一致 */
const BRAND = "#4F46E5";

/** 视图切换/选中态都靠它挂到 DOM 上 */
export const MARKER_DOM_CLASS = "fp-marker";

/** 地图上可聚合的最小点结构 */
export interface MappablePoint {
  key: string;
  lat: number;
  lng: number;
}

/** 一个聚合簇 */
export interface ClusterGroup<T extends MappablePoint> {
  key: string;
  lat: number;
  lng: number;
  count: number;
  items: T[];
}

/**
 * 按缩放级别取网格边长（度）。级别越低格子越大，聚合越激进。
 * 0 表示不再聚合、逐点渲染。
 */
export function gridSizeForZoom(zoom: number): number {
  if (zoom < 4) return 8;
  if (zoom < 6) return 2;
  if (zoom < 8) return 0.5;
  if (zoom < 10) return 0.1;
  if (zoom < 12) return 0.02;
  return 0;
}

/** 网格聚合：同一格子的点合成一个簇，簇心取成员坐标均值 */
export function clusterPoints<T extends MappablePoint>(
  points: T[],
  zoom: number
): ClusterGroup<T>[] {
  const size = gridSizeForZoom(zoom);
  if (size <= 0) {
    return points.map(point => ({
      key: point.key,
      lat: point.lat,
      lng: point.lng,
      count: 1,
      items: [point]
    }));
  }

  const buckets = new Map<string, Aggregator<T>>();
  points.forEach(point => {
    const cellLat = Math.floor(point.lat / size);
    const cellLng = Math.floor(point.lng / size);
    const key = `${cellLat}|${cellLng}`;
    const existed = buckets.get(key);
    if (existed) {
      existed.latSum += point.lat;
      existed.lngSum += point.lng;
      existed.items.push(point);
      return;
    }
    buckets.set(key, {
      latSum: point.lat,
      lngSum: point.lng,
      items: [point]
    });
  });

  return Array.from(buckets.entries()).map(([key, bucket]) => ({
    key: `cluster:${key}`,
    lat: bucket.latSum / bucket.items.length,
    lng: bucket.lngSum / bucket.items.length,
    count: bucket.items.length,
    items: bucket.items
  }));
}

interface Aggregator<T> {
  latSum: number;
  lngSum: number;
  items: T[];
}

/** 聚合簇图标缓存：同一个数字只生成一次 SVG */
const clusterIconCache = new Map<string, string>();

/** 聚合簇图标：品牌色圆底 + 数量，返回 SVG data-URI 供 MultiMarker 使用 */
export function clusterIconUrl(count: number, size = 40): string {
  const cacheKey = `${count}|${size}`;
  const cached = clusterIconCache.get(cacheKey);
  if (cached) {
    return cached;
  }
  const text = count > 999 ? "999+" : String(count);
  const fontSize = text.length >= 4 ? 11 : text.length === 3 ? 12 : 14;
  const radius = size / 2 - 2;
  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}">` +
    `<circle cx="${size / 2}" cy="${size / 2}" r="${radius}" fill="${BRAND}" fill-opacity="0.92" stroke="#fff" stroke-width="2"/>` +
    `<text x="50%" y="50%" text-anchor="middle" dominant-baseline="central" ` +
    `font-family="-apple-system, PingFang SC, Microsoft YaHei, sans-serif" ` +
    `font-size="${fontSize}" font-weight="600" fill="#fff">${text}</text></svg>`;
  const url = `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
  clusterIconCache.set(cacheKey, url);
  return url;
}

/** DOM 标记的数据与渲染参数 */
export interface MarkerPayload {
  /** 日记标记 / 地点标记 / 同地点相册集 */
  kind: "diary" | "place" | "album";
  /** 唯一键：日记 ID、地点 key 或相册组 key */
  key: string;
  /** 悬停提示（标题/地点名） */
  label: string;
  /** 有封面就用圆形缩略图，没有就用圆点 */
  coverUrl?: string;
  /** 相册集叠加展示的图片（最多 3 张，超出的只在弹窗里看） */
  covers?: string[];
  /** 地点/相册标记上的日记数角标 */
  count?: number;
  onClick?: () => void;
  /** 悬停时把标记元素交回去，由地图组件决定弹什么（图集浮层） */
  onHoverEnter?: (element: HTMLElement) => void;
  onHoverLeave?: () => void;
}

interface DomMarkerOptions extends TMapDomOverlayOptions {
  payload: MarkerPayload;
}

/** 带自定义渲染能力的地图标记实例 */
export interface DomMarker extends TMapDomOverlay {
  setSelected(selected: boolean): void;
}

/**
 * 生成 DOM 标记类（必须等 SDK 加载后才能继承 TMap.DOMOverlay）。
 * 用 `declare` 声明 payload，避免 TS 类字段在 super() 之后把 onInit 存的值覆盖掉。
 */
export function createDomMarkerClass(
  TMap: TMapSdk
): new (options: DomMarkerOptions) => DomMarker {
  return class extends TMap.DOMOverlay {
    declare payload: MarkerPayload;

    onInit(options: TMapDomOverlayOptions): void {
      this.position = options.position;
      this.payload = (options as DomMarkerOptions).payload;
    }

    createDOM(): HTMLElement {
      const payload = this.payload;
      const el = document.createElement("div");
      el.className = `${MARKER_DOM_CLASS} ${MARKER_DOM_CLASS}--${payload.kind}`;
      el.title = payload.label;
      el.setAttribute("data-marker-key", payload.key);

      if (payload.kind === "album" && payload.covers?.length) {
        // 倒序 append：第一张最后进 DOM，才压在最上层
        const stack = document.createElement("div");
        stack.className = `${MARKER_DOM_CLASS}__stack`;
        payload.covers
          .slice(0, 3)
          .reverse()
          .forEach((cover, index) => {
            const img = document.createElement("img");
            // reverse 之后 index 0 是最底层
            img.className = `${MARKER_DOM_CLASS}__stack-img`;
            img.style.setProperty("--stack-level", String(index));
            img.src = cover;
            img.alt = "";
            img.loading = "lazy";
            stack.appendChild(img);
          });
        el.appendChild(stack);
        el.classList.add(`${MARKER_DOM_CLASS}--album`);
      } else if (payload.coverUrl) {
        const img = document.createElement("img");
        img.className = `${MARKER_DOM_CLASS}__img`;
        img.src = payload.coverUrl;
        img.alt = "";
        img.loading = "lazy";
        el.appendChild(img);
        el.classList.add(`${MARKER_DOM_CLASS}--photo`);
      } else {
        const dot = document.createElement("span");
        dot.className = `${MARKER_DOM_CLASS}__dot`;
        el.appendChild(dot);
      }

      if (payload.count && payload.count > 1) {
        const badge = document.createElement("span");
        badge.className = `${MARKER_DOM_CLASS}__badge`;
        badge.textContent = payload.count > 99 ? "99+" : String(payload.count);
        el.appendChild(badge);
      }

      el.addEventListener("click", event => {
        // 阻止冒泡，否则会在拖动地图/点击底图时被吃掉
        event.stopPropagation();
        payload.onClick?.();
      });

      if (payload.onHoverEnter) {
        el.addEventListener("mouseenter", () => payload.onHoverEnter?.(el));
      }
      if (payload.onHoverLeave) {
        el.addEventListener("mouseleave", () => payload.onHoverLeave?.());
      }
      return el;
    }

    updateDOM(): void {
      if (!this.map) {
        return;
      }
      const point = this.map.projectToContainer(this.position);
      this.dom.style.transform = `translate3d(${point.getX()}px, ${point.getY()}px, 0) translate(-50%, -50%)`;
    }

    setSelected(selected: boolean): void {
      this.dom.classList.toggle(`${MARKER_DOM_CLASS}--active`, selected);
    }
  };
}

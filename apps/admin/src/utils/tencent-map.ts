/**
 * 腾讯地图 JS SDK 动态加载器（按需注入，避免首屏加载地图库）。
 *
 * key 走 `VITE_TMAP_KEY` 环境变量；未配置时抛错由调用方降级为空态。
 * SDK 全局挂到 `window.TMap`，这里用最小接口描述用到的方法，避免引入官方类型包。
 */

/** SDK 脚本地址（v1.exp 为当前稳定版本线） */
const SDK_URL = "https://map.qq.com/api/gljs?v=1.exp";

/** 只描述本项目用到的 SDK 能力，避免 any 扩散 */
export interface TMapLatLng {
  latitude: number;
  longitude: number;
}

export interface TMapInstance {
  setCenter(center: TMapLatLng): void;
  setZoom(zoom: number): void;
  fitBounds(bounds: unknown, options?: { padding?: number }): void;
  addLayer(layer: unknown): void;
  on(event: string, handler: () => void): void;
  destroy(): void;
}

export interface TMapMarkerLayerOptions {
  map: TMapInstance;
  geometries: Array<{
    id: string;
    position: TMapLatLng;
    properties?: Record<string, unknown>;
  }>;
}

/**
 * InfoWindow 构造参数：**扁平**结构（map / position / content 同级）。
 * 写成 `{ map, options: {...} }` 会让 SDK 内部读到 null，抛
 * `Cannot read properties of null (reading 'x')`。
 */
export interface TMapWindowInfoOptions {
  map: TMapInstance;
  position: TMapLatLng;
  content: string;
  offset?: { x: number; y: number };
}

export interface TMapInfoWindow {
  open(): void;
  close(): void;
  setContent(content: string): void;
  setPosition(position: TMapLatLng): void;
}

export interface TMapSdk {
  Map: new (
    container: HTMLElement,
    options: { center: TMapLatLng; zoom: number }
  ) => TMapInstance;
  LatLng: new (latitude: number, longitude: number) => TMapLatLng;
  MultiMarker: new (options: TMapMarkerLayerOptions) => {
    on(
      event: string,
      handler: (event: { geometry?: { id: string } }) => void
    ): void;
  };
  MultiMarkerStyle: new () => unknown;
  InfoWindow: new (options: TMapWindowInfoOptions) => TMapInfoWindow;
  LatLngBounds: new () => { extend(position: TMapLatLng): void };
}

declare global {
  interface Window {
    TMap?: TMapSdk;
  }
}

/** 单例加载 Promise：并发调用复用同一次脚本注入 */
let loadPromise: Promise<TMapSdk> | null = null;

/**
 * 加载腾讯地图 SDK。
 * @throws 未配置 VITE_TMAP_KEY 或脚本加载失败
 */
export function loadTencentMap(): Promise<TMapSdk> {
  if (window.TMap) {
    return Promise.resolve(window.TMap);
  }
  if (loadPromise) {
    return loadPromise;
  }

  const key = import.meta.env.VITE_TMAP_KEY as string | undefined;
  if (!key) {
    return Promise.reject(new Error("未配置地图 Key（VITE_TMAP_KEY）"));
  }

  loadPromise = new Promise<TMapSdk>((resolve, reject) => {
    const script = document.createElement("script");
    script.src = `${SDK_URL}&key=${key}`;
    script.async = true;
    script.onload = () => {
      if (window.TMap) {
        resolve(window.TMap);
      } else {
        loadPromise = null;
        reject(new Error("地图 SDK 加载失败"));
      }
    };
    script.onerror = () => {
      // 失败清空单例，允许用户重试
      loadPromise = null;
      reject(new Error("地图 SDK 加载失败"));
    };
    document.head.appendChild(script);
  });
  return loadPromise;
}

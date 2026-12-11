/**
 * 腾讯地图 JS SDK 动态加载器（按需注入，避免首屏加载地图库）。
 *
 * key 走 `VITE_TMAP_KEY` 环境变量；未配置时抛错由调用方降级为空态。
 * SDK 全局挂到 `window.TMap`，这里用最小接口描述用到的方法，避免引入官方类型包。
 */

/**
 * SDK 脚本地址（v1.exp 为当前稳定版本线）。
 * `libraries=visualization` 才会注入 `TMap.visualization`（热力图在里头）。
 */
const SDK_URL = 'https://map.qq.com/api/gljs?v=1.exp&libraries=visualization'

export interface TMapLatLng {
  lat: number
  lng: number
}

/** 经纬度投影到容器像素后的返回值 */
export interface TMapPoint {
  getX(): number
  getY(): number
}

/** 视野范围（map.getBounds() 的返回值） */
export interface TMapBounds {
  getSouthWest(): TMapLatLng
  getNorthEast(): TMapLatLng
}

export interface TMapInstance {
  setCenter(center: TMapLatLng): void
  getCenter(): TMapLatLng
  setZoom(zoom: number): void
  getZoom(): number
  fitBounds(bounds: TMapBounds, options?: { padding?: number }): void
  getBounds(): TMapBounds
  projectToContainer(position: TMapLatLng): TMapPoint
  on(event: string, handler: () => void): void
  off(event: string, handler: () => void): void
  destroy(): void
}

export interface TMapMarkerGeometry {
  id: string
  position: TMapLatLng
  styleId?: string
  properties?: Record<string, unknown>
}

export interface TMapMarkerStyleOptions {
  src: string
  width: number
  height: number
  anchor?: { x: number; y: number }
  rotate?: number
  opacity?: number
  zIndex?: number
}

export interface TMapMarkerClickEvent {
  geometry?: { id: string }
}

export interface TMapMarkerLayerOptions {
  map: TMapInstance
  /** 值可以是 TMap.MarkerStyle 实例，也可以是等价普通对象 */
  styles?: Record<string, unknown>
  geometries: TMapMarkerGeometry[]
}

export interface TMapMarkerLayer {
  on(event: string, handler: (event: TMapMarkerClickEvent) => void): void
  setGeometries(geometries: TMapMarkerGeometry[]): void
  setMap(map: TMapInstance | null): void
  setVisible(visible: boolean): void
  destroy(): void
}

/**
 * 自定义 DOM 覆盖物（照片/圆点标记）。
 * SDK 在构造期回调 onInit/createDOM，之后随地图 move 调 updateDOM，
 * 因此子类用 `declare` 声明字段，避免类字段初始化覆盖 onInit 存的值。
 */
export interface TMapDomOverlayOptions {
  map: TMapInstance | null
  position: TMapLatLng
  enableCollision?: boolean
  isStopPropagation?: boolean
  [key: string]: unknown
}

export interface TMapDomOverlay {
  dom: HTMLElement
  map: TMapInstance | null
  position: TMapLatLng
  setMap(map: TMapInstance | null): TMapDomOverlay
  update(): void
  destroy(): void
  onInit(options: TMapDomOverlayOptions): void
  createDOM(): HTMLElement
  updateDOM(): void
  onDestroy(): void
}

export type TMapDomOverlayCtor = new (options: TMapDomOverlayOptions) => TMapDomOverlay

/** 热力图（TMap.visualization.Heat） */
export interface TMapHeatPoint {
  lat: number
  lng: number
  count: number
}

export interface TMapHeatOptions {
  radius?: number
  opacity?: number
  min?: number
  max?: number
  /** SDK 认的是「直接给色标 map」，不是 {stops: {...}} */
  gradientColor?: Record<string, string>
  zIndex?: number
}

export interface TMapHeatLayer {
  addTo(map: TMapInstance): TMapHeatLayer
  setData(points: TMapHeatPoint[]): void
  remove(): void
}

export interface TMapSdk {
  Map: new (container: HTMLElement, options: { center: TMapLatLng; zoom: number }) => TMapInstance
  LatLng: new (latitude: number, longitude: number) => TMapLatLng
  LatLngBounds: new () => TMapBounds & { extend(position: TMapLatLng): void }
  MultiMarker: new (options: TMapMarkerLayerOptions) => TMapMarkerLayer
  MarkerStyle: new (options: TMapMarkerStyleOptions) => unknown
  DOMOverlay: TMapDomOverlayCtor
  visualization: {
    Heat: new (options?: TMapHeatOptions) => TMapHeatLayer
  }
}

declare global {
  interface Window {
    TMap?: TMapSdk
  }
}

/** 单例加载 Promise：并发调用复用同一次脚本注入 */
let loadPromise: Promise<TMapSdk> | null = null

/**
 * 加载腾讯地图 SDK。
 * @throws 未配置 VITE_TMAP_KEY 或脚本加载失败
 */
export function loadTencentMap(): Promise<TMapSdk> {
  if (window.TMap) {
    return Promise.resolve(window.TMap)
  }
  if (loadPromise) {
    return loadPromise
  }

  const key = import.meta.env.VITE_TMAP_KEY as string | undefined
  if (!key) {
    return Promise.reject(new Error('未配置地图 Key（VITE_TMAP_KEY）'))
  }

  loadPromise = new Promise<TMapSdk>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `${SDK_URL}&key=${key}`
    script.async = true
    script.onload = () => {
      if (window.TMap) {
        resolve(window.TMap)
      } else {
        loadPromise = null
        reject(new Error('地图 SDK 加载失败'))
      }
    }
    script.onerror = () => {
      // 失败清空单例，允许用户重试
      loadPromise = null
      reject(new Error('地图 SDK 加载失败'))
    }
    document.head.appendChild(script)
  })
  return loadPromise
}
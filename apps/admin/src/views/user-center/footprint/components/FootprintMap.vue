<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from "vue";
import { Loading } from "@element-plus/icons-vue";
import {
  loadTencentMap,
  type TMapHeatLayer,
  type TMapInstance,
  type TMapMarkerLayer,
  type TMapSdk
} from "@/utils/tencent-map";
import { resolveImage } from "@/utils/image";
import { ImagesBadge } from "@/components/inspira-ui/images-badge";
import {
  clusterIconUrl,
  clusterPoints,
  createDomMarkerClass,
  gridSizeForZoom,
  type ClusterGroup,
  type DomMarker
} from "../markers";
import type { FootprintMapPoint, FootprintPlace } from "../useFootprint";

defineOptions({ name: "FootprintMap" });

const props = defineProps<{
  points: FootprintMapPoint[];
  places: FootprintPlace[];
  mode: "diary" | "place";
  selectedKey?: string;
  heatOn: boolean;
  loading: boolean;
}>();

const emit = defineEmits<{
  (event: "select-diary", id: string): void;
  (event: "select-place", key: string): void;
  (event: "open-album", keys: string[]): void;
}>();

/** 默认视野：中国地理中心，有点位后自适应 */
const DEFAULT_CENTER = { lat: 34.0, lng: 108.0, zoom: 4 };
/** 单点标记上限：超过就再聚合一级，避免几百个 DOM 覆盖物拖慢拖拽 */
const MAX_SINGLE_MARKERS = 220;
/** 热力图聚合网格（度）：只影响热力显示，不改动原始点位 */
const HEAT_CELL = 0.01;

const wrapperRef = ref<HTMLElement | null>(null);
const containerRef = ref<HTMLElement | null>(null);
const mapError = ref("");
const isFullscreen = ref(false);

let sdk: TMapSdk | null = null;
let map: TMapInstance | null = null;
let clusterLayer: TMapMarkerLayer | null = null;
let heatLayer: TMapHeatLayer | null = null;
let domMarkerCtor: ReturnType<typeof createDomMarkerClass> | null = null;
let domMarkers: Array<{ key: string; marker: DomMarker }> = [];
/** 当前簇的数据，供点击时放大用 */
let clusterGroups = new Map<string, ClusterGroup<FootprintMapPoint>>();
let hasFitted = false;
let lastSignature = "";
let resizeObserver: ResizeObserver | null = null;
let idleTimer: number | undefined;

/** 悬停图集浮层：标记上方弹出图片夹，点开进相册查看器 */
interface HoverCard {
  keys: string[];
  label: string;
  images: string[];
  x: number;
  y: number;
}

const hoverCard = ref<HoverCard | null>(null);
let hoverTimer: number | undefined;

/** 标记元素 → 地图容器内的像素坐标（浮层贴在上方） */
function markerAnchor(element: HTMLElement): { x: number; y: number } {
  const wrapper = wrapperRef.value;
  if (!wrapper) {
    return { x: 0, y: 0 };
  }
  const rect = element.getBoundingClientRect();
  const base = wrapper.getBoundingClientRect();
  return {
    x: rect.left + rect.width / 2 - base.left,
    y: rect.top - base.top - 6
  };
}

function showHoverCard(
  data: { keys: string[]; label: string; images: string[] },
  element: HTMLElement
): void {
  if (!data.images.length) {
    return;
  }
  window.clearTimeout(hoverTimer);
  hoverCard.value = { ...data, ...markerAnchor(element) };
}

function keepHoverCard(): void {
  window.clearTimeout(hoverTimer);
}

/** 留一点缓冲：从标记移到浮层要跨过一小段空隙 */
function scheduleHideHoverCard(): void {
  window.clearTimeout(hoverTimer);
  hoverTimer = window.setTimeout(() => {
    hoverCard.value = null;
  }, 180);
}

function openHoveredAlbum(): void {
  if (!hoverCard.value) {
    return;
  }
  emit("open-album", hoverCard.value.keys);
  hoverCard.value = null;
}

function inView(lat: number, lng: number): boolean {
  if (!map) {
    return true;
  }
  const bounds = map.getBounds();
  const southWest = bounds.getSouthWest();
  const northEast = bounds.getNorthEast();
  return (
    lat >= southWest.lat &&
    lat <= northEast.lat &&
    lng >= southWest.lng &&
    lng <= northEast.lng
  );
}

/** 清掉上一轮覆盖物 */
function clearOverlays(): void {
  domMarkers.forEach(item => item.marker.destroy());
  domMarkers = [];
  clusterLayer?.destroy();
  clusterLayer = null;
  heatLayer?.remove();
  heatLayer = null;
  clusterGroups = new Map();
  window.clearTimeout(hoverTimer);
  hoverCard.value = null;
}

interface AlbumGroup {
  key: string;
  label: string;
  lat: number;
  lng: number;
  points: FootprintMapPoint[];
  covers: string[];
}

/**
 * 同一地点（后端 placeKey 相同）的多篇日记在地图上合成一个相册集：
 * 叠放最多 3 张图，其余只在点开后的弹窗里看。
 */
function groupByPlace(singles: ClusterGroup<FootprintMapPoint>[]): {
  plainPoints: FootprintMapPoint[];
  albums: AlbumGroup[];
} {
  const buckets = new Map<string, FootprintMapPoint[]>();
  singles.forEach(group => {
    const point = group.items[0];
    const key = point.placeKey || `diary:${point.key}`;
    const list = buckets.get(key);
    if (list) {
      list.push(point);
      return;
    }
    buckets.set(key, [point]);
  });

  const plainPoints: FootprintMapPoint[] = [];
  const albums: AlbumGroup[] = [];
  buckets.forEach((points, key) => {
    if (points.length === 1) {
      plainPoints.push(points[0]);
      return;
    }
    const covers: string[] = [];
    points.some(point => {
      (point.images ?? []).forEach(path => {
        const cover = resolveImage(path);
        if (covers.length < 3 && !covers.includes(cover)) {
          covers.push(cover);
        }
      });
      return covers.length >= 3;
    });
    const lat =
      points.reduce((sum, point) => sum + point.lat, 0) / points.length;
    const lng =
      points.reduce((sum, point) => sum + point.lng, 0) / points.length;
    albums.push({
      key: `album:${key}`,
      label: points[0].locationName || points[0].city || "同一地点",
      lat,
      lng,
      points,
      covers
    });
  });
  return { plainPoints, albums };
}

function renderDiaryMarkers(): void {
  const TMap = sdk;
  const mapInstance = map;
  const MarkerCtor = domMarkerCtor;
  if (!TMap || !mapInstance || !MarkerCtor) {
    return;
  }

  const visible = props.points.filter(point => inView(point.lat, point.lng));
  let zoom = Math.round(mapInstance.getZoom());
  let groups = clusterPoints(visible, zoom);
  // DOM 覆盖物太多会拖慢拖拽，逐级加大聚合粒度
  while (
    groups.filter(group => group.count === 1).length > MAX_SINGLE_MARKERS &&
    zoom > 3
  ) {
    zoom -= 1;
    groups = clusterPoints(visible, zoom);
  }

  const clusters = groups.filter(group => group.count > 1);
  const singles = groups.filter(group => group.count === 1);

  if (clusters.length) {
    const styles: Record<string, unknown> = {};
    clusters.forEach(group => {
      const styleId = `count-${group.count}`;
      if (!styles[styleId]) {
        styles[styleId] = new TMap.MarkerStyle({
          src: clusterIconUrl(group.count),
          width: 40,
          height: 40,
          anchor: { x: 20, y: 20 }
        });
      }
      clusterGroups.set(group.key, group);
    });

    const layer = new TMap.MultiMarker({
      map: mapInstance,
      styles,
      geometries: clusters.map(group => ({
        id: group.key,
        styleId: `count-${group.count}`,
        position: new TMap.LatLng(group.lat, group.lng)
      }))
    });
    clusterLayer = layer;

    layer.on("click", event => {
      const key = event.geometry?.id;
      const group = key ? clusterGroups.get(key) : undefined;
      if (!group) {
        return;
      }
      if (group.count === 1) {
        emit("select-diary", group.items[0].key);
        return;
      }
      const bounds = new TMap.LatLngBounds();
      group.items.forEach(item =>
        bounds.extend(new TMap.LatLng(item.lat, item.lng))
      );
      mapInstance.fitBounds(bounds, { padding: 80 });
    });
  }

  const { plainPoints, albums } = groupByPlace(singles);

  albums.forEach(album => {
    const marker = new MarkerCtor({
      map: mapInstance,
      position: new TMap.LatLng(album.lat, album.lng),
      payload: {
        kind: "album",
        key: album.key,
        label: `${album.label} · ${album.points.length} 篇`,
        covers: album.covers,
        count: album.points.length,
        onClick: () =>
          emit(
            "open-album",
            album.points.map(point => point.key)
          ),
        onHoverEnter: element =>
          showHoverCard(
            {
              keys: album.points.map(point => point.key),
              label: album.label,
              images: album.covers
            },
            element
          ),
        onHoverLeave: scheduleHideHoverCard
      }
    });
    marker.setSelected(
      album.points.some(point => point.key === props.selectedKey)
    );
    domMarkers.push({ key: album.key, marker });
  });

  plainPoints.forEach(point => {
    const images = (point.images ?? []).map(path => resolveImage(path));
    const marker = new MarkerCtor({
      map: mapInstance,
      position: new TMap.LatLng(point.lat, point.lng),
      payload: {
        kind: "diary",
        key: point.key,
        label: point.title || "日记",
        coverUrl: point.coverImage ? resolveImage(point.coverImage) : undefined,
        onClick: () => {
          emit("select-diary", point.key);
        },
        onHoverEnter: element =>
          showHoverCard(
            { keys: [point.key], label: point.title || "日记", images },
            element
          ),
        onHoverLeave: scheduleHideHoverCard
      }
    });
    marker.setSelected(point.key === props.selectedKey);
    domMarkers.push({ key: point.key, marker });
  });
}

function renderPlaceMarkers(): void {
  const TMap = sdk;
  const mapInstance = map;
  const MarkerCtor = domMarkerCtor;
  if (!TMap || !mapInstance || !MarkerCtor) {
    return;
  }

  props.places
    .filter(place => inView(place.lat, place.lng))
    .forEach(place => {
      const marker = new MarkerCtor({
        map: mapInstance,
        position: new TMap.LatLng(place.lat, place.lng),
        payload: {
          kind: "place",
          key: place.key,
          label: place.name,
          coverUrl: place.coverImage
            ? resolveImage(place.coverImage)
            : undefined,
          count: place.count,
          onClick: () => {
            emit("select-place", place.key);
          }
        }
      });
      marker.setSelected(place.key === props.selectedKey);
      domMarkers.push({ key: place.key, marker });
    });
}

/** 热力图：按 HEAT_CELL 聚合后喂给 SDK，避免把几千个原始点直接丢给渲染层 */
function renderHeat(): void {
  const TMap = sdk;
  const mapInstance = map;
  if (!TMap || !mapInstance || !props.points.length) {
    return;
  }
  const buckets = new Map<
    string,
    { lat: number; lng: number; count: number }
  >();
  props.points.forEach(point => {
    const key = `${Math.floor(point.lat / HEAT_CELL)}|${Math.floor(point.lng / HEAT_CELL)}`;
    const existed = buckets.get(key);
    if (existed) {
      existed.count += 1;
      return;
    }
    buckets.set(key, { lat: point.lat, lng: point.lng, count: 1 });
  });

  const heatPoints = Array.from(buckets.values());
  const maxCount = heatPoints.reduce(
    (max, point) => Math.max(max, point.count),
    1
  );

  heatLayer = new TMap.visualization.Heat({
    radius: 36,
    opacity: 0.85,
    min: 0,
    // max 必须大于 min，否则 SDK 会报「Heat.max 应大于 Heat.min」
    max: Math.max(maxCount, 2),
    gradientColor: {
      0.2: "#4F46E5",
      0.5: "#8b5cf6",
      0.8: "#ec4899",
      1: "#f59e0b"
    }
  }).addTo(mapInstance);
  heatLayer.setData(heatPoints);
}

function fitToPoints(): void {
  const TMap = sdk;
  const mapInstance = map;
  if (!TMap || !mapInstance || !props.points.length) {
    return;
  }
  if (props.points.length === 1) {
    mapInstance.setCenter(
      new TMap.LatLng(props.points[0].lat, props.points[0].lng)
    );
    mapInstance.setZoom(14);
    return;
  }
  const bounds = new TMap.LatLngBounds();
  props.points.forEach(point =>
    bounds.extend(new TMap.LatLng(point.lat, point.lng))
  );
  mapInstance.fitBounds(bounds, { padding: 70 });
}

/** 定位到单个坐标（面板点选地点/日记时用） */
function focusOn(lat: number, lng: number, zoom = 15): void {
  const TMap = sdk;
  if (!TMap || !map) {
    return;
  }
  map.setCenter(new TMap.LatLng(lat, lng));
  map.setZoom(zoom);
}

/** 把一批点装进视野（城市档案用） */
function focusPoints(list: FootprintMapPoint[]): void {
  const TMap = sdk;
  if (!TMap || !map || !list.length) {
    return;
  }
  if (list.length === 1) {
    focusOn(list[0].lat, list[0].lng, 14);
    return;
  }
  const bounds = new TMap.LatLngBounds();
  list.forEach(point => bounds.extend(new TMap.LatLng(point.lat, point.lng)));
  map.fitBounds(bounds, { padding: 70 });
}

defineExpose({ focusOn, focusPoints });

/** 渲染签名：拖一点地图就重建全部覆盖物会明显掉帧，参数没变就跳过 */
function renderSignature(): string {
  if (!map) {
    return "";
  }
  const zoom = Math.round(map.getZoom());
  const visibleDiaries = props.points.filter(point =>
    inView(point.lat, point.lng)
  ).length;
  const visiblePlaces = props.places.filter(place =>
    inView(place.lat, place.lng)
  ).length;
  return [
    props.mode,
    props.heatOn ? "heat" : "marker",
    gridSizeForZoom(zoom),
    props.points.length,
    props.places.length,
    visibleDiaries,
    visiblePlaces
  ].join("|");
}

function render(options: { fit?: boolean; force?: boolean } = {}): void {
  if (!map) {
    return;
  }
  const signature = renderSignature();
  if (!options.force && signature === lastSignature) {
    return;
  }
  lastSignature = signature;
  clearOverlays();
  if (props.heatOn) {
    renderHeat();
    return;
  }
  if (props.mode === "place") {
    renderPlaceMarkers();
  } else {
    renderDiaryMarkers();
  }
  if (options.fit && !hasFitted && props.points.length) {
    hasFitted = true;
    fitToPoints();
    // fitBounds 之后视野变了，覆盖物要按新视野重建一次
    scheduleRender();
  }
}

/** 视野变化：拖动/缩放停下来后重建覆盖物 */
function scheduleRender(): void {
  window.clearTimeout(idleTimer);
  idleTimer = window.setTimeout(() => render(), 150);
}

function applySelection(): void {
  domMarkers.forEach(({ key, marker }) =>
    marker.setSelected(key === props.selectedKey)
  );
}

async function toggleFullscreen(): Promise<void> {
  const element = wrapperRef.value;
  if (!element) {
    return;
  }
  try {
    if (document.fullscreenElement) {
      await document.exitFullscreen();
    } else {
      await element.requestFullscreen();
    }
  } catch {
    // 浏览器拒绝全屏（权限/策略）时不打断使用，忽略即可
  }
}

/** 容器尺寸变化后通知 SDK 重算画布（切全屏、窗口缩放都会触发） */
function notifyResize(): void {
  window.dispatchEvent(new Event("resize"));
}

function onFullscreenChange(): void {
  isFullscreen.value = Boolean(document.fullscreenElement);
  window.setTimeout(notifyResize, 80);
}

async function init(): Promise<void> {
  mapError.value = "";
  try {
    const TMap = await loadTencentMap();
    sdk = TMap;
    const container = containerRef.value;
    if (!container) {
      return;
    }
    domMarkerCtor = createDomMarkerClass(TMap);
    const mapInstance = new TMap.Map(container, {
      center: new TMap.LatLng(DEFAULT_CENTER.lat, DEFAULT_CENTER.lng),
      zoom: DEFAULT_CENTER.zoom,
      showControl: false,
      pitchable: false,
      rotatable: false
    });
    map = mapInstance;

    mapInstance.on("idle", scheduleRender);
    mapInstance.on("zoom_changed", scheduleRender);

    resizeObserver = new ResizeObserver(notifyResize);
    resizeObserver.observe(container);

    render({ fit: true, force: true });
  } catch (error) {
    const message = (error as Error)?.message ?? "";
    mapError.value = message.includes("Key")
      ? "地图 Key 还没配置，先用右侧列表查看足迹。"
      : "地图加载失败，先用右侧列表查看足迹。";
  }
}

onMounted(() => {
  document.addEventListener("fullscreenchange", onFullscreenChange);
  init();
});

watch(
  () => [props.points, props.mode, props.heatOn],
  () => render({ fit: true, force: true })
);

watch(() => props.selectedKey, applySelection);

onBeforeUnmount(() => {
  window.clearTimeout(idleTimer);
  document.removeEventListener("fullscreenchange", onFullscreenChange);
  resizeObserver?.disconnect();
  resizeObserver = null;
  clearOverlays();
  map?.off("idle", scheduleRender);
  map?.off("zoom_changed", scheduleRender);
  map?.destroy();
  map = null;
  sdk = null;
  domMarkerCtor = null;
  if (wrapperRef.value && document.fullscreenElement === wrapperRef.value) {
    document.exitFullscreen().catch(() => undefined);
  }
});
</script>

<template>
  <div ref="wrapperRef" class="fp-map">
    <div ref="containerRef" class="fp-map__canvas" />

    <div
      v-if="hoverCard"
      class="fp-hover"
      :style="{ left: `${hoverCard.x}px`, top: `${hoverCard.y}px` }"
      @mouseenter="keepHoverCard"
      @mouseleave="scheduleHideHoverCard"
      @click="openHoveredAlbum"
    >
      <ImagesBadge
        :images="hoverCard.images"
        :text="hoverCard.label"
        :folder-size="{ width: 34, height: 26 }"
        :teaser-image-size="{ width: 20, height: 14 }"
        :hover-image-size="{ width: 62, height: 42 }"
        :hover-translate-y="-44"
        :hover-spread="30"
        :hover-rotation="14"
      />
    </div>

    <button
      v-if="!mapError"
      type="button"
      class="fp-map__fullscreen"
      :title="isFullscreen ? '退出全屏' : '全屏查看'"
      @click="toggleFullscreen"
    >
      {{ isFullscreen ? "退出全屏" : "全屏" }}
    </button>

    <div v-if="mapError" class="fp-map__fallback">
      <div class="fp-map__fallback-title">地图暂时用不了</div>
      <p class="fp-map__fallback-desc">{{ mapError }}</p>
    </div>

    <div v-else-if="!loading && !points.length" class="fp-map__fallback">
      <div class="fp-map__fallback-title">还没有带位置的日记</div>
      <p class="fp-map__fallback-desc">
        写日记时记一下当前位置，去过的城市就会出现在这里。
      </p>
    </div>

    <div v-if="loading" class="fp-map__loading">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>加载中…</span>
    </div>
  </div>
</template>

<style scoped lang="scss">
.fp-map {
  position: relative;
  height: 100%;
  /* 高度由页面栅格给，不再压低限，避免小屏时撑出滚动 */
  min-height: 0;
  overflow: hidden;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius-lg);
  box-shadow: 0 2px 14px rgb(26 26 34 / 4%);
}

.fp-map:fullscreen {
  height: 100vh;
  border-radius: 0;
}

.fp-map__canvas {
  width: 100%;
  height: 100%;
}

.fp-map__fullscreen {
  position: absolute;
  top: 14px;
  left: 14px;
  /* 地图内部面板 z-index 是 1000，控件要压在它上面才点得到 */
  z-index: 1100;
  padding: 6px 12px;
  font-size: 12px;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: rgb(255 255 255 / 92%);
  border: 1px solid var(--lr-line);
  border-radius: 999px;
  box-shadow: 0 2px 8px rgb(0 0 0 / 8%);
}

.fp-map__fallback {
  position: absolute;
  inset: 0;
  display: grid;
  gap: 6px;
  align-content: center;
  justify-items: center;
  padding: 24px;
  text-align: center;
  background: var(--lr-surface);
}

.fp-map__fallback-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-ink);
}

.fp-map__fallback-desc {
  max-width: 320px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--lr-ink-3);
}

.fp-map__loading {
  position: absolute;
  top: 14px;
  left: 50%;
  /* 地图内部面板 z-index 是 1000，控件要压在它上面才点得到 */
  z-index: 1100;
  display: inline-flex;
  gap: 6px;
  align-items: center;
  padding: 6px 14px;
  font-size: 12px;
  color: var(--lr-ink-2);
  background: rgb(255 255 255 / 92%);
  border-radius: 999px;
  box-shadow: 0 2px 8px rgb(0 0 0 / 8%);
  transform: translateX(-50%);
}

/* 标记悬停时的图集浮层：直接用图片夹本体，不再套一层白底面板 */
.fp-hover {
  position: absolute;
  /* 同样要压过地图内部 1000 的面板 */
  z-index: 1200;
  cursor: zoom-in;
  transform: translate(-50%, calc(-100% - 8px));
}

.fp-hover :deep(span) {
  max-width: 170px;
  padding: 3px 9px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  background: rgb(255 255 255 / 94%);
  border-radius: 999px;
  box-shadow: 0 4px 14px rgb(0 0 0 / 12%);
}

html.dark .fp-hover :deep(span) {
  background: rgb(26 30 40 / 92%);
}
</style>

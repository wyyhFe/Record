<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import { getDiaryMapPoints, type DiaryMapPoint } from "@/api/diary";
import {
  loadTencentMap,
  type TMapInfoWindow,
  type TMapInstance,
  type TMapSdk
} from "@/utils/tencent-map";

defineOptions({ name: "MeFootprint" });

const loading = ref(false);
const errorText = ref("");
const points = ref<DiaryMapPoint[]>([]);

const containerRef = ref<HTMLElement | null>(null);
let mapInstance: TMapInstance | null = null;
let infoWindow: TMapInfoWindow | null = null;

/** 只有带经纬度的点才能上图 */
const located = computed(() =>
  points.value.filter(
    point =>
      typeof point.latitude === "number" && typeof point.longitude === "number"
  )
);

const cities = computed(() => {
  const set = new Set<string>();
  located.value.forEach(point => {
    if (point.city) set.add(point.city);
  });
  return Array.from(set);
});

function popupHtml(point: DiaryMapPoint) {
  const title = point.title ?? "日记";
  const meta = [point.recordDate, point.locationName]
    .filter(Boolean)
    .join(" · ");
  return `<div style="padding:8px 10px;font-size:12px;line-height:1.6">
    <div style="font-weight:600">${title}</div>
    <div style="color:#8c91a3">${meta}</div>
  </div>`;
}

/**
 * 建图。
 * 必须等容器真正可见后再构造：腾讯 GL 地图会读 clientWidth，容器还是 display:none
 * 时内部拿到 null，直接抛 `Cannot read properties of null (reading 'x')`。
 */
function buildMap(TMap: TMapSdk) {
  if (!containerRef.value) return;
  const data = located.value;
  if (!data.length) return;

  mapInstance?.destroy();
  const map = new TMap.Map(containerRef.value, {
    center: new TMap.LatLng(data[0].latitude, data[0].longitude),
    zoom: 10
  });
  mapInstance = map;

  const markerLayer = new TMap.MultiMarker({
    map,
    geometries: data.map(point => ({
      id: String(point.id),
      position: new TMap.LatLng(point.latitude, point.longitude)
    })) as any
  });

  infoWindow = new TMap.InfoWindow({
    map,
    position: new TMap.LatLng(data[0].latitude, data[0].longitude),
    content: popupHtml(data[0])
  });
  infoWindow.close();

  markerLayer.on("click", event => {
    const id = event?.geometry?.id;
    const point = data.find(item => String(item.id) === String(id));
    if (!point || !infoWindow) return;
    infoWindow.setContent(popupHtml(point));
    infoWindow.setPosition(new TMap.LatLng(point.latitude, point.longitude));
    infoWindow.open();
  });

  if (data.length > 1) {
    const bounds = new TMap.LatLngBounds();
    data.forEach(point =>
      bounds.extend(new TMap.LatLng(point.latitude, point.longitude))
    );
    map.fitBounds(bounds, { padding: 60 });
  }
}

async function load() {
  loading.value = true;
  errorText.value = "";
  try {
    const { code, data } = await getDiaryMapPoints();
    if (code === 0) points.value = data ?? [];
    const TMap = await loadTencentMap();
    // 等 v-show 把画布从 display:none 切回来，否则 SDK 量不到尺寸
    await nextTick();
    buildMap(TMap);
  } catch (error: any) {
    const raw = String(error?.message ?? "");
    // Key 没配是部署配置问题，不是用户能修的，换成不吓人的说明
    errorText.value = raw.includes("Key")
      ? "地图 Key 还没配置，先用下面的列表查看足迹。"
      : raw || "地图加载失败";
  } finally {
    loading.value = false;
  }
}

onMounted(load);

onBeforeUnmount(() => {
  infoWindow?.close();
  infoWindow = null;
  mapInstance?.destroy();
  mapInstance = null;
});
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">足迹</h1>
        <p class="uc-subtitle">把写日记时记下的地点连起来看。</p>
      </div>
      <div class="lr-row lr-gap-10">
        <span class="uc-pill">{{ located.length }} 个地点</span>
        <span v-if="cities.length" class="uc-pill">
          {{ cities.slice(0, 4).join(" / ") }}
        </span>
      </div>
    </div>

    <div v-loading="loading" class="map-card">
      <div v-if="errorText" class="map-fallback">
        <div class="uc-empty-title">地图暂时用不了</div>
        <p class="uc-empty-desc">{{ errorText }}</p>
        <p class="uc-empty-desc">下面是已经记录过地点的日记，可以照样查看。</p>
      </div>
      <div
        v-show="!errorText && located.length"
        ref="containerRef"
        class="map-canvas"
      />

      <div v-if="!loading && !located.length" class="map-fallback">
        <div class="uc-empty-title">还没有带地点的日记</div>
        <p class="uc-empty-desc">
          写日记时填一下地点，去过的地方就会出现在这里。
        </p>
      </div>
    </div>

    <div v-if="located.length" class="map-list">
      <article v-for="point in located" :key="point.id" class="uc-card map-row">
        <div>
          <div class="map-row-title">{{ point.title || "日记" }}</div>
          <div class="map-row-meta">
            {{ point.recordDate || "" }}
            <template v-if="point.locationName">
              · {{ point.locationName }}
            </template>
          </div>
        </div>
        <span class="lr-muted lr-num" style="font-size: 11.5px">
          {{ point.city || "" }}
        </span>
      </article>
    </div>
  </div>
</template>

<style scoped lang="scss">
.map-card {
  position: relative;
  min-height: 420px;
  overflow: hidden;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
}

.map-canvas {
  width: 100%;
  height: 460px;
}

.map-fallback {
  display: grid;
  place-items: center;
  min-height: 420px;
  padding: 24px;
  text-align: center;
}

.map-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
  margin-top: 16px;
}

.map-row {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
}

.map-row-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lr-ink);
}

.map-row-meta {
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}
</style>

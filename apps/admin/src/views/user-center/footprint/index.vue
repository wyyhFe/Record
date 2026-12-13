<script setup lang="ts">
import { computed, ref } from "vue";
import { useRouter } from "vue-router";
import { Refresh } from "@element-plus/icons-vue";
import { useFootprint } from "./useFootprint";
import FootprintFilters from "./components/FootprintFilters.vue";
import FootprintMap from "./components/FootprintMap.vue";
import FootprintPanel from "./components/FootprintPanel.vue";
import FootprintPhotoDialog from "./components/FootprintPhotoDialog.vue";
import type { FootprintMapPoint } from "./useFootprint";

defineOptions({ name: "MeFootprint" });

const router = useRouter();

const {
  data,
  loading,
  error,
  filters,
  points,
  places,
  visiblePlaces,
  months,
  load,
  resetFilters
} = useFootprint();

/** 地图视图：日记 / 地点（面板是切换入口，地图负责呈现） */
const viewMode = ref<"diary" | "place">("diary");
/** 当前选中的日记 ID 或地点 key，地图与面板共享 */
const selectedKey = ref("");
const heatOn = ref(false);

/** 相册弹窗：同一地点的多篇日记（地图相册标记）、单篇（列表缩略图）共用 */
const photoVisible = ref(false);
const photoPoints = ref<FootprintMapPoint[]>([]);
const photoLabel = ref("");

const mapRef = ref<InstanceType<typeof FootprintMap> | null>(null);
const panelRef = ref<InstanceType<typeof FootprintPanel> | null>(null);

const stats = computed(
  () =>
    data.value?.stats ?? {
      locatedCount: 0,
      cityCount: 0,
      placeCount: 0,
      filteredCount: 0
    }
);
const provinces = computed(() => data.value?.provinces ?? []);
const cities = computed(() => data.value?.cities ?? []);
const truncated = computed(() => Boolean(data.value?.truncated));
/** 城市档案入口：按日记数取前 6 个城市 */
const topCities = computed(() => cities.value.slice(0, 6));
const placeMode = computed(() => viewMode.value === "place");

/** 地图上点日记：只做选中 + 面板定位，不重新居中（否则点标记时地图会跳） */
function onMapSelectDiary(key: string): void {
  selectedKey.value = key;
  panelRef.value?.focusDiary(key);
}

/** 地图上点地点：打开地点档案，同样不改视野 */
function onMapSelectPlace(key: string): void {
  selectedKey.value = key;
  panelRef.value?.openPlace(key, false);
}

/** 面板里点日记文本：地图跟过去 */
function onListSelectDiary(key: string): void {
  selectedKey.value = key;
  const point = points.value.find(item => item.key === key);
  if (point) {
    mapRef.value?.focusOn(point.lat, point.lng, 15);
  }
}

function onFocusPlace(key: string): void {
  selectedKey.value = key;
  const place = places.value.find(item => item.key === key);
  if (place) {
    mapRef.value?.focusOn(place.lat, place.lng, 15);
  }
}

function onFocusCity(name: string): void {
  selectedKey.value = "";
  mapRef.value?.focusPoints(points.value.filter(point => point.city === name));
}

function openCityArchive(name: string): void {
  panelRef.value?.openCity(name);
}

/** 地图相册标记：同一地点的一组日记一起进弹窗 */
function openAlbum(keys: string[]): void {
  const matched = points.value.filter(point => keys.includes(point.key));
  if (!matched.length) {
    return;
  }
  photoPoints.value = matched;
  photoLabel.value =
    matched[0].locationName || matched[0].city || "同一地点的相册";
  photoVisible.value = true;
}

/** 列表缩略图：只展示这一篇的相册 */
function openPhoto(key: string): void {
  const point = points.value.find(item => item.key === key);
  if (!point) {
    return;
  }
  photoPoints.value = [point];
  photoLabel.value = "";
  photoVisible.value = true;
}

/** 打开日记详情：弹窗与列表里的「详情」都落到原有详情页 */
function openDiary(key: string): void {
  photoVisible.value = false;
  router.push(`/me/diary/detail/${key}`);
}
</script>

<template>
  <div class="uc-page fp-page">
    <section class="fp-toolbar">
      <div class="fp-toolbar__row">
        <div class="fp-stats">
          <span class="uc-pill">{{ stats.locatedCount }} 篇定位日记</span>
          <span class="uc-pill">{{ stats.cityCount }} 座城市</span>
          <span class="uc-pill">{{ stats.placeCount }} 个地点</span>
          <span class="uc-pill fp-stats__filter">
            当前筛选 {{ stats.filteredCount }} 篇
          </span>
          <span v-if="truncated" class="fp-stats__note">
            数量过多，地图只展示最近 2000 篇
          </span>
        </div>
        <div class="fp-actions">
          <el-switch
            v-model="heatOn"
            size="small"
            inline-prompt
            active-text="热力"
            inactive-text="标记"
          />
          <el-button size="small" :icon="Refresh" @click="load">刷新</el-button>
        </div>
      </div>

      <FootprintFilters
        v-model:preset="filters.preset"
        v-model:range="filters.range"
        v-model:province="filters.province"
        v-model:city="filters.city"
        v-model:content-type="filters.contentType"
        v-model:streak="filters.streak"
        :provinces="provinces"
        :cities="cities"
        :place-mode="placeMode"
        @reset="resetFilters"
      />

      <div v-if="topCities.length" class="fp-city-chips">
        <span class="fp-city-chips__label">城市记忆</span>
        <button
          v-for="city in topCities"
          :key="city.name"
          type="button"
          class="fp-city-chip"
          @click="openCityArchive(city.name)"
        >
          {{ city.name }}
          <em>{{ city.count }}</em>
        </button>
      </div>

      <el-alert
        v-if="error"
        type="warning"
        show-icon
        :closable="false"
        class="fp-alert"
      >
        <template #title>
          {{ error }}
          <el-button link type="primary" size="small" @click="load">
            重试
          </el-button>
        </template>
      </el-alert>
    </section>

    <div class="fp-body">
      <FootprintMap
        ref="mapRef"
        :points="points"
        :places="visiblePlaces"
        :mode="viewMode"
        :selected-key="selectedKey"
        :heat-on="heatOn"
        :loading="loading"
        @select-diary="onMapSelectDiary"
        @select-place="onMapSelectPlace"
        @open-album="openAlbum"
      />
      <FootprintPanel
        ref="panelRef"
        v-model:mode="viewMode"
        :points="points"
        :places="visiblePlaces"
        :months="months"
        :selected-key="selectedKey"
        @select-diary="onListSelectDiary"
        @focus-place="onFocusPlace"
        @focus-city="onFocusCity"
        @open-diary="openDiary"
        @open-photo="openPhoto"
      />
    </div>

    <FootprintPhotoDialog
      v-model="photoVisible"
      :points="photoPoints"
      :place-label="photoLabel"
      @open-diary="openDiary"
    />
  </div>
</template>

<style scoped lang="scss">
/* 地图页占满一屏：只有右侧列表内部滚动，页面本身不上下滑 */
.fp-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
  height: 100vh;
  padding-bottom: 18px;
  overflow: hidden;
}

.fp-toolbar {
  flex: 0 0 auto;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius-lg);
}

.fp-toolbar__row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px 0;
}

.fp-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.fp-stats__filter {
  --pill-color: var(--lr-primary);
  --pill-bg: var(--lr-primary-soft);
}

.fp-stats__note {
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.fp-actions {
  display: flex;
  gap: 10px;
  align-items: center;
}

.fp-alert {
  margin: 10px 14px 12px;
}

.fp-city-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  padding: 10px 14px 12px;
  border-top: 1px solid var(--lr-line);
}

.fp-city-chips__label {
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.fp-city-chip {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  padding: 3px 10px;
  font-size: 12px;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: var(--lr-surface-soft);
  border: 0;
  border-radius: 999px;
}

.fp-city-chip:hover {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
}

.fp-city-chip em {
  font-size: 10.5px;
  font-style: normal;
  color: var(--lr-ink-3);
}

.fp-body {
  display: grid;
  flex: 1;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 14px;
  min-height: 0;
}

@media (max-width: 1180px) {
  .fp-body {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: minmax(0, 0.9fr) minmax(0, 1.1fr);
  }
}
</style>

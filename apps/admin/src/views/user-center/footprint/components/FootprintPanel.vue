<script setup lang="ts">
import { computed, nextTick, ref, watch } from "vue";
import { resolveImage } from "@/utils/image";
import FootprintDiaryRow from "./FootprintDiaryRow.vue";
import FootprintPlaceRow from "./FootprintPlaceRow.vue";
import type {
  FootprintMapPoint,
  FootprintMonthGroup,
  FootprintPlace
} from "../useFootprint";

defineOptions({ name: "FootprintPanel" });

const props = defineProps<{
  points: FootprintMapPoint[];
  places: FootprintPlace[];
  months: FootprintMonthGroup[];
  selectedKey?: string;
}>();

const emit = defineEmits<{
  (event: "select-diary", key: string): void;
  (event: "focus-place", key: string): void;
  (event: "focus-city", name: string): void;
  (event: "open-diary", key: string): void;
  (event: "open-photo", key: string): void;
}>();

/** 地图视图模式（由页面持有，面板只负责切换入口） */
const mode = defineModel<"diary" | "place">("mode", { required: true });

const MODE_OPTIONS = [
  { label: "日记", value: "diary" },
  { label: "地点", value: "place" }
];

const panelRef = ref<HTMLElement | null>(null);
/** 档案视图：地点档案 / 城市档案；null 表示普通列表 */
const detail = ref<{ kind: "place" | "city"; key: string } | null>(null);
/** 日记视图下的列表呈现方式 */
const layout = ref<"list" | "timeline">("list");

const placeDetail = computed<FootprintPlace | null>(() => {
  if (detail.value?.kind !== "place") {
    return null;
  }
  const key = detail.value.key;
  return props.places.find(place => place.key === key) ?? null;
});

const cityDetail = computed(() => {
  if (detail.value?.kind !== "city") {
    return null;
  }
  const name = detail.value.key;
  const cityPoints = props.points.filter(point => point.city === name);
  const cityPlaces = props.places.filter(place => place.city === name);
  const dates = cityPoints
    .map(point => point.recordDate)
    .filter((date): date is string => Boolean(date))
    .sort();
  return {
    name,
    province: cityPoints[0]?.province,
    points: cityPoints,
    places: cityPlaces,
    firstDate: dates[0],
    lastDate: dates[dates.length - 1]
  };
});

const detailTitle = computed(() => {
  if (placeDetail.value) {
    return placeDetail.value.name;
  }
  if (cityDetail.value) {
    return `${cityDetail.value.name} · 城市记忆`;
  }
  return "";
});

/** 取若干张图做图片墙（每个点位最多带回 4 张，这里再限制总量） */
function imagesOf(points: FootprintMapPoint[], limit = 12): string[] {
  const images: string[] = [];
  points.some(point => {
    (point.images ?? []).forEach(image => {
      if (images.length < limit) {
        images.push(resolveImage(image));
      }
    });
    return images.length >= limit;
  });
  return images;
}

const placeImages = computed(() =>
  placeDetail.value ? imagesOf(placeDetail.value.points) : []
);
const cityImages = computed(() =>
  cityDetail.value ? imagesOf(cityDetail.value.points) : []
);

/** 打开地点档案；focus=false 用于「地图点标记」进来，避免地图被再次拽走 */
function openPlace(key: string, focus = true): void {
  detail.value = { kind: "place", key };
  if (focus) {
    emit("focus-place", key);
  }
}

function openCity(name: string): void {
  if (!name) {
    return;
  }
  detail.value = { kind: "city", key: name };
  emit("focus-city", name);
}

function backToList(): void {
  detail.value = null;
}

async function scrollToKey(key: string): Promise<void> {
  await nextTick();
  const panel = panelRef.value;
  if (!panel) {
    return;
  }
  const target = panel.querySelector<HTMLElement>(
    `[data-key="${key.replace(/"/g, '\\"')}"]`
  );
  target?.scrollIntoView({ block: "nearest", behavior: "smooth" });
}

/** 地图点日记后，面板回到列表并滚到这一条 */
function focusDiary(key: string): void {
  detail.value = null;
  scrollToKey(key);
}

watch(
  () => props.selectedKey,
  key => {
    if (key) {
      scrollToKey(key);
    }
  }
);

watch(mode, () => {
  detail.value = null;
  layout.value = "list";
});

defineExpose({ openPlace, openCity, backToList, focusDiary });
</script>

<template>
  <aside ref="panelRef" class="fp-panel">
    <div class="fp-panel__head">
      <template v-if="detail">
        <el-button link type="primary" size="small" @click="backToList">
          ← 返回
        </el-button>
        <span class="fp-panel__title">{{ detailTitle }}</span>
      </template>
      <template v-else>
        <el-segmented v-model="mode" :options="MODE_OPTIONS" size="small" />
        <el-radio-group v-if="mode === 'diary'" v-model="layout" size="small">
          <el-radio-button value="list">列表</el-radio-button>
          <el-radio-button value="timeline">时间轴</el-radio-button>
        </el-radio-group>
      </template>
    </div>

    <div class="fp-panel__body">
      <!-- 地点档案 -->
      <template v-if="placeDetail">
        <div class="fp-archive__stats">
          <div>
            <span class="fp-archive__num">{{ placeDetail.count }}</span>
            <span class="fp-archive__label">篇日记</span>
          </div>
          <div>
            <span class="fp-archive__num">{{
              placeDetail.firstDate ?? "—"
            }}</span>
            <span class="fp-archive__label">首次记录</span>
          </div>
          <div>
            <span class="fp-archive__num">{{
              placeDetail.lastDate ?? "—"
            }}</span>
            <span class="fp-archive__label">最近记录</span>
          </div>
        </div>
        <div class="fp-archive__sub">
          <span>{{
            [placeDetail.province, placeDetail.city, placeDetail.district]
              .filter(Boolean)
              .join(" / ")
          }}</span>
          <el-button
            v-if="placeDetail.city"
            link
            type="primary"
            size="small"
            @click="openCity(placeDetail.city)"
          >
            {{ placeDetail.city }} 档案
          </el-button>
        </div>
        <div v-if="placeImages.length" class="fp-wall">
          <img
            v-for="image in placeImages"
            :key="image"
            :src="image"
            alt=""
            loading="lazy"
          />
        </div>
        <div class="fp-group-title">日记 · {{ placeDetail.points.length }}</div>
        <FootprintDiaryRow
          v-for="point in placeDetail.points"
          :key="point.key"
          :point="point"
          :selected="point.key === selectedKey"
          @select="emit('select-diary', $event)"
          @open="emit('open-diary', $event)"
          @photo="emit('open-photo', $event)"
        />
      </template>

      <!-- 城市档案 -->
      <template v-else-if="cityDetail">
        <div class="fp-archive__stats">
          <div>
            <span class="fp-archive__num">{{ cityDetail.points.length }}</span>
            <span class="fp-archive__label">篇日记</span>
          </div>
          <div>
            <span class="fp-archive__num">{{ cityDetail.places.length }}</span>
            <span class="fp-archive__label">个地点</span>
          </div>
          <div>
            <span class="fp-archive__num">{{
              cityDetail.lastDate ?? "—"
            }}</span>
            <span class="fp-archive__label">最近记录</span>
          </div>
        </div>
        <div class="fp-archive__sub">
          <span>
            {{ cityDetail.province }} · 首次 {{ cityDetail.firstDate ?? "—" }}
          </span>
        </div>
        <div v-if="cityImages.length" class="fp-wall">
          <img
            v-for="image in cityImages"
            :key="image"
            :src="image"
            alt=""
            loading="lazy"
          />
        </div>
        <div class="fp-group-title">地点 · {{ cityDetail.places.length }}</div>
        <FootprintPlaceRow
          v-for="place in cityDetail.places"
          :key="place.key"
          :place="place"
          :selected="place.key === selectedKey"
          @select="openPlace"
        />
        <div class="fp-group-title">日记 · {{ cityDetail.points.length }}</div>
        <FootprintDiaryRow
          v-for="point in cityDetail.points"
          :key="point.key"
          :point="point"
          :selected="point.key === selectedKey"
          @select="emit('select-diary', $event)"
          @open="emit('open-diary', $event)"
          @photo="emit('open-photo', $event)"
        />
      </template>

      <!-- 列表 -->
      <template v-else>
        <div v-if="!points.length" class="fp-panel__empty">
          <div class="fp-panel__empty-title">当前条件下没有足迹</div>
          <p class="fp-panel__empty-desc">
            换个时间范围或地区；也可以先写一篇带位置的日记。
          </p>
        </div>

        <template v-else-if="mode === 'place'">
          <div v-if="!places.length" class="fp-panel__empty">
            <div class="fp-panel__empty-title">当前条件下没有地点</div>
            <p class="fp-panel__empty-desc">
              换个筛选条件试试；常去地点默认指去过 3 次以上的地方。
            </p>
          </div>
          <template v-else>
            <div class="fp-group-title">地点 · {{ places.length }}</div>
            <FootprintPlaceRow
              v-for="place in places"
              :key="place.key"
              :place="place"
              :selected="place.key === selectedKey"
              @select="openPlace"
            />
          </template>
        </template>

        <template v-else-if="layout === 'timeline'">
          <div v-for="month in months" :key="month.key" class="fp-month">
            <div class="fp-month__head">
              {{ month.label }}
              <span>{{ month.items.length }} 篇</span>
            </div>
            <FootprintDiaryRow
              v-for="point in month.items"
              :key="point.key"
              :point="point"
              :selected="point.key === selectedKey"
              @select="emit('select-diary', $event)"
            />
          </div>
        </template>

        <template v-else>
          <div class="fp-group-title">日记 · {{ points.length }}</div>
          <FootprintDiaryRow
            v-for="point in points"
            :key="point.key"
            :point="point"
            :selected="point.key === selectedKey"
            @select="emit('select-diary', $event)"
            @open="emit('open-diary', $event)"
            @photo="emit('open-photo', $event)"
          />
        </template>
      </template>
    </div>
  </aside>
</template>

<style scoped lang="scss">
.fp-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  /* 高度由页面栅格给，不再压低限，避免小屏时撑出滚动 */
  min-height: 0;
  overflow: hidden;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius-lg);
  box-shadow: 0 2px 14px rgb(26 26 34 / 4%);
}

.fp-panel__head {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-bottom: 1px solid var(--lr-line);
}

.fp-panel__title {
  flex: 1;
  overflow: hidden;
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
  text-align: right;
}

.fp-panel__body {
  flex: 1;
  padding: 10px 10px 18px;
  overflow-y: auto;
}

.fp-panel__empty {
  display: grid;
  gap: 6px;
  justify-items: center;
  padding: 40px 16px;
  text-align: center;
}

.fp-panel__empty-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lr-ink);
}

.fp-panel__empty-desc {
  font-size: 12px;
  line-height: 1.7;
  color: var(--lr-ink-3);
}

.fp-group-title {
  padding: 8px 8px 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--lr-ink-3);
  letter-spacing: 0.02em;
}

.fp-month {
  margin-bottom: 8px;
}

.fp-month__head {
  display: flex;
  justify-content: space-between;
  padding: 10px 8px 6px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-2);
}

.fp-month__head span {
  font-weight: 400;
  color: var(--lr-ink-3);
}

.fp-archive__stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  padding: 12px 10px 4px;
}

.fp-archive__num {
  display: block;
  font-size: 16px;
  font-weight: 650;
  color: var(--lr-ink);
}

.fp-archive__label {
  font-size: 11px;
  color: var(--lr-ink-3);
}

.fp-archive__sub {
  display: flex;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  padding: 6px 10px 2px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.fp-wall {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 6px;
  padding: 10px;
}

.fp-wall img {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: var(--lr-radius-sm);
}
</style>

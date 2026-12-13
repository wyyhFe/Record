<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { getFootprintDetails } from "@/api/footprint";
import { resolveImage } from "@/utils/image";
import { markdownExcerpt } from "@/utils/markdown";
import LrPhotoViewer, {
  type PhotoViewerItem
} from "@/components/lr/LrPhotoViewer.vue";
import type { FootprintMapPoint } from "../useFootprint";

defineOptions({ name: "FootprintPhotoDialog" });

const props = defineProps<{
  points: FootprintMapPoint[];
  /** 相册标题（地点名），单个日记时为空 */
  placeLabel?: string;
}>();

const visible = defineModel<boolean>({ required: true });

const emit = defineEmits<{
  (event: "open-diary", key: string): void;
}>();

interface DiaryExtra {
  excerpt: string;
  images: string[];
}

const details = ref<Record<string, DiaryExtra>>({});
const activeIndex = ref(0);

/** 打开时按 id 拉正文摘要与全量图片；失败就退回点位上自带的图 */
async function loadDetails(): Promise<void> {
  if (!props.points.length) {
    details.value = {};
    return;
  }
  try {
    const res = await getFootprintDetails(props.points.map(point => point.key));
    const map: Record<string, DiaryExtra> = {};
    if (res.code === 0) {
      (res.data ?? []).forEach(item => {
        map[String(item.id)] = {
          excerpt: item.excerpt ?? "",
          images: item.images ?? []
        };
      });
    }
    details.value = map;
  } catch {
    details.value = {};
  }
}

watch(visible, open => {
  if (!open) {
    return;
  }
  activeIndex.value = 0;
  loadDetails();
});

/** 每张图都挂回它所属的日记，右侧信息随翻图切换 */
const items = computed<PhotoViewerItem[]>(() =>
  props.points.flatMap(point => {
    const paths = details.value[point.key]?.images ?? point.images ?? [];
    const list = paths.length ? paths : [point.coverImage].filter(Boolean);
    return list.map(path => ({
      key: point.key,
      src: resolveImage(path as string),
      title: point.title || "未命名日记",
      meta: [point.recordDate, point.locationName || point.city]
        .filter(Boolean)
        .join(" · ")
    }));
  })
);

const activeItem = computed(() => items.value[activeIndex.value] ?? null);
const currentPoint = computed(
  () =>
    props.points.find(point => point.key === activeItem.value?.key) ??
    props.points[0]
);
const currentExcerpt = computed(
  () => details.value[currentPoint.value?.key ?? ""]?.excerpt ?? ""
);
const viewerTitle = computed(
  () => props.placeLabel || currentPoint.value?.title || "日记相册"
);
const viewerSubtitle = computed(() =>
  props.points.length > 1 ? `同一地点 ${props.points.length} 篇` : ""
);

/** 多篇日记时，点侧栏条目跳到那篇的第一张图 */
function focusDiary(key: string): void {
  const index = items.value.findIndex(item => item.key === key);
  if (index >= 0) {
    activeIndex.value = index;
  }
}

function openDiary(): void {
  if (currentPoint.value) {
    emit("open-diary", currentPoint.value.key);
  }
}
</script>

<template>
  <LrPhotoViewer
    v-model="visible"
    v-model:index="activeIndex"
    :items="items"
    kicker="Footprint Album"
    :title="viewerTitle"
    :subtitle="viewerSubtitle"
  >
    <template #sidebar="{ item }">
      <div class="fp-pv">
        <div class="fp-pv__title">{{ item?.title || currentPoint?.title }}</div>
        <div class="fp-pv__meta">
          {{
            [
              currentPoint?.recordDate,
              currentPoint?.locationName || currentPoint?.city
            ]
              .filter(Boolean)
              .join(" · ")
          }}
        </div>
        <p class="fp-pv__excerpt">
          {{ markdownExcerpt(currentExcerpt, 180) || "正文还没写内容。" }}
        </p>

        <div v-if="points.length > 1" class="fp-pv__others">
          <div class="fp-pv__others-title">
            同一地点 · {{ points.length }} 篇
          </div>
          <button
            v-for="point in points"
            :key="point.key"
            type="button"
            class="fp-pv__other"
            :class="{ 'is-active': point.key === currentPoint?.key }"
            @click="focusDiary(point.key)"
          >
            <span class="fp-pv__other-title">{{
              point.title || "未命名日记"
            }}</span>
            <span class="fp-pv__other-meta">{{ point.recordDate }}</span>
          </button>
        </div>

        <div class="fp-pv__actions">
          <button type="button" class="fp-pv__action" @click="openDiary">
            查看日记详情
          </button>
        </div>
      </div>
    </template>
  </LrPhotoViewer>
</template>

<style scoped lang="scss">
/* 侧栏是暗色玻璃背景，这里按暗色排版 */
.fp-pv {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 12px;
}

.fp-pv__title {
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
  color: rgb(255 255 255 / 88%);
}

.fp-pv__meta {
  font-size: 11.5px;
  color: rgb(255 255 255 / 42%);
}

.fp-pv__excerpt {
  font-size: 12px;
  line-height: 1.85;
  color: rgb(255 255 255 / 58%);
}

.fp-pv__others {
  padding-top: 10px;
  border-top: 1px solid rgb(255 255 255 / 8%);
}

.fp-pv__others-title {
  margin-bottom: 6px;
  font-size: 11px;
  color: rgb(255 255 255 / 32%);
}

.fp-pv__other {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 6px 8px;
  font-size: 12px;
  color: rgb(255 255 255 / 55%);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: var(--lr-radius-sm);
}

.fp-pv__other:hover,
.fp-pv__other.is-active {
  color: #c7c2ff;
  background: rgb(79 70 229 / 16%);
}

.fp-pv__other-title {
  max-width: 72%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fp-pv__other-meta {
  font-size: 10.5px;
  color: rgb(255 255 255 / 30%);
}

.fp-pv__actions {
  margin-top: 6px;
}

.fp-pv__action {
  width: 100%;
  padding: 8px 10px;
  font-size: 12px;
  color: #d9d5ff;
  cursor: pointer;
  background: rgb(79 70 229 / 20%);
  border: 1px solid rgb(79 70 229 / 32%);
  border-radius: var(--lr-radius-sm);
}

.fp-pv__action:hover {
  color: #fff;
  background: rgb(79 70 229 / 30%);
}
</style>

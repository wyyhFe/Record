<script setup lang="ts">
import { computed } from "vue";
import { resolveImage } from "@/utils/image";
import type { FootprintMapPoint } from "../useFootprint";

defineOptions({ name: "FootprintDiaryRow" });

const props = defineProps<{
  point: FootprintMapPoint;
  selected?: boolean;
}>();

const emit = defineEmits<{
  (event: "select", key: string): void;
  (event: "open", key: string): void;
  (event: "photo", key: string): void;
}>();

const cover = computed(() =>
  props.point.coverImage ? resolveImage(props.point.coverImage) : ""
);
const initial = computed(() => (props.point.title || "日记").slice(0, 1));
const meta = computed(() =>
  [props.point.recordDate, props.point.locationName || props.point.city]
    .filter(Boolean)
    .join(" · ")
);
</script>

<template>
  <div
    class="fp-row"
    :class="{ 'fp-row--active': selected }"
    :data-key="point.key"
    @click="emit('select', point.key)"
  >
    <div class="fp-row__thumb" @click.stop="emit('photo', point.key)">
      <img v-if="cover" :src="cover" alt="" loading="lazy" />
      <span v-else class="fp-row__initial">{{ initial }}</span>
    </div>
    <div class="fp-row__body">
      <div class="fp-row__title">{{ point.title || "未命名日记" }}</div>
      <div class="fp-row__meta">{{ meta }}</div>
    </div>
    <span v-if="point.imageCount" class="fp-row__badge">
      {{ point.imageCount }} 图
    </span>
    <button
      type="button"
      class="fp-row__open"
      title="打开日记详情"
      @click.stop="emit('open', point.key)"
    >
      详情
    </button>
  </div>
</template>

<style scoped lang="scss">
.fp-row {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 9px 8px;
  cursor: pointer;
  border-radius: var(--lr-radius);
}

.fp-row:hover {
  background: var(--lr-surface-soft);
}

.fp-row--active {
  background: var(--lr-primary-soft);
}

.fp-row__thumb {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 38px;
  height: 38px;
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-primary);
  cursor: zoom-in;
  background: var(--lr-primary-soft);
  border-radius: var(--lr-radius-sm);
}

.fp-row__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.fp-row__body {
  flex: 1;
  min-width: 0;
}

.fp-row__title {
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fp-row__meta {
  margin-top: 3px;
  overflow: hidden;
  font-size: 11.5px;
  color: var(--lr-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fp-row__badge {
  flex: 0 0 auto;
  font-size: 11px;
  color: var(--lr-ink-3);
}

.fp-row__open {
  flex: 0 0 auto;
  padding: 2px 8px;
  font-size: 11px;
  color: var(--lr-primary);
  cursor: pointer;
  visibility: hidden;
  background: transparent;
  border: 1px solid transparent;
  border-radius: 999px;
}

.fp-row:hover .fp-row__open {
  visibility: visible;
  background: var(--lr-primary-soft);
}
</style>

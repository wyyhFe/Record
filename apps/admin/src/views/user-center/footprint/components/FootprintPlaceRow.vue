<script setup lang="ts">
import { computed } from "vue";
import { resolveImage } from "@/utils/image";
import type { FootprintPlace } from "../useFootprint";

defineOptions({ name: "FootprintPlaceRow" });

const props = defineProps<{
  place: FootprintPlace;
  selected?: boolean;
}>();

const emit = defineEmits<{
  (event: "select", key: string): void;
}>();

const cover = computed(() =>
  props.place.coverImage ? resolveImage(props.place.coverImage) : ""
);
const meta = computed(() =>
  [props.place.city, `${props.place.count} 篇`, props.place.lastDate]
    .filter(Boolean)
    .join(" · ")
);
</script>

<template>
  <div
    class="fp-place-row"
    :class="{ 'fp-place-row--active': selected }"
    :data-key="place.key"
    @click="emit('select', place.key)"
  >
    <div class="fp-place-row__thumb">
      <img v-if="cover" :src="cover" alt="" loading="lazy" />
      <span v-else>{{ place.name.slice(0, 1) }}</span>
      <em v-if="place.count > 1" class="fp-place-row__count">
        {{ place.count > 99 ? "99+" : place.count }}
      </em>
    </div>
    <div class="fp-place-row__body">
      <div class="fp-place-row__title">{{ place.name }}</div>
      <div class="fp-place-row__meta">{{ meta }}</div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.fp-place-row {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 9px 8px;
  cursor: pointer;
  border-radius: var(--lr-radius);
}

.fp-place-row:hover {
  background: var(--lr-surface-soft);
}

.fp-place-row--active {
  background: var(--lr-primary-soft);
}

.fp-place-row__thumb {
  position: relative;
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 40px;
  height: 40px;
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
  border-radius: 50%;
}

.fp-place-row__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.fp-place-row__count {
  position: absolute;
  top: -3px;
  right: -3px;
  min-width: 16px;
  height: 16px;
  padding: 0 3px;
  font-size: 10px;
  font-style: normal;
  line-height: 16px;
  color: #fff;
  text-align: center;
  background: var(--lr-primary);
  border-radius: 999px;
}

.fp-place-row__body {
  flex: 1;
  min-width: 0;
}

.fp-place-row__title {
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fp-place-row__meta {
  margin-top: 3px;
  overflow: hidden;
  font-size: 11.5px;
  color: var(--lr-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>

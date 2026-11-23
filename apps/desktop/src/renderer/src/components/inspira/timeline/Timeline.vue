<script lang="ts" setup>
import type { HTMLAttributes } from "vue";
import { ref, onMounted, nextTick, watch } from "vue";
import { Motion, useScroll, useTransform } from "motion-v";

interface Props {
  containerClass?: HTMLAttributes["class"];
  class?: HTMLAttributes["class"];
  items?: {
    id: string;
    label: string;
  }[];
  title?: string;
  description?: string;
}

const props = withDefaults(defineProps<Props>(), {
  items: () => [],
});

const timelineRef = ref<HTMLElement | null>(null);
const height = ref(0);

onMounted(async () => {
  await nextTick();
  if (timelineRef.value) {
    const rect = timelineRef.value.getBoundingClientRect();
    height.value = rect.height;
  }
});

const { scrollYProgress } = useScroll({
  target: timelineRef,
  offset: ["start 10%", "end 50%"],
});

const opacityTransform = useTransform(scrollYProgress, [0, 0.1], [0, 1]);
const heightTransform = useTransform(scrollYProgress, [0, 1], [0, 0]);

watch(height, (newHeight) => {
  heightTransform.set(newHeight);
});
</script>

<template>
  <div class="inspira-timeline w-full font-sans">
    <div
      ref="timelineRef"
      class="relative z-0 insp-tl-body"
    >
      <div
        v-for="(item, index) in props.items"
        :key="item.id + index"
        class="insp-tl-row"
      >
        <div class="insp-tl-sticky">
          <div class="insp-tl-dot-outer">
            <div class="insp-tl-dot-inner" />
          </div>
          <h3 class="insp-tl-label">
            {{ item.label }}
          </h3>
        </div>
        <slot :name="item.id" />
      </div>
      <div
        :style="{ height: `${height}px` }"
        class="insp-tl-line"
      >
        <Motion
          as="div"
          :style="{ height: heightTransform, opacity: opacityTransform }"
          class="insp-tl-progress"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
.insp-tl-body {
  padding: 0 0 8px 0;
  max-width: 100%;
}

.insp-tl-row {
  display: flex;
  justify-content: flex-start;
  padding-top: 20px;
  gap: 20px;
}

.insp-tl-sticky {
  position: sticky;
  top: 60px;
  z-index: 40;
  display: flex;
  flex-direction: column;
  align-items: center;
  align-self: flex-start;
  width: 160px;
  flex: none;
}

.insp-tl-dot-outer {
  position: absolute;
  left: 0;
  display: flex;
  width: 32px;
  height: 32px;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--color-surface);
}

.insp-tl-dot-inner {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  border: 1px solid var(--color-line-strong);
  background: var(--color-surface-hover);
}

.insp-tl-label {
  margin: 0;
  padding-left: 44px;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-ink-3);
  white-space: nowrap;
  line-height: 32px;
}

.insp-tl-line {
  position: absolute;
  top: 0;
  left: 15px;
  width: 2px;
  overflow: hidden;
  background: linear-gradient(to bottom, transparent 0%, var(--color-line-strong) 5%, var(--color-line-strong) 95%, transparent 100%);
}

.insp-tl-progress {
  position: absolute;
  inset-x: 0;
  top: 0;
  width: 2px;
  border-radius: 2px;
  background: linear-gradient(to top, transparent 0%, #6366f1 10%, #a855f7 50%, transparent 100%);
}
</style>
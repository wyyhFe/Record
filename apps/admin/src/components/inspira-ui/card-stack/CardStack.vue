<script setup lang="ts">
import type { UseScrollOptions } from "motion-v";
import type { HTMLAttributes } from "vue";
// 注册源默认用 @inspira-ui/plugins 的 cn，这里换成项目自带的零依赖实现
import { cn } from "@/utils/cn";
import { useScroll } from "motion-v";
import { computed, provide, ref } from "vue";
import { CardStackKey } from "./CardStackContext";

export interface Props {
  totalCards: number;
  scaleMultiplier?: number;
  scrollOptions?: UseScrollOptions;
  class?: HTMLAttributes["class"];
}

defineOptions({ inheritAttrs: false });

const props = withDefaults(defineProps<Props>(), {
  scaleMultiplier: 0.03
});

const targetRef = ref<HTMLElement | null>(null);
const scrollOptions = computed<UseScrollOptions>(() => ({
  offset: ["start", "end"],
  ...props.scrollOptions,
  target: targetRef
}));

const { scrollYProgress } = useScroll(scrollOptions);

provide(CardStackKey, {
  progress: scrollYProgress,
  scaleMultiplier: props.scaleMultiplier,
  totalCards: Math.max(props.totalCards, 1)
});
</script>

<template>
  <div ref="targetRef" v-bind="$attrs" :class="cn(props.class)">
    <slot />
  </div>
</template>

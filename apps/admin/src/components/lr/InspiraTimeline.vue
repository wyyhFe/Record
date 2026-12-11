<script lang="ts" setup>
/**
 * Timeline — 来自 Inspira UI（https://inspira-ui.com/docs/en/components/miscellaneous/timeline）。
 *
 * 搬入后的适配：
 * 1. 补上 Vue API 的显式 import（官方源码依赖 Nuxt 自动导入）；
 * 2. 标题/描述改为可选，不传就不渲染那块大留白；
 * 3. 条目间距可配（默认紧凑），官方 demo 的 pt-40 是落地页尺寸，列表里不合适。
 */
import {
  computed,
  nextTick,
  onMounted,
  ref,
  shallowRef,
  watch,
  type HTMLAttributes
} from "vue";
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
  /** Tailwind 间距类，控制每个条目的上边距 */
  spacing?: string;
}

const props = withDefaults(defineProps<Props>(), {
  items: () => [],
  spacing: "pt-2"
});

const timelineContainerRef = ref<HTMLElement | null>(null);
const timelineRef = ref<HTMLElement | null>(null);
const height = ref(0);

const hasHeader = computed(() => Boolean(props.title || props.description));

onMounted(async () => {
  await nextTick();
  if (timelineRef.value) {
    const rect = timelineRef.value.getBoundingClientRect();
    height.value = rect.height;
  }
});

const { scrollYProgress } = useScroll({
  target: timelineRef,
  offset: ["start 10%", "end 50%"]
});

const opacityTransform = useTransform(scrollYProgress, [0, 0.1], [0, 1]);
// 用 shallowRef 存 MotionValue：普通 ref 会把 MotionValue 当响应式对象展开，拿不到原实例
const heightTransform = shallowRef(
  useTransform(scrollYProgress, [0, 1], [0, 0])
);

watch(height, newHeight => {
  heightTransform.value = useTransform(scrollYProgress, [0, 1], [0, newHeight]);
});

// motion-v 的 MotionValue 内部类型与模板 style 的声明不完全兼容，这里收敛为 any 交给运行时
const heightStyle = computed<any>(() => heightTransform.value);
const opacityStyle = computed<any>(() => opacityTransform);
</script>

<template>
  <div
    ref="timelineContainerRef"
    :class="['w-full font-sans', props.containerClass]"
  >
    <div v-if="hasHeader" class="mx-auto max-w-7xl px-4 pt-8 pb-4">
      <h2 v-if="title" class="mb-2 text-lg font-semibold text-neutral-800">
        {{ title }}
      </h2>
      <p v-if="description" class="max-w-sm text-sm text-neutral-500">
        {{ description }}
      </p>
    </div>

    <div ref="timelineRef" class="relative z-0 mx-auto w-full">
      <div
        v-for="(item, index) in props.items"
        :key="item.id + index"
        :class="['flex justify-start md:gap-10', spacing]"
      >
        <div
          class="sticky top-24 z-40 flex max-w-xs flex-col items-center self-start md:w-full md:flex-row"
        >
          <div class="absolute left-3 flex-c size-10 rounded-full bg-white">
            <div
              class="size-4 rounded-full border border-neutral-300 bg-neutral-200"
            />
          </div>
          <h3
            class="hidden text-sm font-semibold text-neutral-400 md:block md:pl-16 lg:text-base"
          >
            {{ item.label }}
          </h3>
        </div>
        <div class="min-w-0 flex-1 pl-16 md:pl-0">
          <slot :name="item.id" />
        </div>
      </div>

      <div
        :style="{ height: `${height}px` }"
        class="absolute top-0 left-8 w-0.5 overflow-hidden bg-neutral-200 md:left-8"
      >
        <Motion
          as="div"
          :style="{ height: heightStyle, opacity: opacityStyle }"
          class="absolute inset-x-0 top-0 w-0.5 rounded-full bg-linear-to-t from-purple-500 via-blue-500 to-transparent"
        />
      </div>
    </div>
  </div>
</template>

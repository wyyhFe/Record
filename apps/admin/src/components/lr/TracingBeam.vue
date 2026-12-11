<script lang="ts" setup>
/**
 * TracingBeam — 来自 Inspira UI（https://inspira-ui.com/docs/en/components/miscellaneous/tracing-beam）。
 *
 * 搬入后只做了三处适配：
 * 1. `cn` 换成组件内的本地实现（项目未安装 @inspira-ui/plugins）；
 * 2. 根节点去掉 `mx-auto max-w-4xl`，避免把时间线限制在 896px；
 * 3. 轴线颜色变量对齐 Tailwind v4 的 `--color-emerald-*`。
 */
import { Motion } from "motion-v";
import { computed, onMounted, onUnmounted, ref, watch } from "vue";
import { useSpring } from "vue-use-spring";

defineProps({
  class: String
});

/** 只做拼接：组件只用来合并一个外部 class，不需要 tailwind-merge 的冲突消解 */
function cn(...inputs: Array<string | undefined | null | false>): string {
  return inputs.filter(Boolean).join(" ");
}

const tracingBeamRef = ref<HTMLDivElement>();
const tracingBeamContentRef = ref<HTMLDivElement>();

const scrollYProgress = ref(0);
const svgHeight = ref(0);
const scrollPercentage = ref(0);

/**
 * 官方实现按「根节点在视口中的位置」推光束，内容长达数千像素时渐变带会整段飘出视口。
 * 这里改成按「滚动进度 × 内容高度」定位渐变带，保证长列表任何位置都能看到光束。
 */
const progressOffset = computed(() => {
  const ratio = Math.min(Math.max(scrollPercentage.value, 0), 1);
  return ratio * svgHeight.value;
});

// 两端钳制在内容高度内：追加数据、svgHeight 变长时，渐变带不会越出轴线尾部形成直条
const computedY1 = computed(() => Math.max(progressOffset.value - 260, 0));

const computedY2 = computed(() =>
  Math.min(progressOffset.value + 260, svgHeight.value)
);

const spring = useSpring(
  { y1: computedY1.value, y2: computedY2.value },
  { tension: 80, friction: 26, precision: 0.01 }
);

watch(computedY1, newY1 => {
  spring.y1 = newY1;
});

watch(computedY2, newY2 => {
  spring.y2 = newY2;
});

function updateScrollYProgress() {
  if (tracingBeamRef.value) {
    const boundingRect = tracingBeamRef.value.getBoundingClientRect();
    const windowHeight = window.innerHeight;
    const elementHeight = boundingRect.height;

    scrollPercentage.value =
      (windowHeight - boundingRect.top) / (windowHeight + elementHeight);
    scrollYProgress.value = (boundingRect.y / windowHeight) * -1;
  }
}

onMounted(() => {
  window.addEventListener("scroll", updateScrollYProgress, { passive: true });
  window.addEventListener("resize", updateScrollYProgress);
  updateScrollYProgress();

  const resizeObserver = new ResizeObserver(() => {
    updateSVGHeight();
  });
  if (tracingBeamContentRef.value) {
    resizeObserver.observe(tracingBeamContentRef.value);
  }
  updateSVGHeight();
});

onUnmounted(() => {
  window.removeEventListener("scroll", updateScrollYProgress);
  window.removeEventListener("resize", updateScrollYProgress);
});

function updateSVGHeight() {
  if (!tracingBeamContentRef.value) return;
  svgHeight.value = tracingBeamContentRef.value.offsetHeight;
}
</script>

<template>
  <div ref="tracingBeamRef" :class="cn('relative size-full ', $props.class)">
    <div class="pointer-events-none absolute top-7.5 left-11.5 z-10">
      <div
        :style="{
          boxShadow:
            scrollYProgress > 0 ? 'none' : 'rgba(0, 0, 0, 0.24) 0px 3px 8px'
        }"
        class="ml-6.75 flex-c size-4 rounded-full border shadow-sm"
      >
        <Motion
          :animate="{
            backgroundColor:
              scrollYProgress > 0 ? 'white' : 'var(--color-emerald-500)',
            borderColor:
              scrollYProgress > 0 ? 'white' : 'var(--color-emerald-600)'
          }"
          class="size-2 rounded-full border border-neutral-300 bg-white"
        />
      </div>
      <svg
        :viewBox="`0 0 20 ${svgHeight}`"
        width="20"
        :height="svgHeight"
        class="ml-4 block"
        aria-hidden="true"
      >
        <path
          :d="`M 1 0V -36 l 18 24 V ${svgHeight * 0.8} l -18 24V ${svgHeight}`"
          fill="none"
          stroke="#9091A0"
          stroke-opacity="0.45"
          stroke-width="1.5"
        />
        <path
          :d="`M 1 0V -36 l 18 24 V ${svgHeight * 0.8} l -18 24V ${svgHeight}`"
          fill="none"
          stroke="url(#lr-tracing-gradient)"
          stroke-width="2"
          class="motion-reduce:hidden"
        />
        <defs>
          <linearGradient
            id="lr-tracing-gradient"
            gradientUnits="userSpaceOnUse"
            x1="0"
            x2="0"
            :y1="spring.y1"
            :y2="spring.y2"
          >
            <stop stop-color="#18CCFC" stop-opacity="0" />
            <stop stop-color="#18CCFC" />
            <stop offset="0.325" stop-color="#6344F5" />
            <stop offset="1" stop-color="#AE48FF" stop-opacity="0" />
          </linearGradient>
        </defs>
      </svg>
    </div>
    <div ref="tracingBeamContentRef">
      <slot />
    </div>
  </div>
</template>

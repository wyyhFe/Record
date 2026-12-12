<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, shallowRef, watch } from "vue";
import type { EChartsOption } from "echarts";
import echarts from "@/plugins/echarts";

defineOptions({ name: "LrChart" });

const props = withDefaults(
  defineProps<{
    /** echarts 配置项；主题色/配色由调用方读 token 后传入。 */
    option: EChartsOption;
    /** 容器高度（CSS 值）。 */
    height?: string;
    /** 主题变化（浅色/深色或品牌色）时用它触发重绘，避免图表配色滞留旧值。 */
    themeKey?: string;
  }>(),
  { height: "260px", themeKey: "" }
);

const el = ref<HTMLDivElement | null>(null);
const chart = shallowRef<echarts.ECharts | null>(null);
let ro: ResizeObserver | null = null;

function render() {
  if (!chart.value) return;
  // notMerge：主题切换时整份替换，清掉旧配色残留
  chart.value.setOption(props.option, true);
}

onMounted(() => {
  if (!el.value) return;
  chart.value = echarts.init(el.value);
  render();
  ro = new ResizeObserver(() => chart.value?.resize());
  ro.observe(el.value);
});

watch(
  () => [props.option, props.themeKey],
  () => render(),
  { deep: true }
);

onBeforeUnmount(() => {
  ro?.disconnect();
  chart.value?.dispose();
  chart.value = null;
});
</script>

<template>
  <div ref="el" class="lr-chart" :style="{ height }" />
</template>

<style scoped>
.lr-chart {
  width: 100%;
}
</style>

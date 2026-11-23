<script setup lang="ts">
/**
 * 骨架屏基础块：单个闪烁占位矩形。
 * 所有页面骨架由它组合而成，保证统一动画与配色。
 */
withDefaults(
  defineProps<{
    /** 尺寸/布局类：宽/高/圆角等（如 "h-16 flex-1", "w-1/3 h-4"） */
    cls?: string
  }>(),
  { cls: 'h-4 w-full rounded-small' }
)
</script>

<template>
  <span :class="['sk-block', cls]" aria-hidden="true" />
</template>

<style scoped>
.sk-block {
  display: block;
  background: linear-gradient(90deg, #eef0f5 25%, #f8f9fc 45%, #eef0f5 65%);
  background-size: 400% 100%;
  animation: sk-shimmer 1.4s ease-in-out infinite;
}

@keyframes sk-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: 0 0;
  }
}
</style>

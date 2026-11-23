<script setup lang="ts">
/** 色块图标容器：tone 映射到 --tint-* 变量。 */
const props = withDefaults(
  defineProps<{
    tone?: 'indigo' | 'green' | 'amber' | 'rose'
    size?: number
  }>(),
  { tone: 'indigo', size: 38 }
)

const style = { background: `var(--tint-${props.tone})`, width: `${props.size}px`, height: `${props.size}px`, fontSize: `${Math.round(props.size * 0.45)}px`, borderRadius: `${Math.round(props.size * 0.26)}px` }
</script>

<template>
  <span class="tint-box" :style="style"><slot /></span>
</template>

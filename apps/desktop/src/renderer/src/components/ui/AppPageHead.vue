<script setup lang="ts">
/** 页头：标题 + 副标题 + 右侧插槽（按钮区）。 */
withDefaults(
  defineProps<{
    title: string
    sub?: string
  }>(),
  { sub: '' }
)
</script>

<template>
  <div class="page-head">
    <div>
      <h1 class="page-title">{{ title }}</h1>
      <div v-if="sub" class="page-sub">{{ sub }}</div>
    </div>
    <div class="head-spacer" />
    <slot />
  </div>
</template>

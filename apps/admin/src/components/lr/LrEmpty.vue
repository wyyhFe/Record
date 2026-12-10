<script setup lang="ts">
defineOptions({ name: "LrEmpty" });

withDefaults(
  defineProps<{
    title?: string;
    description?: string;
  }>(),
  { title: "这里还没有内容", description: "" }
);
</script>

<template>
  <div class="lr-empty">
    <div class="lr-empty-icon">
      <slot name="icon">—</slot>
    </div>
    <div class="lr-empty-title">{{ title }}</div>
    <p v-if="description" class="lr-empty-desc">{{ description }}</p>
    <slot name="action" />
  </div>
</template>

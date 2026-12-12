<script setup lang="ts">
defineOptions({ name: "LrPage" });

withDefaults(
  defineProps<{
    /** 可选：不传则不渲染页内大标题（列表页顶栏面包屑已显示页名，避免重复）。 */
    title?: string;
    description?: string;
    accent?: string;
  }>(),
  { title: "", description: "", accent: "var(--lr-primary)" }
);
</script>

<template>
  <div class="lr-page">
    <div v-if="title || description || $slots.actions" class="lr-page-head">
      <div class="lr-page-head-main">
        <h1 v-if="title" class="lr-page-title">
          <span class="lr-accent" :style="{ '--lr-accent-color': accent }" />
          {{ title }}
        </h1>
        <p v-if="description" class="lr-page-desc">{{ description }}</p>
      </div>
      <div v-if="$slots.actions" class="lr-page-actions">
        <slot name="actions" />
      </div>
    </div>
    <slot />
  </div>
</template>

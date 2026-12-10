<script setup lang="ts">
defineOptions({ name: "LrPage" });

withDefaults(
  defineProps<{
    title: string;
    description?: string;
    accent?: string;
  }>(),
  { description: "", accent: "var(--lr-primary)" }
);
</script>

<template>
  <div class="lr-page">
    <div class="lr-page-head">
      <div class="lr-page-head-main">
        <h1 class="lr-page-title">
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

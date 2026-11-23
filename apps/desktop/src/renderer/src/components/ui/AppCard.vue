<script setup lang="ts">
/**
 * 卡片容器。variant="hero" 对应 .card--hero（渐变主卡）。
 */
withDefaults(
  defineProps<{
    variant?: 'default' | 'hero'
    padding?: 'sm' | 'md' | 'lg' | 'none'
  }>(),
  { variant: 'default', padding: 'md' }
)
</script>

<template>
  <div class="card" :class="[`card--${variant}`, `card-pad--${padding}`]">
    <slot />
  </div>
</template>

<style scoped>
.card--hero.card--hero {
  background: linear-gradient(135deg, var(--color-primary), #6d5df0);
  color: #fff;
}
.card-pad--sm {
  padding: 12px 16px;
}
.card-pad--lg {
  padding: 24px;
}
.card-pad--none {
  padding: 0;
}
</style>

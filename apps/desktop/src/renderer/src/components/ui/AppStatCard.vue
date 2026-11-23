<script setup lang="ts">
/** 统计卡片：label + 大数值 + 可选 delta。 */
withDefaults(
  defineProps<{
    label: string
    value: string | number
    delta?: string
    deltaColor?: string
    icon?: string
  }>(),
  { delta: '', deltaColor: 'var(--color-success)', icon: '' }
)
</script>

<template>
  <div class="card stat-card">
    <span class="stat-label">{{ label }}</span>
    <span v-if="icon" class="stat-icon" aria-hidden="true">{{ icon }}</span>
    <span class="stat-value">{{ value }}</span>
    <span v-if="delta" class="stat-delta" :style="{ color: deltaColor }">{{ delta }}</span>
  </div>
</template>

<style scoped>
.stat-icon {
  font-size: 20px;
}
</style>

<script setup lang="ts">
/** 空态占位。 */
withDefaults(
  defineProps<{
    text?: string
    icon?: string
  }>(),
  { text: '暂无数据', icon: '📭' }
)
</script>

<template>
  <div class="empty">
    <span class="empty-icon" aria-hidden="true">{{ icon }}</span>
    <span class="empty-text">{{ text }}</span>
    <slot />
  </div>
</template>

<style scoped>
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 32px 0;
}
.empty-icon {
  font-size: 32px;
  animation: empty-float 3s ease-in-out infinite;
}

@keyframes empty-float {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-5px); }
}
.empty-text {
  font-size: 13px;
  color: var(--color-ink-3);
}
</style>

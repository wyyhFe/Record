<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const pageTitle = computed(() =>
  typeof route.meta.title === 'string' ? route.meta.title : '建设中'
)
</script>

<template>
  <div class="wip-page">
    <p class="wip-emoji">🚧</p>
    <h1 class="wip-title">{{ pageTitle }}</h1>
    <p class="wip-desc">该页面在 H5 重构阶段 C 排期实现，当前为占位页。</p>
    <RouterLink class="wip-back" to="/">返回首页</RouterLink>
  </div>
</template>

<style scoped lang="scss">
.wip-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: var(--space-8);
  background: var(--color-bg);
  text-align: center;
}

.wip-emoji {
  margin: 0;
  font-size: 48px;
}

.wip-title {
  margin: var(--space-5) 0 0;
  font-size: var(--font-display);
  font-weight: var(--weight-semibold);
  color: var(--color-text-primary);
}

.wip-desc {
  margin: var(--space-4) 0 0;
  font-size: var(--font-caption);
  color: var(--color-text-secondary);
}

.wip-back {
  margin-top: var(--space-7);
  font-size: var(--font-body);
  color: var(--color-primary);
  text-decoration: none;
}
</style>

<script setup lang="ts">
// 兜底 404
</script>

<template>
  <div class="not-found-page">
    <p class="not-found-code">404</p>
    <p class="not-found-desc">页面不存在或已被移除</p>
    <RouterLink class="not-found-back" to="/">返回首页</RouterLink>
  </div>
</template>

<style scoped lang="scss">
.not-found-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: var(--color-bg);
  text-align: center;
}

.not-found-code {
  margin: 0;
  font-size: 56px;
  font-weight: var(--weight-bold);
  color: var(--color-primary);
}

.not-found-desc {
  margin: var(--space-4) 0 0;
  font-size: var(--font-caption);
  color: var(--color-text-secondary);
}

.not-found-back {
  margin-top: var(--space-7);
  font-size: var(--font-body);
  color: var(--color-primary);
  text-decoration: none;
}
</style>

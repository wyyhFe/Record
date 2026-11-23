<script setup lang="ts">
/**
 * 分组卡片（统一形态）：圆角 18 白卡 + 可选标题 + 行容器。
 * 各页面用 <GroupCard title="记录"><SettingRow …/></GroupCard> 组合。
 */
defineProps<{ title?: string; subtitle?: string }>()
</script>

<template>
  <section class="group">
    <div v-if="title" class="group-head">
      <div>
        <p class="group-title">{{ title }}</p>
        <p v-if="subtitle" class="group-subtitle">{{ subtitle }}</p>
      </div>
      <slot name="head-action" />
    </div>
    <slot />
  </section>
</template>

<style scoped>
.group {
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px 6px;
}

.group-title {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.3px;
  color: var(--color-ink-3);
}

.group-subtitle {
  margin-top: 2px;
  font-size: 11px;
  color: var(--color-ink-4);
}
</style>

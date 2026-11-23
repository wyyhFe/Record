<script setup lang="ts" generic="V extends string | number">
/**
 * 分段切换（统一形态）：胶囊底 + 白色滑块高亮选中。
 * 取代 FilterTabs 的 van-button 胶囊样式（设计稿是 indigo 分段）。
 */
type Option = { label: string; value: V }

defineProps<{ options: Option[]; modelValue: V }>()

const emit = defineEmits<{ 'update:modelValue': [value: V] }>()
</script>

<template>
  <div class="seg">
    <button
      v-for="option in options"
      :key="String(option.value)"
      type="button"
      class="seg-item pressable"
      :class="{ 'seg-item--on': option.value === modelValue }"
      @click="emit('update:modelValue', option.value)"
    >
      {{ option.label }}
    </button>
  </div>
</template>

<style scoped>
.seg {
  display: inline-flex;
  padding: 3px;
  background: var(--color-surface-hover);
  border-radius: 14px;
}

.seg-item {
  padding: 6px 16px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-3);
  background: none;
  border: none;
  border-radius: 11px;
  cursor: pointer;
  white-space: nowrap;
}

.seg-item--on {
  color: var(--color-primary);
  background: var(--color-surface);
  box-shadow: 0 2px 6px rgb(26 26 34 / 8%);
}
</style>

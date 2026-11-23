<script setup lang="ts">
import LineIcon from '@/components/ui/LineIcon.vue'

/**
 * 设置/列表分组行（统一形态）：彩色 icon 方块 + 标签 + 可选右侧值/徽标 + 箭头。
 * 用于「我的」分组菜单、提醒设置、账号与安全等。
 */
withDefaults(
  defineProps<{
    icon?: string
    /** tint-* 色板名（indigo/green/amber/rose/slate） */
    tone?: 'indigo' | 'green' | 'amber' | 'rose' | 'slate'
    label: string
    value?: string
    badge?: string | number
    chevron?: boolean
    border?: boolean
  }>(),
  { tone: 'indigo', chevron: true, border: true }
)

const emit = defineEmits<{ click: [] }>()
</script>

<template>
  <button
    type="button"
    class="group-row pressable w-full"
    :class="{ 'group-row--last': !border }"
    @click="emit('click')"
  >
    <span v-if="icon" class="tint-box" :class="`tint-box--${tone}`">
      <LineIcon :name="icon" :size="17" :stroke="1.8" />
    </span>
    <span class="min-w-0 flex-1 text-left">
      <span class="block truncate text-section font-semibold text-ink">{{ label }}</span>
      <span v-if="value" class="mt-0.5 block truncate text-meta text-ink-3">{{ value }}</span>
    </span>
    <span v-if="badge !== undefined && badge !== ''" class="badge">{{ badge }}</span>
    <span v-if="chevron" class="chev">›</span>
  </button>
</template>

<style scoped>
.group-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 16px;
  background: none;
  border: none;
  border-bottom: 1px solid var(--color-line);
  cursor: pointer;
}

.group-row--last {
  border-bottom: none;
}

.tint-box {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 10px;
}

.tint-box svg {
  stroke: currentColor;
}

.tint-box--indigo {
  color: var(--color-primary);
  background: var(--tint-indigo);
}

.tint-box--green {
  color: var(--color-success);
  background: var(--tint-green);
}

.tint-box--amber {
  color: var(--color-warning);
  background: var(--tint-amber);
}

.tint-box--rose {
  color: var(--color-danger);
  background: var(--tint-rose);
}

.tint-box--slate {
  color: var(--color-ink-2);
  background: var(--color-surface-hover);
}

.badge {
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: var(--color-danger);
  border-radius: 9px;
}

.chev {
  color: #c5c9d3;
  font-size: 17px;
}
</style>

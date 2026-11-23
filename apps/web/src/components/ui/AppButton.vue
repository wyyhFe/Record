<script setup lang="ts">
/**
 * 统一按钮。设计稿：50px 高、圆角 16、主色渐变 / 描边 / 危险。
 * 取代散落的原生 <button> 与 van-button 混用。
 */
withDefaults(
  defineProps<{
    /** main=主色渐变 primary / soft=浅色主色 / outline=白底描边 / danger=危险 / ghost=灰底 */
    variant?: 'main' | 'soft' | 'outline' | 'danger' | 'ghost'
    size?: 'large' | 'medium' | 'small'
    block?: boolean
    disabled?: boolean
    loading?: boolean
  }>(),
  { variant: 'main', size: 'large', block: false, disabled: false, loading: false }
)

const emit = defineEmits<{ click: [event: MouseEvent] }>()
</script>

<template>
  <button
    type="button"
    class="app-btn pressable"
    :class="[
      `app-btn--${variant}`,
      `app-btn--${size}`,
      { 'app-btn--block': block, 'app-btn--disabled': disabled || loading }
    ]"
    :disabled="disabled || loading"
    @click="emit('click', $event)"
  >
    <span v-if="loading" class="app-btn-spinner" />
    <slot />
  </button>
</template>

<style scoped>
.app-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  font-weight: 700;
  border: none;
  border-radius: 16px;
  cursor: pointer;
}

.app-btn--block {
  display: flex;
  width: 100%;
}

.app-btn--large {
  height: 50px;
  font-size: 15px;
}

.app-btn--medium {
  height: 42px;
  padding: 0 18px;
  font-size: 14px;
}

.app-btn--small {
  height: 34px;
  padding: 0 13px;
  font-size: 12px;
  border-radius: 12px;
}

.app-btn--main {
  color: #fff;
  background: var(--primary-gradient);
  box-shadow: 0 6px 16px rgb(79 70 229 / 30%);
}

.app-btn--soft {
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.app-btn--outline {
  color: var(--color-ink);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
}

.app-btn--danger {
  color: #fff;
  background: var(--color-danger);
  box-shadow: 0 6px 16px rgb(239 68 68 / 24%);
}

.app-btn--ghost {
  color: var(--color-ink-3);
  background: var(--color-surface-soft);
}

.app-btn--disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.app-btn-spinner {
  width: 15px;
  height: 15px;
  border: 2px solid rgb(255 255 255 / 35%);
  border-top-color: #fff;
  border-radius: 50%;
  animation: app-btn-spin 0.7s linear infinite;
}

@keyframes app-btn-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>

<script setup lang="ts">
/**
 * AI 确认卡通用外壳：标题 + 说明行 + 内容插槽 + 取消/确认按钮。
 * 由 AiBillConfirmCard / AiDiaryDraftCard 复用，不直接对外使用。
 */
withDefaults(
  defineProps<{
    title: string
    /** 标题左侧图标名（LineIcon） */
    icon?: string
    /** 顶部说明行（如"来自 AI 解析，请确认后保存"） */
    hint?: string
    confirmText?: string
    confirmDisabled?: boolean
    confirmLoading?: boolean
  }>(),
  {
    icon: 'spark',
    hint: '',
    confirmText: '确认保存',
    confirmDisabled: false,
    confirmLoading: false
  }
)

const emit = defineEmits<{
  (e: 'confirm'): void
  (e: 'cancel'): void
}>()
</script>

<template>
  <div class="ai-card">
    <div class="ai-card__head">
      <span class="ai-card__icon">
        <LineIcon :name="icon" :size="15" />
      </span>
      <span class="ai-card__title">{{ title }}</span>
    </div>
    <p v-if="hint" class="ai-card__hint">{{ hint }}</p>
    <div class="ai-card__body">
      <slot />
    </div>
    <div class="ai-card__foot">
      <button type="button" class="ai-card__btn ai-card__btn--ghost pressable" @click="emit('cancel')">
        取消
      </button>
      <button
        type="button"
        class="ai-card__btn ai-card__btn--main pressable"
        :disabled="confirmDisabled || confirmLoading"
        @click="emit('confirm')"
      >
        {{ confirmLoading ? '处理中…' : confirmText }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.ai-card {
  padding: 12px 14px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 16px;
}

.ai-card__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.ai-card__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  color: #fff;
  background: var(--primary-gradient);
  border-radius: 9px;
  flex-shrink: 0;
}

.ai-card__title {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-ink);
}

.ai-card__hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--color-ink-3);
}

.ai-card__body {
  margin-top: 10px;
}

.ai-card__foot {
  display: flex;
  gap: 10px;
  margin-top: 14px;
}

.ai-card__btn {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  height: 40px;
  font-size: 14px;
  font-weight: 700;
  border: none;
  border-radius: 12px;
}

.ai-card__btn--ghost {
  color: var(--color-ink-3);
  background: var(--color-surface-soft);
}

.ai-card__btn--main {
  color: #fff;
  background: var(--primary-gradient);
  box-shadow: 0 4px 12px rgb(79 70 229 / 24%);
}

.ai-card__btn--main:disabled {
  opacity: 0.55;
}
</style>

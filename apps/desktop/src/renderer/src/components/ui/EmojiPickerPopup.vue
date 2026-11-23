<script setup lang="ts">
import { ref, watch } from 'vue'

/** 表情选项 */
export interface EmojiOption {
  /** emoji 图标 */
  emoji: string
  /** 文案（如"晴"、"开心"） */
  label: string
}

const props = withDefaults(
  defineProps<{
    /** 弹窗显隐 */
    show: boolean
    /** 弹窗标题 */
    title: string
    /** 表情选项列表（可外接数据源或内置数组） */
    options: EmojiOption[]
    /** 当前选中值（存 emoji+label 组合或纯文案，由调用方决定） */
    modelValue?: string
    /** 每行列数 */
    columns?: number
  }>(),
  {
    modelValue: '',
    columns: 5
  }
)

const emit = defineEmits<{
  (e: 'update:show', value: boolean): void
  (e: 'update:modelValue', value: string): void
  (e: 'confirm', value: string): void
}>()

const selected = ref(props.modelValue)

watch(
  () => props.show,
  (visible) => {
    if (visible) {
      selected.value = props.modelValue
    }
  }
)

function onSelect(value: string): void {
  selected.value = selected.value === value ? '' : value
}

function onConfirm(): void {
  emit('update:modelValue', selected.value)
  emit('confirm', selected.value)
  emit('update:show', false)
}

function onCancel(): void {
  emit('update:show', false)
}

const gridStyle = { 'grid-template-columns': `repeat(${props.columns}, minmax(0, 1fr))` }
</script>

<template>
  <Teleport to="body">
    <div v-if="show" class="modal-mask" @click.self="onCancel">
      <div class="modal-card">
        <p class="mb-4 text-center text-headline font-semibold text-ink">{{ title }}</p>
        <div class="grid gap-2.5" :style="gridStyle">
          <button
            v-for="option in options"
            :key="option.emoji"
            type="button"
            class="emoji-cell"
            :class="{ 'emoji-cell--on': selected === option.emoji }"
            @click="onSelect(option.emoji)"
          >
            <span class="text-display leading-none">{{ option.emoji }}</span>
            <span class="text-caption" :class="selected === option.emoji ? 'font-semibold text-primary' : 'text-ink-3'">
              {{ option.label }}
            </span>
          </button>
        </div>
        <div class="mt-5 flex gap-3">
          <button type="button" class="btn btn-ghost flex-1" @click="onCancel">取消</button>
          <button type="button" class="btn btn-primary flex-1" @click="onConfirm">确定</button>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.modal-mask {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgb(20 20 30 / 45%);
}

.modal-card {
  width: 460px;
  padding: 24px;
  background: var(--color-surface);
  border-radius: 18px;
  box-shadow: 0 24px 60px rgb(20 20 30 / 25%);
}

.emoji-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 10px 4px;
  background: var(--color-surface-soft);
  border: 1px solid transparent;
  border-radius: 12px;
  cursor: pointer;
  transition:
    background 150ms,
    border-color 150ms;
}

.emoji-cell:hover {
  background: var(--color-primary-soft);
}

.emoji-cell--on {
  background: var(--color-primary-soft);
  border-color: var(--color-primary);
}
</style>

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
  <van-popup
    :show="show"
    position="bottom"
    round
    closeable
    @update:show="emit('update:show', $event)"
  >
    <div class="px-4 pb-6 pt-2">
      <p class="mb-3 text-center text-title font-medium text-ink">{{ title }}</p>
      <div class="grid gap-2" :style="gridStyle">
        <button
          v-for="option in options"
          :key="option.emoji"
          type="button"
          class="flex flex-col items-center gap-0.5 rounded-base py-2 transition"
          :class="selected === option.emoji ? 'bg-primary-soft ring-1 ring-primary' : 'bg-surface-soft'"
          @click="onSelect(option.emoji)"
        >
          <span class="text-display leading-none">{{ option.emoji }}</span>
          <span
            class="text-caption"
            :class="selected === option.emoji ? 'font-medium text-primary' : 'text-ink-2'"
          >
            {{ option.label }}
          </span>
        </button>
      </div>
      <div class="mt-4 flex gap-3">
        <van-button block round plain type="primary" @click="onCancel">取消</van-button>
        <van-button block round type="primary" @click="onConfirm">确定</van-button>
      </div>
    </div>
  </van-popup>
</template>

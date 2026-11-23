<script setup lang="ts" generic="V extends string | number">
type FilterOption = { label: string; value: V }

defineProps<{ options: FilterOption[]; modelValue: V | undefined }>()

const emit = defineEmits<{ 'update:modelValue': [value: V] }>()
</script>

<template>
  <div class="no-scrollbar flex gap-2 overflow-x-auto pb-1">
    <van-button
      v-for="option in options"
      :key="String(option.value)"
      class="shrink-0"
      size="small"
      round
      :plain="option.value !== modelValue"
      :type="option.value === modelValue ? 'primary' : 'default'"
      @click="emit('update:modelValue', option.value)"
    >
      {{ option.label }}
    </van-button>
  </div>
</template>

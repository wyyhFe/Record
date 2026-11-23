<script setup lang="ts">
withDefaults(
  defineProps<{
    title: string
    description?: string
    emoji?: string
    /** empty=空数据；error=加载失败（默认文案换为重试提示） */
    type?: 'empty' | 'error'
    actionText?: string
  }>(),
  { emoji: '📭', type: 'empty' }
)

const emit = defineEmits<{ action: [] }>()
</script>

<template>
  <div class="flex flex-col items-center justify-center px-6 py-14 text-center">
    <span class="text-hero leading-none">{{ emoji }}</span>
    <p class="mt-4 text-body font-medium text-ink">{{ title }}</p>
    <p v-if="description" class="mt-1 text-caption text-ink-3">{{ description }}</p>
    <van-button
      v-if="actionText || type === 'error'"
      class="mt-5"
      size="small"
      round
      plain
      type="primary"
      @click="emit('action')"
    >
      {{ actionText ?? '重新加载' }}
    </van-button>
  </div>
</template>

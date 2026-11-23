<script setup lang="ts">
import { toRef } from 'vue'

import EmptyState from '@/components/ui/EmptyState.vue'

const props = withDefaults(
  defineProps<{
    loading: boolean
    finished: boolean
    error?: boolean
    /** 下拉刷新中 */
    refreshing?: boolean
    /** 开启下拉刷新（默认开） */
    enableRefresh?: boolean
    /** 列表是否为空（为空时隐藏"没有更多了"） */
    empty?: boolean
    finishedText?: string
  }>(),
  {
    error: false,
    refreshing: false,
    enableRefresh: true,
    empty: false,
    finishedText: '没有更多了'
  }
)

const emit = defineEmits<{ load: []; refresh: [] }>()

// 空列表 + 非加载中：交由父层渲染 EmptyState（统一空态）
const showEmpty = toRef(() => props.empty && !props.loading)
</script>

<template>
  <van-pull-refresh
    :model-value="refreshing"
    :disabled="!enableRefresh"
    @update:model-value="emit('refresh')"
  >
    <van-list
      :loading="loading"
      :finished="finished"
      :error="error"
      error-text="加载失败，点击重试"
      :finished-text="empty ? '' : finishedText"
      @load="emit('load')"
    >
      <slot />
      <slot v-if="showEmpty" name="empty">
        <EmptyState title="还没有内容" />
      </slot>
    </van-list>
    <slot name="footer" />
  </van-pull-refresh>
</template>

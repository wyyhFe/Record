<script setup lang="ts">
import { useRoute } from 'vue-router'

/**
 * WIP 占位面板：路由已就位、页面待 C 阶段逐页落盘时替换掉本组件引用。
 * 设计稿后补期间保证全站可导航、可演示。
 */
const route = useRoute()
</script>

<template>
  <div class="page-shell--flat">
    <div class="card flex flex-col items-center gap-2 py-14 text-center">
      <span class="text-hero">🚧</span>
      <p class="text-body font-medium text-ink">「{{ route.meta.title ?? '这个功能' }}」正在迁移中</p>
      <p class="text-caption text-ink-3">C 阶段逐页开发中，敬请期待</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const pageTitle = computed(() =>
  typeof route.meta.title === 'string' ? route.meta.title : '建设中'
)
</script>

<template>
  <div class="flex min-h-screen flex-col items-center justify-center text-center">
    <p class="text-5xl">🚧</p>
    <h1 class="mt-5 text-display font-bold text-ink">{{ pageTitle }}</h1>
    <p class="mt-4 text-caption text-ink-3">该页面在 PC 阶段排期实现，当前为占位页。</p>
    <RouterLink class="mt-7" to="/">
      <el-button type="primary">返回首页</el-button>
    </RouterLink>
  </div>
</template>

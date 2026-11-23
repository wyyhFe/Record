<script setup lang="ts">
import { onMounted } from 'vue'

import GlobalLoadingBar from '@/components/ui/GlobalLoadingBar.vue'

// 桌面组件窗口（/widget）需要透明 body；主窗口正常不透明
onMounted(() => {
  if (window.location.pathname === '/widget') {
    document.body.classList.add('widget-mode')
  }
})
</script>

<template>
  <RouterView />
  <GlobalLoadingBar />
</template>

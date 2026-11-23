<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

import { loadingBar } from '@/utils/loading-bar'

/** 防闪烁：请求快于 150ms 不闪现（避免快速接口抖动） */
const DELAY_MS = 150

const visible = ref(false)
let timer: ReturnType<typeof setTimeout> | null = null

function sync(): void {
  if (loadingBar.pending > 0) {
    if (!timer) {
      timer = setTimeout(() => {
        visible.value = true
      }, DELAY_MS)
    }
  } else {
    if (timer) {
      clearTimeout(timer)
      timer = null
    }
    visible.value = false
  }
}

onMounted(() => {
  sync()
})

onBeforeUnmount(() => {
  if (timer) {
    clearTimeout(timer)
  }
})
</script>

<template>
  <div v-if="visible" class="fixed inset-x-0 top-0 z-[999] h-[3px] overflow-hidden">
    <div class="loadingbar-run h-full rounded-r-full" />
  </div>
</template>

<style scoped>
.loadingbar-run {
  width: 40%;
  background: var(--primary-gradient);
  animation: bar-slide 1s ease-in-out infinite;
}

@keyframes bar-slide {
  0% {
    margin-left: -40%;
  }
  100% {
    margin-left: 100%;
  }
}
</style>

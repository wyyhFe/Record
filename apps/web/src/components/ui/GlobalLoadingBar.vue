<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'

import { loadingBar } from '@/utils/loading-bar'

const DELAY = 150
const visible = ref(false)

watch(
  () => loadingBar.pending.value,
  (pending, previous) => {
    if (pending > 0 && previous === 0) {
      start()
    } else if (pending === 0 && previous > 0) {
      finish()
    }
  }
)

let timer: ReturnType<typeof setTimeout> | null = null

function start(): void {
  if (timer) {
    clearTimeout(timer)
    timer = null
  }
  timer = setTimeout(() => {
    visible.value = true
  }, DELAY)
}

function finish(): void {
  if (timer) {
    clearTimeout(timer)
    timer = null
  }
  visible.value = false
}

onBeforeUnmount(() => {
  if (timer) {
    clearTimeout(timer)
    timer = null
  }
})
</script>

<template>
  <Transition name="bar">
    <div v-if="visible" class="global-bar" aria-hidden="true">
      <span class="global-bar__inner" />
    </div>
  </Transition>
</template>

<style scoped>
.global-bar {
  position: fixed;
  top: 0;
  left: 50%;
  z-index: 9999;
  width: 100%;
  max-width: 580px;
  height: 3px;
  transform: translateX(-50%);
  pointer-events: none;
  overflow: hidden;
  background: transparent;
}

.global-bar__inner {
  display: block;
  width: 40%;
  height: 100%;
  background: var(--color-primary);
  border-radius: 9999px;
  animation: bar-slide 1.2s ease-in-out infinite;
}

@keyframes bar-slide {
  0% {
    margin-left: -40%;
  }
  60% {
    margin-left: 60%;
  }
  100% {
    margin-left: 100%;
  }
}

.bar-enter-active,
.bar-leave-active {
  transition: opacity 0.18s ease;
}

.bar-enter-from,
.bar-leave-to {
  opacity: 0;
}
</style>

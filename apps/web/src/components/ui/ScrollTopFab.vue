<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * 右下角「回到顶部」悬浮按钮（window 滚动容器）。
 * 滚动超过 showAfter 像素出现，点击平滑回到顶部；点击后自动隐藏（回到顶部前不再闪现）。
 * 用于日记页、大厅页等整页滚动的列表页。
 */
const props = withDefaults(
  defineProps<{
    /** 滚动多少像素后显示（默认 400，约一屏） */
    showAfter?: number
  }>(),
  { showAfter: 400 }
)

const visible = ref(false)
/** 点击后短时间内不再响应 scroll 显示，避免动画途中按钮闪现 */
let suppressUntil = 0

function onScroll(): void {
  visible.value = Date.now() >= suppressUntil && window.scrollY > props.showAfter
}

function backToTop(): void {
  suppressUntil = Date.now() + 700
  visible.value = false
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  onScroll()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
})
</script>

<template>
  <Transition name="scroll-fab">
    <button v-if="visible" type="button" class="scroll-fab" aria-label="回到顶部" @click="backToTop">
      <svg viewBox="0 0 24 24" fill="none" stroke-linecap="round" stroke-linejoin="round">
        <path d="M12 19V5" />
        <path d="M5 12l7-7 7 7" />
      </svg>
    </button>
  </Transition>
</template>

<style scoped>
.scroll-fab {
  position: fixed;
  right: 18px;
  bottom: calc(96px + env(safe-area-inset-bottom));
  z-index: 25;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  box-shadow: 0 6px 18px rgb(26 26 34 / 12%);
  cursor: pointer;
  transition: transform 160ms ease;
}

.scroll-fab:active {
  transform: scale(0.9);
}

.scroll-fab svg {
  width: 18px;
  height: 18px;
  stroke: var(--color-ink-2);
  stroke-width: 1.8;
}

/* 出入场：轻微上浮 + 缩放，与 AiFab 动效一致 */
.scroll-fab-enter-active,
.scroll-fab-leave-active {
  transition:
    opacity 200ms ease,
    transform 200ms ease;
}

.scroll-fab-enter-from,
.scroll-fab-leave-to {
  opacity: 0;
  transform: scale(0.6) translateY(12px);
}
</style>

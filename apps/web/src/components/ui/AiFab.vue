<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

/**
 * 右下角悬浮 AI 入口。
 * 仅在「首页」和「我的」两个 tabbar 页显示，其余页面一律隐藏。
 * 这两页都是 tabbar 页，悬浮球固定抬高到底部导航之上。
 */
const visible = computed(() => route.name === 'home' || route.name === 'profile')

function goAi(): void {
  void router.push('/ai')
}
</script>

<template>
  <Transition name="ai-fab">
    <button
      v-if="visible"
      type="button"
      class="ai-fab"
      aria-label="AI 助手"
      @click="goAi"
    >
      <!-- Lucide `bot-message-square`：机器人头 + 对话气泡尾巴，一眼读出「AI 聊天助手」 -->
      <svg viewBox="0 0 24 24" fill="none" stroke-linecap="round" stroke-linejoin="round">
        <path d="M12 6V2H8" />
        <path d="m8 18-4 4V8a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2Z" />
        <path d="M2 12h2" />
        <path d="M9 11v2" />
        <path d="M15 11v2" />
        <path d="M20 12h2" />
      </svg>
    </button>
  </Transition>
</template>

<style scoped>
.ai-fab {
  position: fixed;
  right: 18px;
  bottom: calc(96px + env(safe-area-inset-bottom));
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 54px;
  height: 54px;
  background: var(--primary-gradient);
  border: none;
  border-radius: 50%;
  box-shadow: 0 8px 22px rgb(79 70 229 / 42%);
  cursor: pointer;
  transition: transform 160ms ease;
}

.ai-fab:active {
  transform: scale(0.92);
}

.ai-fab svg {
  width: 26px;
  height: 26px;
  stroke: #fff;
  stroke-width: 2;
}

/* 出入场：轻微上浮 + 缩放，跟 App 整体柔和动效一致 */
.ai-fab-enter-active,
.ai-fab-leave-active {
  transition:
    opacity 200ms ease,
    transform 200ms ease;
}

.ai-fab-enter-from,
.ai-fab-leave-to {
  opacity: 0;
  transform: scale(0.6) translateY(12px);
}
</style>

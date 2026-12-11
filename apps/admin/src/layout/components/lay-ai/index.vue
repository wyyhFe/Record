<script setup lang="ts">
import { ref } from "vue";
import { Close } from "@element-plus/icons-vue";
import LrIcon from "@/components/lr/LrIcon.vue";
import AiChatPanel from "@/components/lr/AiChatPanel.vue";

defineOptions({ name: "LayAiAssistant" });

/**
 * 右下角常驻 AI 助手：一个悬浮球 + 可开合的对话面板。
 * 面板复用整页同一个 AiChatPanel，避免两套聊天逻辑。
 */
const open = ref(false);
</script>

<template>
  <div class="lay-ai">
    <Transition name="lay-ai-pop">
      <section v-if="open" class="lay-ai__panel">
        <header class="lay-ai__head">
          <div class="lay-ai__title">
            <LrIcon name="ep:magic-stick" :size="15" />
            AI 助手
          </div>
          <button
            type="button"
            class="lay-ai__close"
            aria-label="收起"
            @click="open = false"
          >
            <el-icon :size="14"><Close /></el-icon>
          </button>
        </header>
        <div class="lay-ai__body">
          <AiChatPanel compact />
        </div>
      </section>
    </Transition>

    <button
      type="button"
      class="lay-ai__fab"
      :class="{ 'is-open': open }"
      :aria-label="open ? '收起 AI 助手' : '打开 AI 助手'"
      @click="open = !open"
    >
      <el-icon v-if="open" :size="18"><Close /></el-icon>
      <LrIcon v-else name="ep:magic-stick" :size="20" />
    </button>
  </div>
</template>

<style scoped lang="scss">
.lay-ai {
  position: fixed;
  right: 22px;
  bottom: 22px;
  /* 在页面上层，但低于图片查看器（3000）与弹窗 */
  z-index: 1600;
}

.lay-ai__fab {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  color: #fff;
  cursor: pointer;
  background: linear-gradient(140deg, #4f46e5 0%, #7c6cf2 100%);
  border: 0;
  border-radius: 50%;
  box-shadow: 0 14px 30px -12px rgb(79 70 229 / 65%);
  transition:
    transform 160ms ease,
    box-shadow 160ms ease;
}

.lay-ai__fab:hover {
  box-shadow: 0 18px 34px -12px rgb(79 70 229 / 75%);
  transform: translateY(-2px);
}

.lay-ai__fab.is-open {
  background: var(--lr-surface);
  color: var(--lr-ink-2);
  border: 1px solid var(--lr-line);
  box-shadow: 0 10px 24px rgb(26 26 34 / 12%);
}

.lay-ai__panel {
  position: absolute;
  right: 0;
  bottom: 64px;
  display: flex;
  flex-direction: column;
  width: 384px;
  height: min(620px, calc(100vh - 140px));
  overflow: hidden;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: 18px;
  box-shadow: 0 24px 60px -20px rgb(26 26 34 / 35%);
}

.lay-ai__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border-bottom: 1px solid var(--lr-line);
}

.lay-ai__title {
  display: flex;
  gap: 8px;
  align-items: center;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lr-ink);
}

.lay-ai__close {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  color: var(--lr-ink-3);
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: 8px;
}

.lay-ai__close:hover {
  color: var(--lr-ink);
  background: var(--lr-surface-soft);
}

.lay-ai__body {
  display: flex;
  flex: 1;
  min-height: 0;
  padding: 12px 14px;
}

.lay-ai-pop-enter-active,
.lay-ai-pop-leave-active {
  transition:
    opacity 160ms ease,
    transform 160ms ease;
}

.lay-ai-pop-enter-from,
.lay-ai-pop-leave-to {
  opacity: 0;
  transform: translateY(8px) scale(0.98);
}

@media (width <= 900px) {
  .lay-ai {
    right: 14px;
    /* 移动端底部有一条 64px 的导航栏 */
    bottom: 82px;
  }

  .lay-ai__panel {
    width: calc(100vw - 28px);
    height: min(560px, calc(100vh - 180px));
  }
}
</style>

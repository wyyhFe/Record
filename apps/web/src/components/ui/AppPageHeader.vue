<script setup lang="ts">
import LineIcon from '@/components/ui/LineIcon.vue'

/**
 * 页面顶部标题栏（统一形态）：
 * 左标题 + 可选副标题，右侧动作区（默认插槽）。
 * 用于所有 tab 页（首页/日记/打卡/记账/我的）与二级页（可带返回）。
 */
defineProps<{
  title: string
  subtitle?: string
  back?: boolean
}>()

const emit = defineEmits<{ back: [] }>()
</script>

<template>
  <header class="mb-3 flex items-start justify-between">
    <div class="min-w-0">
      <div class="flex items-center gap-2.5">
        <button
          v-if="back"
          type="button"
          class="topbtn"
          aria-label="返回"
          @click="emit('back')"
        >
          <LineIcon name="back" :size="19" />
        </button>
        <h1 class="truncate text-display font-extrabold tracking-tight text-ink">{{ title }}</h1>
      </div>
      <p v-if="subtitle" class="mt-0.5 truncate text-caption text-ink-3">{{ subtitle }}</p>
    </div>
    <div class="flex shrink-0 items-center gap-2">
      <slot name="right" />
    </div>
  </header>
</template>


<style scoped>
.topbtn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  box-shadow: 0 2px 8px rgb(26 26 34 / 5%);
  cursor: pointer;
}

.topbtn svg {
  stroke: var(--color-ink-2);
}
</style>

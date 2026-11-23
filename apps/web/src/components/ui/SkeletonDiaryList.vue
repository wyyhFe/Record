<script setup lang="ts">
/**
 * 日记列表页骨架屏 —— 完全复刻 .timeline 布局：侧边时间线 + 卡片。
 * 只在主内容区出现（不占头部/搜索/Seg 分段栏）。
 * 自包含样式（复刻 diary/index.vue 的 .timeline/.tl-group/.tl-anchor/.dot/.d-card），
 * 因为骨架是独立组件，拿不到页面 scoped 样式。
 */
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'

const GROUPS = [
  { cards: 2 },
  { cards: 1 },
  { cards: 2 }
]
</script>

<template>
  <div class="sk-tl" aria-hidden="true">
    <span class="sk-line" />
    <section v-for="(g, i) in GROUPS" :key="i" class="sk-group">
      <div class="sk-anchor">
        <span class="sk-dot" />
        <SkeletonBlock cls="w-14" />
      </div>
      <div class="sk-cards">
        <article v-for="n in g.cards" :key="n" class="sk-card">
          <div class="flex items-center gap-2">
            <SkeletonBlock cls="h-5 w-2/3" />
            <SkeletonBlock cls="ml-auto h-5 w-12 rounded-full" />
          </div>
          <div class="mt-2.5 flex flex-col gap-1.5">
            <SkeletonBlock cls="h-3.5" />
            <SkeletonBlock cls="h-3.5 w-4/5" />
          </div>
          <div class="mt-2.5 flex gap-1.5">
            <SkeletonBlock cls="h-16 flex-1 rounded-medium" />
            <SkeletonBlock cls="h-16 flex-1 rounded-medium" />
            <SkeletonBlock cls="h-16 flex-1 rounded-medium" />
          </div>
          <div class="mt-3 flex items-center">
            <SkeletonBlock cls="h-3 w-16" />
            <SkeletonBlock cls="ml-auto h-3 w-12" />
          </div>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped>
.sk-tl {
  position: relative;
  padding-left: 26px;
}

.sk-line {
  position: absolute;
  top: 6px;
  bottom: 0;
  left: 8px;
  width: 2px;
  background: #e4e7ee;
}

.sk-group {
  padding-bottom: 22px;
}

.sk-anchor {
  position: relative;
  left: -26px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 10px;
}

.sk-dot {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  background: #e8eaf6;
  border: 5px solid #e8eaf6;
  border-radius: 50%;
}

.sk-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.sk-card {
  padding: 16px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 5%);
}
</style>

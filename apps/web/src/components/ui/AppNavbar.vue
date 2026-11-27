<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

withDefaults(defineProps<{ title: string; back?: boolean }>(), { back: true })

const router = useRouter()

/**
 * 滚动后给吸顶导航加分割线与投影：
 * navbar 背景与页面底色同为 --color-page，无边界时内容从下方滑过会
 * 与导航视觉上黏连（用户反馈“两个盒子重合”）。滚动超过阈值后补一条
 * hairline + 轻投影，把导航和内容分开；回到顶部则移除。
 */
const scrolled = ref(false)
const SCROLL_THRESHOLD = 8

function onScroll() {
  scrolled.value = (window.scrollY || document.documentElement.scrollTop) > SCROLL_THRESHOLD
}

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  onScroll()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
})

function onBack() {
  if (window.history.length > 1) {
    router.back()
  } else {
    void router.replace('/')
  }
}
</script>

<template>
  <div class="app-navbar" :class="{ 'app-navbar--scrolled': scrolled }">
    <van-nav-bar :title="title" :left-arrow="back" safe-area-inset-top @click-left="onBack">
      <template #right>
        <slot name="right" />
      </template>
    </van-nav-bar>
  </div>
</template>

<style scoped>
/*
 * 用 sticky 容器包裹 van-nav-bar（保留其原生外观与右侧插槽排版）：
 * - van-nav-bar **不再用 fixed + placeholder**：placeholder 占位块挂载时高度
 *   0→46px 会造成整页跳动（闪一下）、fixed 让导航条脱离文档流。
 *   改为外层容器 position: sticky 留在文档流实现吸顶，无需占位块 → 不闪。
 * - margin 负值抵消 .page-shell / .page-shell--flat 的 px-5 pt-4：
 *   横向 -1.25rem 让导航条满幅铺到屏幕边缘；纵向 -1rem 让它紧贴顶部不留灰边。
 * - 右侧 #right 插槽透传给 van-nav-bar，按钮（如「账单分析」）渲染在原生位置。
 * - --scrolled: 内容滑入导航下方时加 hairline + 投影，视觉分离（见 script 注释）。
 */
.app-navbar {
  position: sticky;
  top: 0;
  z-index: 10;
  margin: -1rem -1.25rem 0;
  transition: box-shadow 0.2s ease;
}

.app-navbar--scrolled {
  box-shadow:
    0 1px 0 var(--color-line),
    0 2px 12px rgb(31 32 41 / 8%);
}
</style>

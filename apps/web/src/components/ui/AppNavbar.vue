<script setup lang="ts">
import { useRouter } from 'vue-router'

withDefaults(defineProps<{ title: string; back?: boolean }>(), { back: true })

const router = useRouter()

function onBack() {
  if (window.history.length > 1) {
    router.back()
  } else {
    void router.replace('/')
  }
}
</script>

<template>
  <div class="app-navbar">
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
 */
.app-navbar {
  position: sticky;
  top: 0;
  z-index: 10;
  margin: -1rem -1.25rem 0;
}
</style>

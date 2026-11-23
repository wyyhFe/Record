<script setup lang="ts">
/**
 * 通用列表骨架屏 —— 复刻主流"卡片行"列表布局。
 * 每页通过 rows / variant 适配自己的卡片形态：
 * - variant="row"      一行：左图标块 + 两行文本 + 右侧值（记账/纪念日/账本/通知）
 * - variant="image"    带图卡片：头像行 + 标题 + 两行正文 + 三图（大厅/日记）
 *
 * 只出现在首屏加载 && 列表为空时（页面自行控制 v-if）。
 */
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'

withDefaults(
  defineProps<{
    /** 骨架卡片数量 */
    count?: number
    /** 卡片形态 */
    variant?: 'row' | 'image'
    /** 行卡片是否带左图标块 */
    icon?: boolean
    /** 是否显示底部值（金额/时间） */
    value?: boolean
  }>(),
  { count: 5, variant: 'row', icon: true, value: true }
)
</script>

<template>
  <div class="flex flex-col gap-3" aria-hidden="true">
    <article v-for="n in count" :key="n" class="sk-card">
      <!-- 行卡片：图标块 + 文本 + 值 -->
      <template v-if="variant === 'row'">
        <div class="flex items-center gap-3.5">
          <SkeletonBlock v-if="icon" class="h-11 w-11 flex-shrink-0 rounded-medium" />
          <div class="min-w-0 flex-1">
            <SkeletonBlock class="h-4 w-2/3" />
            <SkeletonBlock class="mt-2 h-3 w-1/2" />
          </div>
          <SkeletonBlock v-if="value" class="h-4 w-14 flex-shrink-0" />
        </div>
      </template>

      <!-- 带图卡片：头像行 + 标题 + 正文 + 三图 -->
      <template v-else>
        <div class="flex items-center gap-2.5">
          <SkeletonBlock class="h-9 w-9 flex-shrink-0 rounded-full" />
          <SkeletonBlock class="h-3.5 w-1/3" />
          <SkeletonBlock class="ml-auto h-3 w-8" />
        </div>
        <SkeletonBlock class="mt-3 h-4 w-3/4" />
        <SkeletonBlock class="mt-2 h-3.5" />
        <SkeletonBlock class="mt-1.5 h-3.5 w-4/5" />
        <div class="mt-3 flex gap-1.5">
          <SkeletonBlock class="h-20 flex-1 rounded-medium" />
          <SkeletonBlock class="h-20 flex-1 rounded-medium" />
          <SkeletonBlock class="h-20 flex-1 rounded-medium" />
        </div>
        <div class="mt-3 flex items-center">
          <SkeletonBlock class="h-3 w-16" />
          <SkeletonBlock class="ml-auto h-3 w-12" />
        </div>
      </template>
    </article>
  </div>
</template>

<style scoped>
.sk-card {
  padding: 16px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 5%);
}
</style>

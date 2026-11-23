<script setup lang="ts">
/** 卡片区块行：左侧标题 + 右侧插槽（操作链接/按钮）。 */
withDefaults(
  defineProps<{
    title: string
  }>(),
  { title: '' }
)
</script>

<template>
  <div class="section-row">
    <h3 class="text-headline font-bold text-ink">{{ title }}</h3>
    <slot />
  </div>
</template>

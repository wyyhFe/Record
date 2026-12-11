<script setup lang="ts">
// 注册源默认用 @inspira-ui/plugins 的 cn，这里换成项目自带的零依赖实现
import { cn } from "@/utils/cn";
defineProps({
  class: String
});
</script>

<template>
  <div
    :class="
      cn(
        `grid h-36 w-52 place-content-center rounded-lg bg-neutral-700 text-6xl text-neutral-50`,
        $props.class
      )
    "
  >
    <slot />
  </div>
</template>

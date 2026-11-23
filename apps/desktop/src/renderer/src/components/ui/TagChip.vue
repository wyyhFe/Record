<script setup lang="ts">
withDefaults(
  defineProps<{
    name: string
    icon?: string
    color?: string
    active?: boolean
  }>(),
  { active: false }
)
</script>

<template>
  <span class="chip" :class="{ 'chip--primary': active }">
    <span v-if="icon" class="mr-0.5">{{ icon }}</span>
    <span :style="color && !active ? { color } : undefined">{{ name }}</span>
  </span>
</template>

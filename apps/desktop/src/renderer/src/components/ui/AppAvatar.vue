<script setup lang="ts">
import { computed } from 'vue'

/** 头像：图片优先，无图取首字 + 主色底。 */
const props = withDefaults(
  defineProps<{
    name: string
    src?: string
    size?: number
    radius?: number
  }>(),
  { src: '', size: 40, radius: 10 }
)

const initial = computed(() => (props.name ? props.name.trim().charAt(0) || '?' : '?'))
const style = computed(() => ({
  width: `${props.size}px`,
  height: `${props.size}px`,
  borderRadius: `${props.radius}px`,
  fontSize: `${Math.round(props.size * 0.42)}px`
}))
</script>

<template>
  <img v-if="src" :src="src" :alt="name" class="avatar" :style="style" />
  <span v-else class="avatar avatar--fallback" :style="style">{{ initial }}</span>
</template>

<style scoped>
.avatar {
  object-fit: cover;
  flex: none;
}
.avatar--fallback {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, var(--color-primary), #6d5df0);
}
</style>

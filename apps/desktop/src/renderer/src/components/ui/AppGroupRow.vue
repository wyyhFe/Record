<script setup lang="ts">
import { useRouter } from 'vue-router'

/** 分组导航行：图标 + 标题 + 副标题 + 右侧 badge/箭头，整行可点击跳转。 */
const props = withDefaults(
  defineProps<{
    icon?: string
    title: string
    desc?: string
    badge?: string
    to?: string
    danger?: boolean
  }>(),
  { icon: '', desc: '', badge: '', to: '', danger: false }
)

const router = useRouter()

function onClick(): void {
  if (props.to) router.push(props.to)
}
</script>

<template>
  <button type="button" class="group-row" :class="{ 'group-row--danger': danger }" @click="onClick">
    <slot name="icon">
      <span v-if="icon" class="tint-box tint-box--sm" aria-hidden="true">{{ icon }}</span>
    </slot>
    <span class="group-main">
      <span class="group-title">{{ title }}</span>
      <span v-if="desc" class="group-desc">{{ desc }}</span>
    </span>
    <span v-if="badge" class="group-badge">{{ badge }}</span>
    <slot name="trailing" />
    <span class="group-arrow" aria-hidden="true">›</span>
  </button>
</template>

<style scoped>
.tint-box--sm {
  width: 34px;
  height: 34px;
  font-size: 15px;
  border-radius: 9px;
}
.group-row--danger .group-title {
  color: var(--color-danger);
}
</style>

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
  <van-nav-bar
    :title="title"
    :left-arrow="back"
    fixed
    placeholder
    safe-area-inset-top
    @click-left="onBack"
  >
    <template #right>
      <slot name="right" />
    </template>
  </van-nav-bar>
</template>

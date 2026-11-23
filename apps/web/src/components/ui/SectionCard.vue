<script setup lang="ts">
defineProps<{ title?: string; moreText?: string }>()

const emit = defineEmits<{ more: [] }>()
</script>

<template>
  <section class="card">
    <div v-if="title || moreText" class="section-row">
      <h3 class="section-title">{{ title }}</h3>
      <van-button
        v-if="moreText"
        size="mini"
        plain
        round
        type="primary"
        @click="emit('more')"
      >
        {{ moreText }} ›
      </van-button>
    </div>
    <slot />
  </section>
</template>

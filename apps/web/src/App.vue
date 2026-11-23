<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import AppTabbar from '@/components/ui/AppTabbar.vue'
import GlobalLoadingBar from '@/components/ui/GlobalLoadingBar.vue'

const route = useRoute()

/** 仅 tabBar 四页展示底部导航（路由 meta.tabbar 标记） */
const showTabbar = computed(() => route.meta.tabbar === true)
</script>

<template>
  <RouterView />
  <AppTabbar v-if="showTabbar" />
  <GlobalLoadingBar />
</template>

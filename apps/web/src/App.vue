<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import AiFab from '@/components/ui/AiFab.vue'
import AppTabbar from '@/components/ui/AppTabbar.vue'
import GlobalLoadingBar from '@/components/ui/GlobalLoadingBar.vue'
import LedgerEntrySheet from '@/components/ledger/LedgerEntrySheet.vue'
import { useLedgerSheet } from '@/composables/useLedgerSheet'

const route = useRoute()
const { show, entryId, notifySaved } = useLedgerSheet()

/** 仅 tabBar 四页展示底部导航（路由 meta.tabbar 标记） */
const showTabbar = computed(() => route.meta.tabbar === true)
</script>

<template>
  <RouterView />
  <AppTabbar v-if="showTabbar" />
  <AiFab />
  <GlobalLoadingBar />

  <!-- 全局「记一笔」底部弹窗（首页快捷入口 / tabbar 中间键 / 记账页 复用） -->
  <LedgerEntrySheet v-model:show="show" :entry-id="entryId" @saved="notifySaved()" />
</template>

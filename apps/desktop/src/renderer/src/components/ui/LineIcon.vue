<script setup lang="ts">
/**
 * PC 线形图标（LineIcon 的 PC 版）。
 * 设计稿 shell 用的都是线性 SVG（stroke 1.8），无填充。
 * name → viewBox path；未知图标渲染空。
 */
const props = defineProps<{ name: string }>()

const ICON_PATHS: Record<string, string> = {
  home: 'M3 10.5L12 3l9 7.5 M5 9.5V21h14V9.5 M9 21v-6h6v6',
  diary: 'M5 4h11a2 2 0 0 1 2 2v14H7a2 2 0 0 1-2-2z M5 4v14a2 2 0 0 0 2 2 M9 8h5',
  ledger: 'M3 4h18v17H3z M3 9h18 M7 14l2 2 4-4',
  checkin: 'M12 3l2.4 5.4L20 9l-4 4 .9 5.8L12 16.4 7.1 18.8 8 13 4 9l5.6-.6z',
  memorial: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z M12 7v5l3 2',
  discover: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z M2 12h20 M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z',
  me: 'M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8z M4 21c0-4 3.6-6 8-6s8 2 8 6',
  setting:
    'M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z M19 12a7 7 0 0 0-.1-1.2l2-1.6-2-3.4-2.4 1a7 7 0 0 0-2-1.2L14 3h-4l-.5 2.6a7 7 0 0 0-2 1.2l-2.4-1-2 3.4 2 1.6A7 7 0 0 0 5 12c0 .4 0 .8.1 1.2l-2 1.6 2 3.4 2.4-1a7 7 0 0 0 2 1.2L10 21h4l.5-2.6a7 7 0 0 0 2-1.2l2.4 1 2-3.4-2-1.6c.1-.4.1-.8.1-1.2z'
}

const paths = props.name in ICON_PATHS ? ICON_PATHS[props.name] : ''
</script>

<template>
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
    <path v-if="paths" :d="paths" />
  </svg>
</template>

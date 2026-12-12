<script setup lang="ts">
import { onMounted } from "vue";
import { useRouter } from "vue-router";

/**
 * 兼容桩：消息中心已并入左侧栏「通知」气泡，不再单独成页。
 * 动态菜单 109 仍指向本组件，保留文件避免存量库路由解析失败。
 */
defineOptions({ name: "MeNotifications" });

const router = useRouter();

onMounted(() => {
  router.replace("/me/home");
});
</script>

<template>
  <div />
</template>

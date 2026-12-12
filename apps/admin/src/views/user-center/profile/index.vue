<script setup lang="ts">
import { onMounted } from "vue";
import { useRouter } from "vue-router";

/**
 * 兼容桩：个人信息已并入左下快捷栏的头像入口（账号设置弹窗），不再单独成页。
 * 动态菜单 106 仍指向本组件，保留文件避免路由注册时组件解析失败。
 */
defineOptions({ name: "MeProfile" });

const router = useRouter();

onMounted(() => {
  router.replace("/me/home");
});
</script>

<template>
  <div />
</template>

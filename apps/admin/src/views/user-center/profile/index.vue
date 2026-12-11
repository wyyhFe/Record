<script setup lang="ts">
import { onMounted } from "vue";
import { useRouter } from "vue-router";

/**
 * 兼容桩：个人信息已并入顶部头像下拉（编辑资料 / 登录历史两个弹窗），不再单独成页。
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

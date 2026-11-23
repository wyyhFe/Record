<script setup lang="ts">
/** 认证页顶部可拖动窗口区域（透明，覆盖标题栏高度，右侧为系统窗口按钮留白）。 */
</script>

<template>
  <div class="drag-bar" aria-hidden="true">
    <span class="drag-title">Life Record</span>
  </div>
</template>

<style scoped>
.drag-bar {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  height: 44px;
  padding-left: 16px;
  padding-right: 150px; /* 系统窗口按钮留白 */
  background: #ffffff;
  border-bottom: 1px solid rgb(0 0 0 / 6%);
  -webkit-app-region: drag;
  user-select: none;
}

.drag-title {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.2px;
  color: rgb(26 26 34 / 45%);
}
</style>
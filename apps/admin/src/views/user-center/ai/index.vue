<script setup lang="ts">
import AiChatPanel from "@/components/lr/AiChatPanel.vue";

defineOptions({ name: "MeAi" });
</script>

<template>
  <div class="uc-page ai-page">
    <div class="uc-page-head">
      <p class="uc-subtitle">问点什么，或者让它帮你看看这段时间的记录。</p>
    </div>
    <AiChatPanel />
  </div>
</template>

<style scoped lang="scss">
.ai-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}
</style>

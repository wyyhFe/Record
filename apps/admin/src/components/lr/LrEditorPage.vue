<script setup lang="ts">
/**
 * 编辑页外壳：管理台与 C 端共用的「返回 + 标题 + 右侧操作 + 内容」结构。
 *
 * 抽出来的原因：日记 / 打卡 / 记账 / 纪念日四个编写页长得一模一样，
 * 差别只在标题和右侧操作按钮，没必要各写一遍页头与留白。
 * C 端进入编辑页时会隐藏右上角账号胶囊，所以两套壳层这里用同一份留白。
 */
import { ArrowLeft } from "@element-plus/icons-vue";

defineOptions({ name: "LrEditorPage" });

withDefaults(
  defineProps<{
    title: string;
    loading?: boolean;
  }>(),
  { loading: false }
);

defineEmits<{ (e: "back"): void }>();
</script>

<template>
  <div v-loading="loading" class="lr-editor-page">
    <header class="lr-editor-head">
      <div class="lr-editor-head-main">
        <el-button link :icon="ArrowLeft" @click="$emit('back')">
          返回
        </el-button>
        <h1 class="lr-editor-title">{{ title }}</h1>
      </div>
      <div v-if="$slots.actions" class="lr-editor-actions">
        <slot name="actions" />
      </div>
    </header>

    <slot />
  </div>
</template>

<style scoped lang="scss">
.lr-editor-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  height: 100%;
  min-height: 0;
  padding: 24px 28px 48px;
}

.lr-editor-head {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
}

.lr-editor-head-main {
  display: flex;
  gap: 10px;
  align-items: baseline;
  min-width: 0;
}

.lr-editor-title {
  margin: 0;
  font-size: 20px;
  font-weight: 650;
  letter-spacing: -0.01em;
  color: var(--lr-ink);
}

.lr-editor-actions {
  display: flex;
  gap: 10px;
  align-items: center;
}
</style>

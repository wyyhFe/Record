<script setup lang="ts">
/**
 * 编辑页外壳：管理台与 C 端共用的「返回 + 标题 + 右侧操作 + 内容」结构。
 *
 * 抽出来的原因：日记 / 打卡 / 记账 / 纪念日四个编写页长得一模一样，
 * 差别只在标题和右侧操作按钮，没必要各写一遍页头与留白。
 * 两套壳层的页头留白不一样（C 端右上角有固定账号胶囊），由 `userLayout` 控制。
 */
import { ArrowLeft } from "@element-plus/icons-vue";

defineOptions({ name: "LrEditorPage" });

withDefaults(
  defineProps<{
    title: string;
    /** C 端壳层：给右上角悬浮的账号胶囊留出高度 */
    userLayout?: boolean;
    loading?: boolean;
  }>(),
  { userLayout: false, loading: false }
);

defineEmits<{ (e: "back"): void }>();
</script>

<template>
  <div
    v-loading="loading"
    class="lr-editor-page"
    :class="{ 'is-user-layout': userLayout }"
  >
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

/* C 端壳层：给右上角固定的账号胶囊让出高度 */
.lr-editor-page.is-user-layout {
  padding: 76px 24px 48px;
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

<script setup lang="ts">
/**
 * LrTable — 管理台统一表格块。
 *
 * 只负责「表格 + 可选工具条 + 可选分页」这三段结构，列定义仍然写在页面里：
 * 常用能力（loading 遮罩、空态、圆角与表头配色）由组件和 `.lr-table-wrap` 全局样式兜住，
 * 页面不用再写 `v-loading` 和 `<template #empty>`。
 *
 * API 尽量贴近 el-table：其余属性（row-key / border / height / default-expand-all 等）
 * 通过 $attrs 原样透传给内部 el-table。
 */
import LrEmpty from "./LrEmpty.vue";

defineOptions({ name: "LrTable", inheritAttrs: false });

withDefaults(
  defineProps<{
    /** 表格数据，等价于 el-table 的 data */
    data: Record<string, any>[];
    /** 是否显示加载遮罩 */
    loading?: boolean;
    /** 空态标题 */
    emptyTitle?: string;
    /** 空态说明 */
    emptyDescription?: string;
  }>(),
  {
    loading: false,
    emptyTitle: "暂无数据",
    emptyDescription: ""
  }
);
</script>

<template>
  <div class="lr-table">
    <div v-if="$slots.toolbar" class="lr-toolbar">
      <slot name="toolbar" />
    </div>

    <div v-loading="loading" class="lr-table-wrap">
      <el-table v-bind="$attrs" :data="data">
        <template #empty>
          <slot name="empty">
            <LrEmpty :title="emptyTitle" :description="emptyDescription" />
          </slot>
        </template>

        <!-- 列定义：与 el-table 一样写在默认插槽里 -->
        <slot />
      </el-table>
    </div>

    <div v-if="$slots.pagination" class="lr-table-foot">
      <slot name="pagination" />
    </div>
  </div>
</template>

<style scoped lang="scss">
/* 分页条与工具条上下对称，避免不同页面各自写一段内联样式 */
.lr-table-foot {
  display: flex;
  justify-content: flex-end;
  padding: 12px 14px;
}
</style>

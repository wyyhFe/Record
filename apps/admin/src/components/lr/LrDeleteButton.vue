<script setup lang="ts">
import { ref } from "vue";

/**
 * 列表删除统一交互：按钮上方气泡确认，不再用遮罩弹窗打断页面。
 * 文案统一在组件内，避免各页面写法漂移；后果说明由调用方通过 title 传入。
 *
 * 用 popover 而不是 popconfirm：popconfirm 固定写入四个方向的 fallback，
 * 表格右侧固定列贴着裁剪边界，会判定「上方」横向越界并翻到左边。
 */
defineOptions({ name: "LrDeleteButton", inheritAttrs: false });

withDefaults(
  defineProps<{
    /** 气泡里的后果说明 */
    title: string;
    label?: string;
  }>(),
  { label: "删除" }
);

const emit = defineEmits<{ confirm: [] }>();

const popoverRef = ref<{ hide: () => void }>();

function close() {
  popoverRef.value?.hide();
}

function onConfirm() {
  close();
  emit("confirm");
}
</script>

<template>
  <el-popover
    ref="popoverRef"
    placement="top"
    :width="280"
    trigger="click"
    :hide-after="0"
    :persistent="false"
    transition="none"
    popper-class="lr-delete-pop"
  >
    <template #reference>
      <!-- $attrs 落到按钮上：调用方的 @click.stop 等修饰仍然生效 -->
      <el-button v-bind="$attrs" link type="danger">{{ label }}</el-button>
    </template>
    <div class="lr-delete-pop__body">
      <p class="lr-delete-pop__title">{{ title }}</p>
      <div class="lr-delete-pop__actions">
        <el-button size="small" @click="close">算了，我再想想</el-button>
        <el-button size="small" type="primary" @click="onConfirm">
          我考虑清楚了！
        </el-button>
      </div>
    </div>
  </el-popover>
</template>

<style scoped lang="scss">
.lr-delete-pop__title {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--lr-ink);
}

.lr-delete-pop__actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 12px;
}
</style>

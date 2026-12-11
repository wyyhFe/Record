<script setup lang="ts" generic="T extends object">
/**
 * LrTimeline — 管理台 / C 端共用的时间线列表。
 *
 * 轴线与滚动进度用的是 Inspira UI 的 Timeline（`components/lr/InspiraTimeline.vue`）；
 * 本组件把业务数据拍平成「一条数据一项」，负责月份分隔、日期标签、条目插槽与空态。
 */
import { computed } from "vue";
import LrEmpty from "./LrEmpty.vue";
import InspiraTimeline from "./InspiraTimeline.vue";

defineOptions({ name: "LrTimeline" });

const props = withDefaults(
  defineProps<{
    items: T[];
    /** 取条目日期（YYYY-MM-DD...）；返回空则该条目归入「未标注日期」 */
    dateOf?: (item: T) => string | null | undefined;
    loading?: boolean;
    emptyTitle?: string;
    emptyDescription?: string;
    /** 条目圆点颜色（保留参数，供页面沿用旧调用） */
    accent?: string;
  }>(),
  {
    dateOf: undefined,
    loading: false,
    emptyTitle: "暂无数据",
    emptyDescription: "",
    accent: "var(--lr-primary)"
  }
);

defineSlots<{
  item: (props: { item: T }) => any;
  footer?: () => any;
}>();

function dateOfItem(item: T): string {
  return props.dateOf?.(item) ?? "";
}

function keyOf(item: T, index: number): string {
  const id = (item as Record<string, any>).id;
  return String(id ?? index);
}

function dayOf(item: T): string {
  const date = dateOfItem(item);
  return date ? date.slice(5, 10) : "—";
}

function monthOf(item: T): string {
  const date = dateOfItem(item);
  return date ? `${date.slice(0, 4)} 年 ${Number(date.slice(5, 7))} 月` : "";
}

/** 该条目是否是所在月份的第一条，用于渲染月份分隔 */
function isMonthStart(index: number): boolean {
  if (index === 0) return true;
  return monthOf(props.items[index]) !== monthOf(props.items[index - 1]);
}

/** 拍平成「一条数据一项」，槽名只用 id（不能带空格，否则模板解析失败） */
const entries = computed(() =>
  props.items.map((item, index) => ({
    id: keyOf(item, index),
    item,
    month: monthOf(item),
    monthStart: isMonthStart(index)
  }))
);

const timelineItems = computed(() =>
  entries.value.map(entry => ({ id: entry.id, label: dayOf(entry.item) }))
);
</script>

<template>
  <div
    v-loading="loading"
    class="lr-timeline"
    :style="{ '--tl-accent': accent }"
  >
    <LrEmpty
      v-if="items.length === 0"
      :title="emptyTitle"
      :description="emptyDescription"
    />

    <template v-else>
      <InspiraTimeline :items="timelineItems" spacing="pt-1">
        <template v-for="entry in entries" :key="entry.id" #[entry.id]>
          <div v-if="entry.monthStart" class="lr-timeline-month">
            {{ entry.month }}
          </div>
          <div class="lr-timeline-row">
            <slot name="item" :item="entry.item" />
          </div>
        </template>
      </InspiraTimeline>
    </template>

    <div v-if="$slots.footer" class="lr-timeline-foot">
      <slot name="footer" />
    </div>
  </div>
</template>

<style scoped lang="scss">
.lr-timeline {
  position: relative;
}

/* 月份分隔：与卡片左边缘对齐 */
.lr-timeline-month {
  padding: 10px 0 2px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-3);
}

.lr-timeline-row {
  min-width: 0;
  padding-bottom: 12px;
}

.lr-timeline-foot {
  display: flex;
  justify-content: flex-end;
  padding: 12px 0 8px;
}

/* 条目统一底板：页面不用各自再包一层卡片 */
.lr-timeline-row :deep(.tl-card) {
  padding: 12px 14px;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: 14px;
  transition:
    border-color 160ms ease,
    box-shadow 160ms ease;
}

.lr-timeline-row :deep(.tl-card:hover) {
  box-shadow: 0 10px 24px -20px rgb(26 26 34 / 45%);
}

.lr-timeline-row :deep(.tl-card.is-clickable) {
  cursor: pointer;
}

.lr-timeline-row :deep(.tl-head) {
  display: flex;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
}

.lr-timeline-row :deep(.tl-title) {
  overflow: hidden;
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.lr-timeline-row :deep(.tl-excerpt) {
  display: -webkit-box;
  margin-top: 6px;
  overflow: hidden;
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--lr-ink-2);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.lr-timeline-row :deep(.tl-meta) {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  margin-top: 8px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.lr-timeline-row :deep(.tl-actions) {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: flex-end;
  margin-top: 6px;
}
</style>

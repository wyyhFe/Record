<script setup lang="ts" generic="T extends object">
/**
 * LrTimeline — 管理台 / C 端共用的时间线列表（轻量自绘实现）。
 *
 * 结构：左侧日期 + 一条细轴 + 条目卡片。不再依赖滚动驱动的外部时间线组件，
 * 轴线为整段渐变（顶部淡出、底部为主色），分页追加数据时不会丢失。
 */
import { computed } from "vue";
import LrEmpty from "./LrEmpty.vue";

defineOptions({ name: "LrTimeline" });

const props = withDefaults(
  defineProps<{
    items: T[];
    /** 取条目日期（YYYY-MM-DD...）；返回空则该条目归入「未标注日期」 */
    dateOf?: (item: T) => string | null | undefined;
    loading?: boolean;
    emptyTitle?: string;
    emptyDescription?: string;
    /** 条目圆点颜色 */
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
  return date ? date.slice(5, 10) : "";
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

const entries = computed(() =>
  props.items.map((item, index) => ({
    id: keyOf(item, index),
    item,
    day: dayOf(item),
    month: monthOf(item),
    monthStart: isMonthStart(index)
  }))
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

    <div v-else class="lr-timeline-list">
      <template v-for="entry in entries" :key="entry.id">
        <div v-if="entry.monthStart && entry.month" class="lr-timeline-month">
          <span>{{ entry.month }}</span>
        </div>
        <div class="lr-timeline-row">
          <span v-if="entry.day" class="lr-timeline-day">{{ entry.day }}</span>
          <span class="lr-timeline-dot" />
          <div class="lr-timeline-body">
            <slot name="item" :item="entry.item" />
          </div>
        </div>
      </template>
    </div>

    <div v-if="$slots.footer" class="lr-timeline-foot">
      <slot name="footer" />
    </div>
  </div>
</template>

<style scoped lang="scss">
.lr-timeline {
  position: relative;
}

.lr-timeline-list {
  position: relative;
  padding-left: 84px;
}

/* 细轴：整段渐变（底为主色、顶部淡出），不依赖滚动/高度测量，分页追加不会丢 */
.lr-timeline-list::before {
  position: absolute;
  top: 6px;
  bottom: 6px;
  left: 55px;
  width: 2px;
  content: "";
  background: linear-gradient(
    to top,
    var(--tl-accent),
    color-mix(in srgb, var(--tl-accent) 16%, transparent) 72%,
    transparent
  );
  border-radius: 2px;
  opacity: 0.7;
}

.lr-timeline-month {
  position: relative;
  height: 26px;
  margin: 6px 0 4px;
}

.lr-timeline-month span {
  position: absolute;
  top: 1px;
  left: 40px;
  padding: 2px 9px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--lr-ink-3);
  white-space: nowrap;
  background: var(--lr-surface-soft);
  border: 1px solid var(--lr-line);
  border-radius: 999px;
}

.lr-timeline-row {
  position: relative;
  padding-bottom: 10px;
}

.lr-timeline-day {
  position: absolute;
  top: 13px;
  left: -84px;
  width: 42px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.lr-timeline-dot {
  position: absolute;
  top: 16px;
  left: 50px;
  width: 12px;
  height: 12px;
  background: var(--tl-accent);
  border-radius: 50%;
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--tl-accent) 16%, transparent);
}

.lr-timeline-body {
  min-width: 0;
}

.lr-timeline-foot {
  display: flex;
  justify-content: flex-end;
  padding: 12px 0 8px 84px;
}

/* 条目统一底板：页面不用各自再包一层卡片 */
.lr-timeline-row :deep(.tl-card) {
  padding: 12px 14px;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: 14px;
  transition:
    border-color 160ms ease,
    box-shadow 160ms ease,
    background 160ms ease;
}

.lr-timeline-row :deep(.tl-card:hover) {
  background: var(--lr-surface);
  border-color: var(--lr-line-strong);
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

@media (width <= 900px) {
  .lr-timeline-list {
    padding-left: 64px;
  }

  .lr-timeline-list::before {
    left: 41px;
  }

  .lr-timeline-day {
    left: -64px;
    width: 34px;
  }

  .lr-timeline-dot {
    left: 36px;
  }

  .lr-timeline-month span {
    left: 26px;
  }

  .lr-timeline-foot {
    padding-left: 64px;
  }
}
</style>

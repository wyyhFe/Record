<script setup lang="ts" generic="T extends object">
/**
 * LrTimeline — 管理台 / C 端共用的时间线列表。
 *
 * 光束用的是 Inspira UI 官方的 TracingBeam（`components/lr/TracingBeam.vue`）：
 * 轴线随页面滚动推进、顶部圆点随之点亮。本组件只负责「月份分组 + 日期格子 + 条目插槽 + 空态」。
 * 数据顺序沿用调用方（后端已按时间倒序），组件不重排。
 */
import { computed } from "vue";
import LrEmpty from "./LrEmpty.vue";
import TracingBeam from "./TracingBeam.vue";

defineOptions({ name: "LrTimeline" });

const props = withDefaults(
  defineProps<{
    items: T[];
    /** 取条目日期（YYYY-MM-DD...）；返回空则该条目归入「未标注日期」 */
    dateOf?: (item: T) => string | null | undefined;
    loading?: boolean;
    emptyTitle?: string;
    emptyDescription?: string;
    /** 条目圆点颜色，按模块区分（日记/打卡/纪念日） */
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

interface Group {
  key: string;
  label: string;
  items: T[];
}

const groups = computed<Group[]>(() => {
  const map = new Map<string, Group>();
  props.items.forEach(item => {
    const date = props.dateOf?.(item) ?? "";
    const key = date ? date.slice(0, 7) : "unknown";
    const label = date
      ? `${date.slice(0, 4)} 年 ${Number(date.slice(5, 7))} 月`
      : "未标注日期";
    if (!map.has(key)) map.set(key, { key, label, items: [] });
    map.get(key)!.items.push(item);
  });
  return [...map.values()];
});

function dayOf(item: T): string {
  const date = props.dateOf?.(item) ?? "";
  return date ? date.slice(5, 10) : "—";
}

/** 条目 key：优先业务 id，缺省用组内序号 */
function keyOf(item: T, index: number): string | number {
  return (item as Record<string, any>).id ?? index;
}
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

    <TracingBeam v-else>
      <section
        v-for="group in groups"
        :key="group.key"
        class="lr-timeline-group"
      >
        <div class="lr-timeline-month">{{ group.label }}</div>

        <div
          v-for="(item, index) in group.items"
          :key="keyOf(item, index)"
          class="lr-timeline-item"
        >
          <div class="lr-timeline-day lr-num">{{ dayOf(item) }}</div>
          <div class="lr-timeline-rail">
            <span class="lr-timeline-dot" />
          </div>
          <div class="lr-timeline-body">
            <slot name="item" :item="item" />
          </div>
        </div>
      </section>
    </TracingBeam>

    <div v-if="$slots.footer" class="lr-timeline-foot">
      <slot name="footer" />
    </div>
  </div>
</template>

<style scoped lang="scss">
.lr-timeline {
  position: relative;
  padding: 8px 18px 4px;
}

/* 官方 TracingBeam 的轴线固定在自己的左边缘，这里让内容与轴线保持间距 */
.lr-timeline :deep(.relative) > div:last-child {
  position: relative;
  z-index: 1;
}

.lr-timeline-group + .lr-timeline-group {
  margin-top: 6px;
}

.lr-timeline-month {
  /* 与条目正文左边缘对齐：46(日期) + 10(间距) + 14(轴线) + 10(间距) */
  padding: 10px 0 6px 80px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-3);
}

.lr-timeline-item {
  display: grid;
  grid-template-columns: 46px 14px minmax(0, 1fr);
  column-gap: 10px;
}

.lr-timeline-day {
  padding-top: 13px;
  font-size: 12px;
  color: var(--lr-ink-3);
  text-align: right;
}

.lr-timeline-rail {
  position: relative;
  display: flex;
  justify-content: center;
}

.lr-timeline-dot {
  width: 9px;
  height: 9px;
  margin-top: 16px;
  background: var(--tl-accent);
  border: 2px solid var(--lr-surface);
  border-radius: 50%;
  box-shadow: 0 0 0 1px var(--tl-accent);
}

.lr-timeline-body {
  min-width: 0;
  padding: 8px 0 14px;
}

.lr-timeline-foot {
  display: flex;
  justify-content: flex-end;
  padding: 12px 0 8px;
}

/* 条目统一底板：页面不用各自再包一层卡片 */
.lr-timeline-body :deep(.tl-card) {
  padding: 12px 14px;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: 14px;
  transition:
    border-color 160ms ease,
    box-shadow 160ms ease;
}

.lr-timeline-body :deep(.tl-card:hover) {
  box-shadow: 0 10px 24px -20px rgb(26 26 34 / 45%);
}

.lr-timeline-body :deep(.tl-card.is-clickable) {
  cursor: pointer;
}

.lr-timeline-body :deep(.tl-head) {
  display: flex;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
}

.lr-timeline-body :deep(.tl-title) {
  overflow: hidden;
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.lr-timeline-body :deep(.tl-excerpt) {
  display: -webkit-box;
  margin-top: 6px;
  overflow: hidden;
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--lr-ink-2);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.lr-timeline-body :deep(.tl-meta) {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  margin-top: 8px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.lr-timeline-body :deep(.tl-actions) {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: flex-end;
  margin-top: 6px;
}
</style>

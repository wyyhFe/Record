<script setup lang="ts" generic="T extends object">
/**
 * LrTimeline — 管理台 / C 端共用的时间线列表（轻量自绘实现）。
 *
 * 结构：左侧日期 + 细轴（灰色底轴）+ 条目卡片。
 * 光束为滚动驱动：未滚到的部分不亮，随页面滚动按进度生长（与原 Inspira Timeline 行为一致）。
 * 高度由 ResizeObserver 重新测量，分页追加数据时光束不会丢失。
 */
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch
} from "vue";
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
    /** 圆点/光束颜色；默认跟随当前主题色 */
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

// ── 滚动驱动的光束 ──
const listRef = ref<HTMLElement | null>(null);
const beamHeight = ref(0);
/** 光束最大长度：容器顶部到「最后一个节点圆点中心」。 */
const beamMax = ref(0);
let ro: ResizeObserver | null = null;

const BEAM_TOP = 6; // 与样式里的 top 保持一致

/** 量取最后一个圆点的位置（分页追加后重测）。 */
function measureBeamMax() {
  const el = listRef.value;
  if (!el) return;
  const dots = el.querySelectorAll<HTMLElement>(".lr-timeline-dot");
  const last = dots[dots.length - 1];
  if (!last) {
    beamMax.value = Math.max(0, el.offsetHeight - BEAM_TOP * 2);
    return;
  }
  const elRect = el.getBoundingClientRect();
  const dotRect = last.getBoundingClientRect();
  beamMax.value = Math.max(
    0,
    dotRect.top - elRect.top + dotRect.height / 2 - BEAM_TOP
  );
}

/**
 * 进度与原 Inspira 一致：容器顶部到视口 90% 处为 0，容器底部到视口 50% 处为 1；
 * 页面已滚到底时强制为 1（保证光束到达最后一个节点圆圈）。
 */
function updateBeam() {
  const el = listRef.value;
  if (!el) return;
  const rect = el.getBoundingClientRect();
  const vh = window.innerHeight || 800;
  const doc = document.documentElement;
  const atBottom = window.scrollY + vh >= doc.scrollHeight - 2;
  const denom = rect.height + vh * 0.4;
  const progress = atBottom
    ? 1
    : Math.min(1, Math.max(0, (vh * 0.9 - rect.top) / denom));
  beamHeight.value = progress * beamMax.value;
}

function beamRefresh() {
  measureBeamMax();
  updateBeam();
}

onMounted(() => {
  beamRefresh();
  window.addEventListener("scroll", updateBeam, { passive: true });
  window.addEventListener("resize", beamRefresh);
  if (listRef.value) {
    ro = new ResizeObserver(beamRefresh);
    ro.observe(listRef.value);
  }
});

// 分页追加数据后，等 DOM 更新完再重测最后一个圆点并刷新光束
watch(
  () => props.items.length,
  async () => {
    await nextTick();
    beamRefresh();
  }
);

onBeforeUnmount(() => {
  window.removeEventListener("scroll", updateBeam);
  window.removeEventListener("resize", beamRefresh);
  ro?.disconnect();
  ro = null;
});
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

    <div v-else ref="listRef" class="lr-timeline-list">
      <!-- 彩色的滚动光束：高度随滚动进度生长，未滚到的只有灰色底轴 -->
      <span class="lr-timeline-beam" :style="{ height: `${beamHeight}px` }" />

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

/* 灰色底轴：整段都暗，滚过的部分由 .lr-timeline-beam 点亮 */
.lr-timeline-list::before {
  position: absolute;
  top: 6px;
  bottom: 6px;
  left: 55px;
  width: 2px;
  content: "";
  background: var(--lr-line);
  border-radius: 2px;
}

/* 滚动光束：从顶部生长，底部为主色、向上渐隐（未滚到的部分不亮） */
.lr-timeline-beam {
  position: absolute;
  top: 6px;
  left: 55px;
  width: 2px;
  /* 越往下越深：底部加深 → 主色 → 向上渐隐 */
  background: linear-gradient(
    to top,
    color-mix(in srgb, var(--tl-accent) 80%, #000) 0%,
    var(--tl-accent) 32%,
    color-mix(in srgb, var(--tl-accent) 42%, transparent) 68%,
    transparent 100%
  );
  border-radius: 2px;
  pointer-events: none;
}

.lr-timeline-month {
  position: relative;
  height: 26px;
  margin: 6px 0 4px;
}

.lr-timeline-month span {
  position: absolute;
  top: 1px;
  left: -44px;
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

/* 圆点压在轴线上（轴绝对位置 55px，row 内容起点 84px → left = 55 - 84 - 5） */
.lr-timeline-dot {
  position: absolute;
  top: 16px;
  left: -35px;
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

  .lr-timeline-list::before,
  .lr-timeline-beam {
    left: 41px;
  }

  .lr-timeline-day {
    left: -64px;
    width: 34px;
  }

  .lr-timeline-dot {
    left: -27px;
  }

  .lr-timeline-month span {
    left: -38px;
  }

  .lr-timeline-foot {
    padding-left: 64px;
  }
}
</style>

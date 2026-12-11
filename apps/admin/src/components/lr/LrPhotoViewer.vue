<script lang="ts">
/** 图片查看器的一条内容：图片 + 该图所属对象的文字信息 */
export interface PhotoViewerItem {
  /** 业务主键（方便调用方在侧栏里做跳转） */
  key?: string;
  src: string;
  title?: string;
  /** 副信息，如「2026-07-06 · 武汉市」 */
  meta?: string;
  description?: string;
}
</script>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import {
  Close,
  ArrowLeft,
  ArrowRight,
  RefreshLeft
} from "@element-plus/icons-vue";

defineOptions({ name: "LrPhotoViewer" });

/**
 * 通用图片查看器（全屏暗色 lightbox）。
 *
 * 版式参考 grtsinry43 的相册详情：图片居中、左右切换、底部缩放/旋转控制条、
 * 右侧信息栏（标题/元信息/自定义插槽/快捷键提示）。
 * 后续需要「看图 + 右侧内容」的页面直接复用它，不要各自写一套弹窗。
 */
const props = withDefaults(
  defineProps<{
    items: PhotoViewerItem[];
    /** 侧栏顶部的小标签（等宽大写风格） */
    kicker?: string;
    /** 侧栏主标题（相册名 / 地点名） */
    title?: string;
    /** 侧栏副标题（如「共 N 张」） */
    subtitle?: string;
  }>(),
  {
    kicker: "Photo Details",
    title: "",
    subtitle: ""
  }
);

const open = defineModel<boolean>({ required: true });
const currentIndex = defineModel<number>("index", { default: 0 });

const scale = ref(1);
const rotation = ref(0);
let previousBodyOverflow = "";

const activeItem = computed<PhotoViewerItem | null>(
  () => props.items[currentIndex.value] ?? null
);
const percent = computed(() => `${Math.round(scale.value * 100)}%`);
const hasMultiple = computed(() => props.items.length > 1);

function resetTransform(): void {
  scale.value = 1;
  rotation.value = 0;
}

function step(delta: number): void {
  if (!props.items.length) {
    return;
  }
  const total = props.items.length;
  currentIndex.value = (currentIndex.value + delta + total) % total;
  resetTransform();
}

function zoom(delta: number): void {
  scale.value = Math.min(
    4,
    Math.max(0.5, Math.round((scale.value + delta) * 100) / 100)
  );
}

function rotate(): void {
  rotation.value = (rotation.value + 90) % 360;
}

function close(): void {
  open.value = false;
}

function onKeydown(event: KeyboardEvent): void {
  if (!open.value) {
    return;
  }
  const key = event.key;
  if (key === "Escape") {
    close();
  } else if (key === "ArrowLeft") {
    step(-1);
  } else if (key === "ArrowRight") {
    step(1);
  } else if (key === "+" || key === "=") {
    zoom(0.25);
  } else if (key === "-") {
    zoom(-0.25);
  } else if (key === "r" || key === "R") {
    rotate();
  } else if (key === "0") {
    resetTransform();
  }
}

function lockScroll(): void {
  previousBodyOverflow = document.body.style.overflow;
  document.body.style.overflow = "hidden";
}

function unlockScroll(): void {
  document.body.style.overflow = previousBodyOverflow;
}

watch(open, value => {
  if (value) {
    resetTransform();
    lockScroll();
  } else {
    unlockScroll();
  }
});

watch(
  () => props.items,
  () => {
    if (currentIndex.value >= props.items.length) {
      currentIndex.value = 0;
    }
  }
);

onMounted(() => window.addEventListener("keydown", onKeydown));

onBeforeUnmount(() => {
  window.removeEventListener("keydown", onKeydown);
  if (open.value) {
    unlockScroll();
  }
});
</script>

<template>
  <Teleport to="body">
    <Transition name="lr-pv">
      <div v-if="open" class="lr-pv" role="dialog" aria-modal="true">
        <div class="lr-pv__stage">
          <button type="button" class="lr-pv__back" @click="close">
            <el-icon :size="13"><ArrowLeft /></el-icon>
            返回
          </button>

          <span v-if="hasMultiple" class="lr-pv__counter">
            {{ currentIndex + 1 }} / {{ items.length }}
          </span>

          <button
            v-if="hasMultiple"
            type="button"
            class="lr-pv__nav lr-pv__nav--prev"
            aria-label="上一张"
            @click="step(-1)"
          >
            <el-icon :size="18"><ArrowLeft /></el-icon>
          </button>
          <button
            v-if="hasMultiple"
            type="button"
            class="lr-pv__nav lr-pv__nav--next"
            aria-label="下一张"
            @click="step(1)"
          >
            <el-icon :size="18"><ArrowRight /></el-icon>
          </button>

          <div v-if="activeItem" class="lr-pv__photo-wrap">
            <img
              class="lr-pv__photo"
              :src="activeItem.src"
              :alt="activeItem.title || ''"
              draggable="false"
              :style="{
                transform: `rotate(${rotation}deg) scale(${scale})`
              }"
            />
          </div>
          <div v-else class="lr-pv__empty">还没有图片</div>

          <div class="lr-pv__controls">
            <button type="button" title="缩小 (-)" @click="zoom(-0.25)">
              −
            </button>
            <button
              type="button"
              class="lr-pv__percent"
              title="重置 (0)"
              @click="resetTransform"
            >
              {{ percent }}
            </button>
            <button type="button" title="放大 (+)" @click="zoom(0.25)">
              +
            </button>
            <span class="lr-pv__divider" />
            <button type="button" title="旋转 (R)" @click="rotate">
              <el-icon :size="13"><RefreshLeft /></el-icon>
            </button>
            <button type="button" title="关闭 (Esc)" @click="close">
              <el-icon :size="13"><Close /></el-icon>
            </button>
          </div>
        </div>

        <aside class="lr-pv__sidebar">
          <div class="lr-pv__kicker">{{ kicker }}</div>
          <div v-if="title" class="lr-pv__title">{{ title }}</div>
          <div v-if="subtitle || hasMultiple" class="lr-pv__subtitle">
            {{ subtitle || `${currentIndex + 1} / ${items.length}` }}
          </div>

          <!-- 没有自定义侧栏时，用条目自带的文字兜底 -->
          <template v-if="!$slots.sidebar">
            <div v-if="activeItem?.title" class="lr-pv__item-title">
              {{ activeItem.title }}
            </div>
            <div v-if="activeItem?.meta" class="lr-pv__item-meta">
              {{ activeItem.meta }}
            </div>
            <p v-if="activeItem?.description" class="lr-pv__item-desc">
              {{ activeItem.description }}
            </p>
          </template>

          <slot name="sidebar" :item="activeItem" :index="currentIndex" />

          <div class="lr-pv__keys">
            <span><kbd>←</kbd><kbd>→</kbd> 切换</span>
            <span><kbd>+</kbd><kbd>-</kbd> 缩放</span>
            <span><kbd>R</kbd> 旋转</span>
            <span><kbd>0</kbd> 重置</span>
            <span><kbd>Esc</kbd> 返回</span>
          </div>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped lang="scss">
.lr-pv {
  position: fixed;
  inset: 0;
  z-index: 3000;
  display: flex;
  background: #0b0e14;
}

/* ---------- 左侧图片区 ---------- */
.lr-pv__stage {
  position: relative;
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  min-width: 0;
  padding: 64px 72px 88px;
  overflow: hidden;
}

.lr-pv__photo-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  max-width: 100%;
  max-height: 100%;
}

.lr-pv__photo {
  max-width: 100%;
  max-height: calc(100vh - 152px);
  object-fit: contain;
  border-radius: 4px;
  box-shadow: 0 24px 60px rgb(0 0 0 / 55%);
  transition: transform 180ms cubic-bezier(0.4, 0, 0.2, 1);
  user-select: none;
}

.lr-pv__empty {
  font-size: 12px;
  color: rgb(255 255 255 / 35%);
}

.lr-pv__back,
.lr-pv__counter {
  position: absolute;
  z-index: 2;
  top: 16px;
  display: inline-flex;
  gap: 6px;
  align-items: center;
  padding: 6px 12px;
  font-size: 11.5px;
  color: rgb(255 255 255 / 65%);
  cursor: pointer;
  background: rgb(17 21 30 / 78%);
  border: 1px solid rgb(255 255 255 / 10%);
  border-radius: 4px;
  backdrop-filter: blur(16px);
}

.lr-pv__back {
  left: 16px;
}

.lr-pv__back:hover {
  color: #fff;
  border-color: rgb(79 70 229 / 45%);
}

.lr-pv__counter {
  right: 16px;
  font-family: var(--el-font-family);
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.04em;
  cursor: default;
}

.lr-pv__nav {
  position: absolute;
  top: 50%;
  z-index: 2;
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  color: rgb(255 255 255 / 72%);
  cursor: pointer;
  background: rgb(11 14 20 / 78%);
  border: 1px solid rgb(255 255 255 / 12%);
  border-radius: 50%;
  transform: translateY(-50%);
  backdrop-filter: blur(12px);
}

.lr-pv__nav:hover {
  color: #c7c2ff;
  background: rgb(79 70 229 / 18%);
  border-color: rgb(79 70 229 / 35%);
}

.lr-pv__nav--prev {
  left: 18px;
}

.lr-pv__nav--next {
  right: 18px;
}

.lr-pv__controls {
  position: absolute;
  bottom: 18px;
  left: 50%;
  z-index: 2;
  display: flex;
  gap: 2px;
  align-items: center;
  padding: 5px 8px;
  background: rgb(17 21 30 / 78%);
  border: 1px solid rgb(255 255 255 / 8%);
  border-radius: 4px;
  backdrop-filter: blur(18px);
  transform: translateX(-50%);
}

.lr-pv__controls button {
  display: grid;
  place-items: center;
  min-width: 26px;
  height: 26px;
  padding: 0 4px;
  font-size: 13px;
  color: rgb(255 255 255 / 45%);
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: 3px;
}

.lr-pv__controls button:hover {
  color: #c7c2ff;
  background: rgb(79 70 229 / 14%);
}

.lr-pv__percent {
  min-width: 46px !important;
  font-size: 11px !important;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: rgb(255 255 255 / 55%) !important;
}

.lr-pv__divider {
  width: 1px;
  height: 16px;
  margin: 0 4px;
  background: rgb(255 255 255 / 10%);
}

/* ---------- 右侧信息栏 ---------- */
.lr-pv__sidebar {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  flex: 0 0 296px;
  gap: 6px;
  padding: 24px 20px 18px;
  overflow-y: auto;
  background: rgb(11 14 20 / 92%);
  border-left: 1px solid rgb(255 255 255 / 8%);
  backdrop-filter: blur(20px);
}

.lr-pv__kicker {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 10px;
  color: rgb(255 255 255 / 28%);
  text-transform: uppercase;
  letter-spacing: 0.16em;
}

.lr-pv__title {
  font-size: 16px;
  font-weight: 600;
  line-height: 1.5;
  color: rgb(255 255 255 / 92%);
}

.lr-pv__subtitle {
  font-size: 11.5px;
  color: rgb(255 255 255 / 40%);
}

.lr-pv__item-title {
  margin-top: 10px;
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
  color: rgb(255 255 255 / 88%);
}

.lr-pv__item-meta {
  font-size: 11.5px;
  color: rgb(255 255 255 / 42%);
}

.lr-pv__item-desc {
  font-size: 12px;
  line-height: 1.85;
  color: rgb(255 255 255 / 58%);
}

.lr-pv__keys {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
  margin-top: auto;
  padding-top: 14px;
  font-size: 10px;
  color: rgb(255 255 255 / 22%);
  border-top: 1px solid rgb(255 255 255 / 8%);
}

.lr-pv__keys kbd {
  padding: 1px 4px;
  font-family: inherit;
  color: rgb(255 255 255 / 40%);
  background: rgb(255 255 255 / 6%);
  border-radius: 3px;
}

/* 窄屏收起侧栏，避免挤占图片 */
@media (width <= 1080px) {
  .lr-pv__sidebar {
    display: none;
  }

  .lr-pv__stage {
    padding: 56px 14px 76px;
  }

  .lr-pv__photo {
    max-height: calc(100vh - 132px);
  }
}

/* 进出场 */
.lr-pv-enter-active,
.lr-pv-leave-active {
  transition: opacity 160ms ease;
}

.lr-pv-enter-from,
.lr-pv-leave-to {
  opacity: 0;
}
</style>

<script setup lang="ts">
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch
} from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, Delete, Edit } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { formatDate, visibilityLabel } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import { useTheme } from "@/composables/useTheme";
import MarkdownPreview from "@/components/markdown-editor/MarkdownPreview.vue";
import { confirmAction } from "@/utils/confirm";
import { deleteDiary, getDiaryDetail, type DiaryVO } from "@/api/diary";
import { getTagList, type TagVO } from "@/api/tags";

defineOptions({ name: "DiaryDetail" });

const route = useRoute();
const router = useRouter();
const { isDark } = useTheme();

const diaryId = computed(() => String(route.params.id ?? ""));
const loading = ref(false);
const detail = ref<DiaryVO | null>(null);
const tagMap = ref(new Map<string, TagVO>());

/** 正文容器：渲染后从这里扫描标题生成右侧目录 */
const contentRef = ref<HTMLElement | null>(null);
const toc = ref<{ id: string; text: string; level: number }[]>([]);
const activeHeadingId = ref("");

const tags = computed(() =>
  (detail.value?.tagIds ?? [])
    .map(id => tagMap.value.get(String(id)))
    .filter(Boolean)
    .map(tag => tag as TagVO)
);

async function load() {
  if (!diaryId.value) return;
  loading.value = true;
  try {
    const { code, data } = await getDiaryDetail(diaryId.value);
    if (code === 0) detail.value = data;
  } finally {
    loading.value = false;
  }
}

async function loadTags() {
  try {
    const { code, data } = await getTagList({ moduleType: 1 });
    if (code === 0) {
      const map = new Map<string, TagVO>();
      (data ?? []).forEach(tag => map.set(String(tag.id), tag));
      tagMap.value = map;
    }
  } catch {
    tagMap.value = new Map();
  }
}

function goBack() {
  router.push("/me/diary");
}

function goEdit() {
  router.push({ path: "/me/diary/edit", query: { id: diaryId.value } });
}

async function remove() {
  const ok = await confirmAction(
    `删除《${detail.value?.title ?? ""}》后会进入回收站。`,
    "删除日记",
    "删除"
  );
  if (!ok) return;
  const { code } = await deleteDiary(diaryId.value);
  if (code === 0) {
    message("已移入回收站", { type: "success" });
    goBack();
  }
}

onMounted(async () => {
  await Promise.all([load(), loadTags()]);
  window.addEventListener("scroll", syncActiveHeading, { passive: true });
});

onBeforeUnmount(() => {
  window.removeEventListener("scroll", syncActiveHeading);
});

/**
 * 从渲染后的正文里扫 h1-h6 生成目录。
 * 用 DOM 扫描而不是解析 Markdown 源码：标题可能来自 HTML 片段，
 * 扫 DOM 能保证目录和正文一一对应。
 */
async function buildToc() {
  await nextTick();
  const root = contentRef.value;
  if (!root) {
    toc.value = [];
    return;
  }
  const headings = Array.from(
    root.querySelectorAll<HTMLElement>("h1, h2, h3, h4, h5, h6")
  );
  toc.value = headings
    .map((element, index) => {
      const id = `dd-heading-${index}`;
      element.id = id;
      return {
        id,
        text: (element.textContent ?? "").trim(),
        level: Number(element.tagName.slice(1))
      };
    })
    .filter(item => item.text);
  activeHeadingId.value = toc.value[0]?.id ?? "";
  syncActiveHeading();
}

watch([detail, isDark], buildToc, { flush: "post" });

function scrollToHeading(id: string) {
  const element = document.getElementById(id);
  if (!element) return;
  element.scrollIntoView({ behavior: "smooth", block: "start" });
  activeHeadingId.value = id;
}

/** 滚动时高亮当前所在章节：最后一个顶部越过 120px 的标题；滚到底部时高亮最后一节 */
function syncActiveHeading() {
  if (!toc.value.length || !contentRef.value) return;
  const headings = Array.from(
    contentRef.value.querySelectorAll<HTMLElement>("h1, h2, h3, h4, h5, h6")
  );
  if (!headings.length) return;
  const atBottom =
    window.innerHeight + window.scrollY >=
    document.documentElement.scrollHeight - 8;
  if (atBottom) {
    activeHeadingId.value = headings[headings.length - 1].id;
    return;
  }
  let current = headings[0].id;
  for (const element of headings) {
    if (element.getBoundingClientRect().top <= 120) {
      current = element.id;
    } else {
      break;
    }
  }
  activeHeadingId.value = current;
}
</script>

<template>
  <div v-loading="loading" class="dd-page">
    <header class="dd-head">
      <el-button link :icon="ArrowLeft" @click="goBack">返回</el-button>
      <div class="dd-head-actions">
        <el-button :icon="Edit" @click="goEdit">编辑</el-button>
        <el-button :icon="Delete" type="danger" plain @click="remove">
          删除
        </el-button>
      </div>
    </header>

    <div v-if="detail" class="dd-body" :class="{ 'has-toc': toc.length > 1 }">
      <article class="dd-card">
        <div class="dd-meta">
          {{ formatDate(detail.recordDate) }} ·
          {{ visibilityLabel(detail.visibility) }}
          <template v-if="detail.mood"> · {{ detail.mood }}</template>
          <template v-if="detail.weather"> · {{ detail.weather }}</template>
          <template v-if="detail.locationName">
            · {{ detail.locationName }}
          </template>
        </div>
        <h1 class="dd-title">{{ detail.title }}</h1>

        <div v-if="tags.length" class="dd-tags">
          <span
            v-for="tag in tags"
            :key="tag.id"
            class="lr-chip"
            :style="{
              '--chip-color': tag.color || 'var(--lr-ink-2)',
              '--chip-bg': `${tag.color || '#64748b'}14`
            }"
          >
            {{ tag.name }}
          </span>
        </div>

        <div ref="contentRef" class="dd-content">
          <MarkdownPreview :content="detail.content" :dark="isDark" />
        </div>

        <div v-if="detail.mediaPaths?.length" class="dd-media">
          <el-image
            v-for="path in detail.mediaPaths"
            :key="path"
            :src="resolveImage(path)"
            :preview-src-list="detail.mediaPaths.map(resolveImage)"
            preview-teleported
            fit="cover"
          />
        </div>
      </article>

      <aside v-if="toc.length > 1" class="dd-toc">
        <div class="dd-toc__title">目录</div>
        <button
          v-for="item in toc"
          :key="item.id"
          type="button"
          class="dd-toc__item"
          :class="[
            `is-level-${item.level}`,
            { 'is-active': item.id === activeHeadingId }
          ]"
          @click="scrollToHeading(item.id)"
        >
          {{ item.text }}
        </button>
      </aside>
    </div>
  </div>
</template>

<style scoped lang="scss">
.dd-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  /* 阅读栏 + 右侧目录的总宽，正文本身仍按文章宽度排版 */
  width: 100%;
  max-width: 1000px;
  padding: 24px 28px 48px;
  margin: 0 auto;
}

.dd-body {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 28px;
  align-items: start;
}

.dd-body:not(.has-toc) {
  width: 100%;
  max-width: 720px;
  margin: 0 auto;
}

.dd-body.has-toc {
  grid-template-columns: minmax(0, 1fr) 196px;
}

.dd-toc {
  position: sticky;
  top: 24px;
  max-height: calc(100vh - 48px);
  padding: 14px 12px;
  overflow-y: auto;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
}

.dd-toc__title {
  margin-bottom: 8px;
  font-size: 11px;
  font-weight: 600;
  color: var(--lr-ink-3);
  letter-spacing: 0.08em;
}

.dd-toc__item {
  display: block;
  width: 100%;
  padding: 4px 8px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--lr-ink-2);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-left: 2px solid transparent;
  border-radius: 0 6px 6px 0;
}

.dd-toc__item:hover {
  color: var(--lr-ink);
  background: var(--lr-surface-soft);
}

.dd-toc__item.is-active {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
  border-left-color: var(--lr-primary);
}

.dd-toc__item.is-level-3 {
  padding-left: 18px;
  font-size: 11.5px;
}

.dd-toc__item.is-level-4,
.dd-toc__item.is-level-5,
.dd-toc__item.is-level-6 {
  padding-left: 28px;
  font-size: 11.5px;
}

@media (width <= 1200px) {
  .dd-body.has-toc {
    grid-template-columns: minmax(0, 1fr);
  }

  .dd-toc {
    display: none;
  }
}

.dd-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.dd-head-actions {
  display: flex;
  gap: 8px;
}

.dd-card {
  padding: 28px 32px;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
}

.dd-meta {
  font-size: 12.5px;
  color: var(--lr-ink-3);
}

.dd-title {
  margin: 8px 0 0;
  font-size: 24px;
  font-weight: 650;
  letter-spacing: -0.01em;
  color: var(--lr-ink);
}

.dd-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 12px;
}

.dd-content {
  padding-top: 18px;
  margin-top: 18px;
  border-top: 1px solid var(--lr-line);
}

/* 预览组件自带阅读器留白，页面里收掉 */
.dd-content :deep(.markdown-preview) {
  padding: 0;
}

/* 目录跳转时给标题留出一点顶部呼吸 */
.dd-content :deep(h1),
.dd-content :deep(h2),
.dd-content :deep(h3),
.dd-content :deep(h4),
.dd-content :deep(h5),
.dd-content :deep(h6) {
  scroll-margin-top: 24px;
}

.dd-media {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 10px;
  margin-top: 18px;
}

.dd-media :deep(.el-image) {
  width: 100%;
  aspect-ratio: 1;
  border-radius: 12px;
}
</style>

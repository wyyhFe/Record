<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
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
/** C 端壳层右上角是固定悬浮的账号胶囊，页头要给它让位 */
const isUserLayout = computed(() => (route.meta as any)?.layout === "user");
const loading = ref(false);
const detail = ref<DiaryVO | null>(null);
const tagMap = ref(new Map<string, TagVO>());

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
});
</script>

<template>
  <div
    v-loading="loading"
    class="dd-page"
    :class="{ 'is-user-layout': isUserLayout }"
  >
    <header class="dd-head">
      <el-button link :icon="ArrowLeft" @click="goBack">返回</el-button>
      <div class="dd-head-actions">
        <el-button :icon="Edit" @click="goEdit">编辑</el-button>
        <el-button :icon="Delete" type="danger" plain @click="remove">
          删除
        </el-button>
      </div>
    </header>

    <article v-if="detail" class="dd-card">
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

      <div class="dd-content">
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
  </div>
</template>

<style scoped lang="scss">
.dd-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 24px 28px 48px;
}

/* C 端壳层：给右上角固定的账号胶囊让出高度 */
.dd-page.is-user-layout {
  padding: 76px 24px 48px;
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

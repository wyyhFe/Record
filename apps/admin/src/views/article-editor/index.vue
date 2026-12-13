<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, Check } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { useTheme } from "@/composables/useTheme";
import { MarkdownEditor, panguMarkdown } from "@wyyhfe/lr-markdown-editor";
import { getTagList } from "@/api/tags";
import type { TagVO } from "@/api/admin";
import {
  createArticle,
  getArticleCategories,
  getArticleDetail,
  updateArticle,
  type ArticleCategoryVO,
  type ArticleSaveRequest
} from "@/api/article";

defineOptions({ name: "ArticleEditor" });

const route = useRoute();
const router = useRouter();
const { isDark } = useTheme();

const articleId = String(route.query.id ?? "");
const isEdit = articleId.length > 0;

const categories = ref<ArticleCategoryVO[]>([]);
const tagOptions = ref<TagVO[]>([]);
const loading = ref(false);
const saving = ref(false);

const form = reactive({
  title: "",
  summary: "",
  content: "",
  categoryId: "" as string,
  coverPath: "",
  pinned: 0,
  published: false,
  tagIds: [] as Array<number | string>
});

async function loadOptions(): Promise<void> {
  const [catRes, tagRes] = await Promise.all([
    getArticleCategories().catch(() => ({ data: [] as ArticleCategoryVO[] })),
    getTagList({ moduleType: 2 }).catch(() => null)
  ]);
  categories.value = catRes.data ?? [];
  tagOptions.value = tagRes?.data ?? [];
}

async function loadDetail(): Promise<void> {
  if (!isEdit) return;
  loading.value = true;
  try {
    const res = await getArticleDetail(articleId);
    if (res.code !== 0 || !res.data) {
      message(userFacingError(res.message, "文章加载失败"), { type: "error" });
      return;
    }
    const d = res.data;
    form.title = d.title ?? "";
    form.summary = d.summary ?? "";
    form.content = d.content ?? "";
    form.categoryId = d.categoryId ? String(d.categoryId) : "";
    form.coverPath = d.coverPath ?? "";
    form.pinned = d.pinned ?? 0;
    form.published = d.published === 1;
    form.tagIds = (d.tagIds ?? []).map(id => id);
  } finally {
    loading.value = false;
  }
}

function buildPayload(): ArticleSaveRequest {
  return {
    title: form.title.trim(),
    summary: form.summary.trim() || undefined,
    content: panguMarkdown(form.content),
    categoryId: form.categoryId || undefined,
    coverPath: form.coverPath.trim() || undefined,
    pinned: form.pinned,
    published: form.published,
    tagIds: form.tagIds
  };
}

async function save(): Promise<void> {
  if (!form.title.trim() || !form.content.trim()) {
    message("标题和正文都要写一点", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const payload = buildPayload();
    const res = isEdit
      ? await updateArticle(articleId, payload)
      : await createArticle(payload);
    if (res.code === 0) {
      message(isEdit ? "文章已更新" : "文章已创建", { type: "success" });
      goBack();
      return;
    }
    message(userFacingError(res.message, "保存失败，请检查填写内容后重试"), {
      type: "error"
    });
  } finally {
    saving.value = false;
  }
}

function goBack(): void {
  void router.push({ path: "/article/list" });
}

onMounted(async () => {
  await Promise.all([loadOptions(), loadDetail()]);
});
</script>

<template>
  <div v-loading="loading" class="de-page">
    <header class="de-head">
      <div class="de-head-main">
        <el-button link :icon="ArrowLeft" @click="goBack">返回</el-button>
        <h1 class="de-title">{{ isEdit ? "编辑文章" : "写文章" }}</h1>
      </div>
      <div class="de-head-actions">
        <el-switch v-model="form.published" active-text="发布" />
        <el-button type="primary" :icon="Check" :loading="saving" @click="save">
          保存
        </el-button>
      </div>
    </header>

    <div class="de-body">
      <main class="de-main">
        <el-input
          v-model="form.title"
          class="de-title-input"
          maxlength="255"
          placeholder="文章标题"
        />
        <div class="de-editor">
          <MarkdownEditor
            v-model="form.content"
            :dark="isDark"
            placeholder="开始写正文，支持 Markdown。"
          />
        </div>
      </main>

      <aside class="de-side">
        <section class="de-block">
          <div class="de-label">分类</div>
          <el-select
            v-model="form.categoryId"
            clearable
            placeholder="未分类"
            style="width: 100%"
          >
            <el-option
              v-for="c in categories"
              :key="c.id"
              :label="c.name"
              :value="c.id"
            />
          </el-select>
        </section>

        <section class="de-block">
          <div class="de-label">摘要（留空取正文前 160 字）</div>
          <el-input
            v-model="form.summary"
            type="textarea"
            :rows="3"
            maxlength="512"
            placeholder="选填"
          />
        </section>

        <section class="de-block">
          <div class="de-label">封面图路径</div>
          <el-input
            v-model="form.coverPath"
            placeholder="article/20261213/cover.jpg（选填）"
          />
        </section>

        <section class="de-block">
          <div class="de-label">标签</div>
          <el-select
            v-model="form.tagIds"
            multiple
            clearable
            filterable
            placeholder="选择标签"
            style="width: 100%"
          >
            <el-option
              v-for="t in tagOptions"
              :key="t.id"
              :label="t.name"
              :value="t.id"
            />
          </el-select>
        </section>

        <section class="de-block">
          <div class="de-label">置顶</div>
          <el-switch
            :model-value="form.pinned === 1"
            @update:model-value="(v: boolean) => (form.pinned = v ? 1 : 0)"
          />
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped lang="scss">
/* 沿用日记编辑页布局（.de-*），保持管理台编辑体验一致 */
.de-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.de-head {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: space-between;
  padding: 12px 20px;
  background: var(--el-bg-color);
  border-bottom: 1px solid var(--el-border-color-light);
}

.de-head-main {
  display: flex;
  align-items: center;
  gap: 10px;
}

.de-title {
  font-size: 16px;
  font-weight: 600;
}

.de-head-actions {
  display: flex;
  align-items: center;
  gap: 14px;
}

.de-body {
  display: flex;
  flex: 1;
  min-height: 0;
  gap: 16px;
  padding: 16px 20px;
}

.de-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.de-title-input :deep(input) {
  font-size: 22px;
  font-weight: 700;
}

.de-editor {
  flex: 1;
  min-height: 0;
  margin-top: 12px;
  overflow: hidden;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
}

.de-side {
  display: flex;
  flex-shrink: 0;
  flex-direction: column;
  gap: 14px;
  width: 260px;
  overflow-y: auto;
}

.de-block {
  padding: 12px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
}

.de-label {
  margin-bottom: 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}
</style>

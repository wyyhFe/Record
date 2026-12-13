<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, Check } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { useTheme } from "@/composables/useTheme";
import { MarkdownEditor, panguMarkdown } from "@wyyhfe/lr-markdown-editor";
import { Delete, Picture } from "@element-plus/icons-vue";
import { getTagList } from "@/api/tags";
import type { TagVO } from "@/api/admin";
import { resolveImage } from "@/utils/image";
import { uploadEditorImage } from "@/utils/uploadImage";
import { toRelativePath } from "@/utils/oss";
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

function uploadImage(file: File): Promise<string> {
  return uploadEditorImage(file, "article");
}

/** 封面同样走 OSS 直传，落库只存相对路径 */
const coverUploading = ref(false);
const coverInputRef = ref<HTMLInputElement | null>(null);
const coverPreview = computed(() => resolveImage(form.coverPath));

function pickCover(): void {
  coverInputRef.value?.click();
}

async function onCoverPicked(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = "";
  if (!file) return;
  coverUploading.value = true;
  try {
    const url = await uploadImage(file);
    form.coverPath = toRelativePath(url) ?? "";
  } catch {
    // uploadImage 已提示，这里只收尾
  } finally {
    coverUploading.value = false;
  }
}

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
      <el-input
        v-model="form.title"
        class="de-title-input"
        maxlength="255"
        placeholder="文章标题"
      />

      <div class="de-meta">
        <div class="de-field">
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
        </div>

        <div class="de-field">
          <div class="de-label">标签</div>
          <el-select
            v-model="form.tagIds"
            multiple
            clearable
            filterable
            collapse-tags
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
        </div>

        <div class="de-field de-field--grow">
          <div class="de-label">摘要</div>
          <el-input
            v-model="form.summary"
            maxlength="512"
            placeholder="选填，留空取正文前 160 字"
          />
        </div>

        <div class="de-field de-field--cover">
          <div class="de-label">封面</div>
          <input
            ref="coverInputRef"
            type="file"
            accept="image/*"
            class="de-cover-input"
            @change="onCoverPicked"
          />
          <div v-if="coverPreview" v-loading="coverUploading" class="de-cover">
            <img :src="coverPreview" alt="" />
            <div class="de-cover-actions">
              <button type="button" @click="pickCover">
                <el-icon><Picture /></el-icon>换一张
              </button>
              <button type="button" @click="form.coverPath = ''">
                <el-icon><Delete /></el-icon>移除
              </button>
            </div>
          </div>
          <button
            v-else
            type="button"
            class="de-cover-add"
            :disabled="coverUploading"
            @click="pickCover"
          >
            <el-icon v-if="!coverUploading"><Picture /></el-icon>
            {{ coverUploading ? "上传中…" : "上传封面" }}
          </button>
        </div>

        <div class="de-field de-field--switch">
          <div class="de-label">置顶</div>
          <el-switch
            :model-value="form.pinned === 1"
            @update:model-value="(v: boolean) => (form.pinned = v ? 1 : 0)"
          />
        </div>
      </div>

      <div class="de-editor">
        <MarkdownEditor
          v-model="form.content"
          :dark="isDark"
          :on-upload-image="uploadImage"
          placeholder="开始写正文，支持 Markdown。"
        />
      </div>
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
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  margin: 16px 20px 20px;
  padding: 16px;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
}

.de-title-input :deep(input) {
  font-size: 20px;
  font-weight: 650;
}

/* 元信息条：标题下方一行铺满宽度的配置项，不再占右侧栏 */
.de-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 20px;
  align-items: flex-end;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lr-line);
}

.de-field {
  width: 200px;
}

.de-field--grow {
  flex: 1 1 320px;
  min-width: 240px;
  width: auto;
}

.de-field--cover {
  width: auto;
}

.de-field--switch {
  width: auto;
  padding-bottom: 4px;
}

.de-label {
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-3);
}

.de-editor {
  flex: 1;
  min-height: 0;
}

.de-editor :deep(.markdown-editor) {
  border-color: var(--lr-line-strong);
  border-radius: var(--lr-radius-sm);
  overflow: hidden;
}

/* 封面：上传按钮与缩略图同尺寸，状态切换不跳动 */
.de-cover-input {
  display: none;
}

.de-cover-add,
.de-cover {
  position: relative;
  width: 120px;
  height: 68px;
  border-radius: var(--lr-radius-sm);
}

.de-cover-add {
  display: flex;
  gap: 6px;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: var(--lr-surface-soft);
  border: 1px dashed var(--lr-line-strong);
}

.de-cover-add:hover:not(:disabled) {
  color: var(--lr-primary);
  border-color: var(--lr-primary);
}

.de-cover-add:disabled {
  cursor: progress;
}

.de-cover {
  overflow: hidden;
  border: 1px solid var(--lr-line);
}

.de-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.de-cover-actions {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgb(0 0 0 / 45%);
  opacity: 0;
  transition: opacity 0.15s;
}

.de-cover:hover .de-cover-actions {
  opacity: 1;
}

.de-cover-actions button {
  display: inline-flex;
  gap: 3px;
  align-items: center;
  padding: 4px 6px;
  font-size: 12px;
  color: #fff;
  cursor: pointer;
  background: transparent;
  border: 0;
}

@media (width <= 900px) {
  .de-field,
  .de-field--grow {
    width: 100%;
  }
}
</style>

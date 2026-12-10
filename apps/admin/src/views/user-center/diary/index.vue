<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { Plus, Search } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate, visibilityLabel } from "@/utils/format";
import { markdownExcerpt } from "@/utils/markdown";
import { resolveImage } from "@/utils/image";
import { useTheme } from "@/composables/useTheme";
import LrIcon from "@/components/lr/LrIcon.vue";
import MarkdownEditor from "@/components/markdown-editor/MarkdownEditor.vue";
import MarkdownPreview from "@/components/markdown-editor/MarkdownPreview.vue";
import {
  getDiaryList,
  getDiaryDetail,
  createDiary,
  updateDiary,
  deleteDiary,
  type DiaryVO
} from "@/api/diary";
import { getTagList, type TagVO } from "@/api/tags";

defineOptions({ name: "MeDiary" });

const { isDark } = useTheme();

const loading = ref(false);
const rows = ref<DiaryVO[]>([]);
const total = ref(0);
const current = ref(1);
const size = ref(8);
const keyword = ref("");

const tags = ref<TagVO[]>([]);
const tagMap = computed(() => {
  const map = new Map<string, TagVO>();
  tags.value.forEach(tag => map.set(String(tag.id), tag));
  return map;
});

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getDiaryList({
      current: current.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined
    });
    if (code === 0) {
      rows.value = data.list ?? [];
      total.value = Number(data.total ?? 0);
    }
  } finally {
    loading.value = false;
  }
}

async function loadTags() {
  const { code, data } = await getTagList({ moduleType: 1 });
  if (code === 0) tags.value = data ?? [];
}

function search() {
  current.value = 1;
  load();
}

function pageChange(page: number) {
  current.value = page;
  load();
}

function tagsOf(row: DiaryVO) {
  return (row.tagIds ?? [])
    .map(id => tagMap.value.get(String(id)))
    .filter(Boolean) as TagVO[];
}

// ==================== 详情 ====================

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<DiaryVO | null>(null);

async function openDetail(row: DiaryVO) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    const { code, data } = await getDiaryDetail(row.id);
    if (code === 0) detail.value = data;
  } finally {
    detailLoading.value = false;
  }
}

// ==================== 编辑 ====================

const editorVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const form = reactive({
  id: "" as string | number,
  title: "",
  content: "",
  recordDate: dayjs().format("YYYY-MM-DD"),
  mood: "",
  visibility: 1,
  tagIds: [] as Array<number | string>
});

const MOODS = [
  { value: "😀", label: "开心" },
  { value: "😌", label: "平静" },
  { value: "😴", label: "疲惫" },
  { value: "😢", label: "低落" },
  { value: "🤩", label: "兴奋" },
  { value: "😰", label: "焦虑" }
];

function openCreate() {
  isEdit.value = false;
  form.id = "";
  form.title = "";
  form.content = "";
  form.recordDate = dayjs().format("YYYY-MM-DD");
  form.mood = "";
  form.visibility = 1;
  form.tagIds = [];
  editorVisible.value = true;
}

function openEdit(row: DiaryVO) {
  isEdit.value = true;
  form.id = row.id;
  form.title = row.title;
  form.content = row.content;
  form.recordDate = row.recordDate;
  form.mood = row.mood ?? "";
  form.visibility = Number(row.visibility ?? 1);
  form.tagIds = (row.tagIds ?? []).map(id => id);
  editorVisible.value = true;
  detailVisible.value = false;
}

async function save() {
  if (!form.title.trim() || !form.content.trim()) {
    message("标题和正文都要写一点", { type: "warning" });
    return;
  }
  saving.value = true;
  const payload = {
    title: form.title.trim(),
    content: form.content,
    recordDate: form.recordDate,
    mood: form.mood || undefined,
    visibility: form.visibility,
    tagIds: form.tagIds
  };
  try {
    const res = isEdit.value
      ? await updateDiary(form.id, payload)
      : await createDiary(payload);
    if (res.code === 0) {
      message(isEdit.value ? "日记已更新" : "日记已保存", { type: "success" });
      editorVisible.value = false;
      load();
    } else {
      message(userFacingError(res.message, "保存失败，请检查填写内容后重试"), {
        type: "error"
      });
    }
  } finally {
    saving.value = false;
  }
}

async function remove(row: DiaryVO) {
  const ok = await confirmAction(
    `删除《${row.title}》后会进入回收站。`,
    "删除日记",
    "删除"
  );
  if (!ok) return;
  const { code } = await deleteDiary(row.id);
  if (code === 0) {
    message("已移入回收站", { type: "success" });
    detailVisible.value = false;
    load();
  }
}

onMounted(async () => {
  await Promise.all([load(), loadTags()]);
});
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">我的日记</h1>
        <p class="uc-subtitle">把日子写下来，回头看时就有迹可循。</p>
      </div>
      <div class="lr-row lr-gap-10">
        <el-input
          v-model="keyword"
          placeholder="搜索标题或正文"
          clearable
          style="width: 200px"
          @keyup.enter="search"
        >
          <template #prefix
            ><el-icon><Search /></el-icon
          ></template>
        </el-input>
        <el-button type="primary" round :icon="Plus" @click="openCreate">
          写日记
        </el-button>
      </div>
    </div>

    <div v-loading="loading">
      <div v-if="rows.length === 0" class="uc-card uc-empty">
        <div class="uc-empty-title">还没有日记</div>
        <p class="uc-empty-desc">从今天开始，记录一件值得记住的小事。</p>
        <el-button type="primary" round @click="openCreate">写第一篇</el-button>
      </div>

      <div v-else class="diary-grid">
        <article
          v-for="row in rows"
          :key="row.id"
          class="uc-card diary-card"
          @click="openDetail(row)"
        >
          <div class="diary-card-head">
            <span class="diary-date lr-num">{{
              formatDate(row.recordDate)
            }}</span>
            <span class="uc-pill">{{ visibilityLabel(row.visibility) }}</span>
          </div>
          <h3 class="diary-card-title">{{ row.title }}</h3>
          <p class="diary-card-excerpt">
            {{ markdownExcerpt(row.content, 90) }}
          </p>
          <div class="diary-card-foot">
            <div class="lr-row lr-gap-6" style="flex-wrap: wrap">
              <span v-if="row.mood" class="diary-mood">{{ row.mood }}</span>
              <span
                v-for="tag in tagsOf(row).slice(0, 3)"
                :key="tag.id"
                class="uc-pill"
                :style="{
                  '--pill-color': tag.color || 'var(--lr-ink-2)',
                  '--pill-bg': `${tag.color || '#64748b'}14`
                }"
              >
                {{ tag.name }}
              </span>
            </div>
            <div class="lr-row lr-gap-6">
              <el-button link type="primary" @click.stop="openEdit(row)"
                >编辑</el-button
              >
              <el-button link type="danger" @click.stop="remove(row)"
                >删除</el-button
              >
            </div>
          </div>
        </article>
      </div>

      <div
        v-if="total > size"
        style="display: flex; justify-content: center; margin-top: 20px"
      >
        <el-pagination
          :current-page="current"
          :page-size="size"
          :total="total"
          layout="prev, pager, next"
          background
          @current-change="pageChange"
        />
      </div>
    </div>

    <el-drawer v-model="detailVisible" size="540px" title="日记详情">
      <div v-loading="detailLoading" style="min-height: 180px">
        <template v-if="detail">
          <div
            class="lc-muted lr-num"
            style="font-size: 12.5px; color: var(--lr-ink-3)"
          >
            {{ formatDate(detail.recordDate) }} ·
            {{ visibilityLabel(detail.visibility) }}
            <template v-if="detail.locationName">
              · {{ detail.locationName }}</template
            >
          </div>
          <h2
            style="
              margin: 8px 0 0;
              font-size: 22px;
              font-weight: 650;
              letter-spacing: -0.01em;
            "
          >
            {{ detail.title }}
          </h2>
          <div
            style="display: flex; flex-wrap: wrap; gap: 6px; margin-top: 12px"
          >
            <span v-if="detail.mood" class="diary-mood">{{ detail.mood }}</span>
            <span
              v-for="tag in (detail.tagIds ?? [])
                .map(id => tagMap.get(String(id)))
                .filter(Boolean) as TagVO[]"
              :key="tag.id"
              class="uc-pill"
              :style="{
                '--pill-color': tag.color || 'var(--lr-ink-2)',
                '--pill-bg': `${tag.color || '#64748b'}14`
              }"
            >
              {{ tag.name }}
            </span>
          </div>
          <div class="diary-detail-content">
            <MarkdownPreview :content="detail.content" :dark="isDark" />
          </div>
          <div
            v-if="detail.mediaPaths?.length"
            style="
              display: grid;
              grid-template-columns: repeat(2, 1fr);
              gap: 10px;
              margin-top: 16px;
            "
          >
            <el-image
              v-for="path in detail.mediaPaths"
              :key="path"
              :src="resolveImage(path)"
              :preview-src-list="detail.mediaPaths.map(resolveImage)"
              preview-teleported
              fit="cover"
              style="width: 100%; aspect-ratio: 1; border-radius: 12px"
            />
          </div>
          <div style="display: flex; gap: 10px; margin-top: 22px">
            <el-button type="primary" round @click="openEdit(detail)"
              >编辑</el-button
            >
            <el-button round @click="detailVisible = false">关闭</el-button>
          </div>
        </template>
      </div>
    </el-drawer>

    <el-drawer
      v-model="editorVisible"
      size="760px"
      :title="isEdit ? '编辑日记' : '写日记'"
    >
      <el-form label-position="top">
        <el-form-item label="标题">
          <el-input
            v-model="form.title"
            maxlength="80"
            placeholder="今天想记下什么"
          />
        </el-form-item>
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="日期">
            <el-date-picker
              v-model="form.recordDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="可见范围">
            <el-select v-model="form.visibility" style="width: 100%">
              <el-option label="仅自己" :value="1" />
              <el-option label="共享" :value="2" />
              <el-option label="公开" :value="3" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="心情">
          <div style="display: flex; flex-wrap: wrap; gap: 8px">
            <button
              v-for="mood in MOODS"
              :key="mood.value"
              type="button"
              class="mood-chip"
              :class="{ 'is-active': form.mood === mood.value }"
              @click="form.mood = form.mood === mood.value ? '' : mood.value"
            >
              <span>{{ mood.value }}</span
              >{{ mood.label }}
            </button>
          </div>
        </el-form-item>
        <el-form-item label="标签">
          <el-select
            v-model="form.tagIds"
            multiple
            collapse-tags
            placeholder="选择标签"
            style="width: 100%"
          >
            <el-option
              v-for="tag in tags"
              :key="tag.id"
              :label="tag.name"
              :value="tag.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="正文">
          <div class="diary-editor">
            <MarkdownEditor
              v-model="form.content"
              :dark="isDark"
              placeholder="慢慢写，不用着急。支持 Markdown 语法。"
            />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          {{ isEdit ? "保存修改" : "保存日记" }}
        </el-button>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped lang="scss">
.diary-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.diary-card {
  display: flex;
  flex-direction: column;
  padding: 20px 22px;
  cursor: pointer;
  transition:
    box-shadow 160ms ease,
    transform 160ms ease;
}

.diary-card:hover {
  box-shadow: 0 16px 34px -24px rgb(26 26 34 / 35%);
  transform: translateY(-2px);
}

.diary-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.diary-date {
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-3);
}

.diary-card-title {
  margin: 10px 0 0;
  overflow: hidden;
  font-size: 17px;
  font-weight: 650;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.diary-card-excerpt {
  display: -webkit-box;
  margin: 8px 0 0;
  overflow: hidden;
  font-size: 13px;
  line-height: 1.75;
  color: var(--lr-ink-2);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.diary-card-foot {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  margin-top: 16px;
}

.diary-mood {
  font-size: 15px;
}

.diary-detail-content {
  padding-top: 18px;
  margin-top: 18px;
  color: var(--lr-ink);
  border-top: 1px solid var(--lr-line);
}

/* MarkdownPreview 自带 24/32 的阅读器留白，抽屉里收掉，交给外层控制 */
.diary-detail-content :deep(.markdown-preview) {
  padding: 0;
}

.diary-editor {
  width: 100%;
  height: 300px;
}

/* 编辑器组件自身的边框/工具栏色是写死的浅色，这里跟随设计 token，深色下才不会突兀 */
.diary-editor :deep(.markdown-editor) {
  border-color: var(--lr-line-strong);
  border-radius: var(--lr-radius-sm);
}

.diary-editor :deep(.editor-toolbar) {
  background: var(--lr-surface-2);
  border-bottom-color: var(--lr-line);
}

.diary-editor :deep(.editor-toolbar button),
.diary-editor :deep(.toolbar-btn) {
  color: var(--lr-ink-2);
}

.diary-editor :deep(.editor-toolbar button:hover),
.diary-editor :deep(.toolbar-btn:hover) {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
}

.mood-chip {
  display: flex;
  gap: 6px;
  align-items: center;
  height: 32px;
  padding: 0 12px;
  font-size: 12.5px;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: var(--lr-surface-soft);
  border: 1px solid transparent;
  border-radius: 999px;
}

.mood-chip.is-active {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
  border-color: rgb(79 70 229 / 25%);
}

@media (width <= 900px) {
  .diary-grid {
    grid-template-columns: 1fr;
  }
}
</style>

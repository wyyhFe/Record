<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, Check } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import {
  MOOD_OPTIONS,
  VISIBILITY_OPTIONS,
  WEATHER_OPTIONS
} from "@/utils/diaryOptions";
import { useTheme } from "@/composables/useTheme";
import { MarkdownEditor, panguMarkdown } from "@wyyhfe/lr-markdown-editor";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  createDiary,
  getDiaryDetail,
  getDiaryList,
  updateDiary,
  type DiaryMediaInput,
  type DiarySaveRequest
} from "@/api/diary";
import {
  createAdminDiary,
  getAdminDiaryDetail,
  getAdminTags,
  updateAdminDiary,
  type TagVO
} from "@/api/admin";
import { getTagList } from "@/api/tags";
import { uploadEditorImage } from "@/utils/uploadImage";

defineOptions({ name: "DiaryEditor" });

function uploadImage(file: File): Promise<string> {
  return uploadEditorImage(file, "diary");
}

const route = useRoute();
const router = useRouter();
const { isDark } = useTheme();

/** 带 accountId 进来 = 管理台代某个账号写，走 /admin/** 接口 */
const adminMode = computed(() => Boolean(route.query.accountId));
const accountId = ref(String(route.query.accountId ?? ""));
const diaryId = computed(() => String(route.query.id ?? ""));
const isEdit = computed(() => Boolean(diaryId.value));
/** C 端壳层右上角是固定悬浮的账号胶囊，页头要给它让位 */

const loading = ref(false);
const saving = ref(false);
const tags = ref<TagVO[]>([]);

const form = reactive({
  title: "",
  content: "",
  recordDate: dayjs().format("YYYY-MM-DD"),
  weather: "",
  mood: "",
  visibility: 1,
  locationName: "",
  address: "",
  latitude: undefined as number | undefined,
  longitude: undefined as number | undefined,
  tagIds: [] as Array<number | string>
});

/** 编辑时必须回传原附件，否则后端「先删后插」会把图片清空 */
const keptMedia = ref<DiaryMediaInput[]>([]);

function resetForm() {
  form.title = "";
  form.content = "";
  form.recordDate = dayjs().format("YYYY-MM-DD");
  form.weather = "";
  form.mood = "";
  form.visibility = 1;
  form.locationName = "";
  form.address = "";
  form.latitude = undefined;
  form.longitude = undefined;
  form.tagIds = [];
  keptMedia.value = [];
}

async function loadTags() {
  try {
    if (adminMode.value) {
      if (!accountId.value) {
        tags.value = [];
        return;
      }
      const { code, data } = await getAdminTags({
        accountId: accountId.value,
        moduleType: 1
      });
      if (code === 0) tags.value = data ?? [];
      return;
    }
    const { code, data } = await getTagList({ moduleType: 1 });
    if (code === 0) tags.value = data ?? [];
  } catch {
    tags.value = [];
  }
}

async function loadDetail() {
  if (!isEdit.value) return;
  loading.value = true;
  try {
    const res = adminMode.value
      ? await getAdminDiaryDetail(accountId.value, diaryId.value)
      : await getDiaryDetail(diaryId.value);
    if (res.code !== 0 || !res.data) {
      message(userFacingError(res.message, "日记加载失败"), { type: "error" });
      return;
    }
    const detail = res.data;
    form.title = detail.title ?? "";
    form.content = detail.content ?? "";
    form.recordDate = detail.recordDate ?? form.recordDate;
    form.weather = detail.weather ?? "";
    form.mood = detail.mood ?? "";
    form.visibility = Number(detail.visibility ?? 1);
    form.locationName = detail.locationName ?? "";
    form.address = detail.address ?? "";
    form.latitude = detail.latitude;
    form.longitude = detail.longitude;
    form.tagIds = (detail.tagIds ?? []).map(id => id);
    keptMedia.value = (detail.mediaPaths ?? []).map((path, index) => ({
      mediaType: "IMAGE",
      filePath: path,
      sortOrder: index + 1
    }));
  } finally {
    loading.value = false;
  }
}

/** @ 提及：按关键词查自己的日记，插入成指向详情页的链接 */
async function mentionProvider(query: string) {
  const { code, data } = await getDiaryList({
    current: 1,
    size: 6,
    keyword: query.trim() || undefined
  });
  if (code !== 0) return [];
  return (data.list ?? []).map(item => ({
    label: item.title,
    value: `/me/diary/detail/${item.id}`,
    detail: item.recordDate
  }));
}

function buildPayload(): DiarySaveRequest {
  const hasLocation = Boolean(form.locationName.trim() || form.address.trim());
  return {
    title: form.title.trim(),
    content: panguMarkdown(form.content),
    recordDate: form.recordDate,
    weather: form.weather || undefined,
    mood: form.mood || undefined,
    visibility: form.visibility,
    location: hasLocation
      ? {
          locationName: form.locationName.trim() || undefined,
          address: form.address.trim() || undefined,
          latitude: form.latitude,
          longitude: form.longitude,
          // 2 = 手动填写，与后端 LocationSourceType.MANUAL 对齐
          sourceType: 2
        }
      : undefined,
    mediaList: keptMedia.value,
    tagIds: form.tagIds
  };
}

async function save() {
  if (!form.title.trim() || !form.content.trim()) {
    message("标题和正文都要写一点", { type: "warning" });
    return;
  }
  if (adminMode.value && !accountId.value) {
    message("请先选择账号", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const payload = buildPayload();
    const res =
      adminMode.value && isEdit.value
        ? await updateAdminDiary(accountId.value, diaryId.value, payload)
        : adminMode.value
          ? await createAdminDiary(accountId.value, payload)
          : isEdit.value
            ? await updateDiary(diaryId.value, payload)
            : await createDiary(payload);
    if (res.code === 0) {
      message(isEdit.value ? "日记已更新" : "日记已保存", { type: "success" });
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

function goBack() {
  const params = { accountId: adminMode.value ? accountId.value : undefined };
  const target = adminMode.value ? "/diary/list" : "/me/diary";
  router.push({ path: target, query: adminMode.value ? params : undefined });
}

/** 管理台切换账号：编辑态没有意义了，回到「为新账号新建」 */
watch(accountId, async (next, prev) => {
  if (next === prev) return;
  if (isEdit.value) {
    await router.replace({
      path: route.path,
      query: { accountId: next }
    });
    resetForm();
  }
  loadTags();
});

onMounted(async () => {
  await Promise.all([loadTags(), loadDetail()]);
});
</script>

<template>
  <div v-loading="loading" class="de-page">
    <header class="de-head">
      <div class="de-head-main">
        <el-button link :icon="ArrowLeft" @click="goBack">返回</el-button>
        <h1 class="de-title">{{ isEdit ? "编辑日记" : "写日记" }}</h1>
      </div>
      <div class="de-head-actions">
        <LrAccountSelect v-if="adminMode" v-model="accountId" />
        <el-button type="primary" :icon="Check" :loading="saving" @click="save">
          保存
        </el-button>
      </div>
    </header>

    <div class="de-body">
      <el-input
        v-model="form.title"
        class="de-title-input"
        maxlength="80"
        placeholder="今天想记下什么"
      />

      <div class="de-meta">
        <div class="de-field de-field--date">
          <div class="de-label">记录日期</div>
          <el-date-picker
            v-model="form.recordDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </div>

        <div class="de-field">
          <div class="de-label">可见范围</div>
          <el-radio-group v-model="form.visibility" size="small">
            <el-radio-button
              v-for="item in VISIBILITY_OPTIONS"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-radio-button>
          </el-radio-group>
        </div>

        <div class="de-field de-field--wide">
          <div class="de-label">心情</div>
          <div class="de-chips">
            <button
              v-for="mood in MOOD_OPTIONS"
              :key="mood.value"
              type="button"
              class="de-chip"
              :class="{ 'is-active': form.mood === mood.value }"
              @click="form.mood = form.mood === mood.value ? '' : mood.value"
            >
              <span>{{ mood.value }}</span
              >{{ mood.label }}
            </button>
          </div>
        </div>

        <div class="de-field de-field--wide">
          <div class="de-label">天气</div>
          <div class="de-chips">
            <button
              v-for="weather in WEATHER_OPTIONS"
              :key="weather.label"
              type="button"
              class="de-chip"
              :class="{ 'is-active': form.weather === weather.label }"
              @click="
                form.weather =
                  form.weather === weather.label ? '' : weather.label
              "
            >
              <span>{{ weather.emoji }}</span
              >{{ weather.label }}
            </button>
          </div>
        </div>

        <div class="de-field de-field--grow">
          <div class="de-label">地点</div>
          <div class="de-location">
            <el-input
              v-model="form.locationName"
              placeholder="例如：深圳湾公园"
            />
            <el-input v-model="form.address" placeholder="详细地址（可选）" />
          </div>
        </div>

        <div class="de-field de-field--tags">
          <div class="de-label">标签</div>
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
        </div>
      </div>

      <div class="de-editor">
        <MarkdownEditor
          v-model="form.content"
          :dark="isDark"
          :mention-provider="mentionProvider"
          :citation-provider="mentionProvider"
          :on-upload-image="uploadImage"
          placeholder="慢慢写，不用着急。支持 Markdown。"
        />
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.de-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  height: 100%;
  min-height: 0;
  padding: 24px 28px 48px;
}

.de-head {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
}

.de-head-main {
  display: flex;
  gap: 10px;
  align-items: baseline;
  min-width: 0;
}

.de-title {
  margin: 0;
  font-size: 20px;
  font-weight: 650;
  letter-spacing: -0.01em;
  color: var(--lr-ink);
}

.de-head-actions {
  display: flex;
  gap: 10px;
  align-items: center;
}

.de-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  padding: 16px;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
}

.de-title-input :deep(.el-input__wrapper) {
  box-shadow: none;
  background: transparent;
}

.de-title-input :deep(.el-input__inner) {
  height: 40px;
  font-size: 20px;
  font-weight: 650;
  color: var(--lr-ink);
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

.de-field--date {
  width: 150px;
}

.de-field--wide {
  flex: 0 1 auto;
}

.de-field--grow {
  flex: 1 1 320px;
  min-width: 240px;
}

.de-field--tags {
  width: 220px;
}

.de-location {
  display: flex;
  gap: 8px;
}

.de-label {
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-3);
}

/* 编辑区占满剩余高度，圆角与页面卡片一致（包内默认 4px 太锐） */
.de-editor {
  flex: 1;
  min-height: 0;
}

.de-editor :deep(.markdown-editor) {
  border-color: var(--lr-line-strong);
  border-radius: var(--lr-radius-sm);
  overflow: hidden;
}

.de-editor :deep(.editor-toolbar) {
  background: var(--lr-surface-2);
  border-bottom-color: var(--lr-line);
}

.de-editor :deep(.editor-toolbar button),
.de-editor :deep(.toolbar-btn) {
  color: var(--lr-ink-2);
}

.de-editor :deep(.editor-toolbar button:hover),
.de-editor :deep(.toolbar-btn:hover) {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
}

.de-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.de-chip {
  display: flex;
  gap: 5px;
  align-items: center;
  height: 30px;
  padding: 0 10px;
  font-size: 12px;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: var(--lr-surface-soft);
  border: 1px solid transparent;
  border-radius: 999px;
}

.de-chip.is-active {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
  border-color: rgb(79 70 229 / 25%);
}

@media (width <= 900px) {
  .de-location {
    flex-direction: column;
  }
}
</style>

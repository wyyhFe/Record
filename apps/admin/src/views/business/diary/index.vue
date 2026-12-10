<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate, visibilityLabel, moodLabel } from "@/utils/format";
import { markdownExcerpt } from "@/utils/markdown";
import { resolveImage } from "@/utils/image";
import { useTheme } from "@/composables/useTheme";
import LrPage from "@/components/lr/LrPage.vue";
import LrTable from "@/components/lr/LrTable.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import MarkdownPreview from "@/components/markdown-editor/MarkdownPreview.vue";
import {
  getAdminDiaries,
  getAdminDiaryDetail,
  deleteAdminDiary,
  getAdminTags,
  type TagVO
} from "@/api/admin";
import type { DiaryVO } from "@/api/diary";
import { useAdminList } from "@/composables/useAdminList";

defineOptions({ name: "DiaryManage" });

const router = useRouter();
const { isDark } = useTheme();

const {
  accountId,
  rows,
  total,
  current,
  size,
  loading,
  error,
  filters,
  load,
  search,
  reset,
  pageChange,
  sizeChange
} = useAdminList<DiaryVO>(getAdminDiaries, {
  keyword: "",
  visibility: ""
});

const tags = ref<TagVO[]>([]);
const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<DiaryVO | null>(null);

const tagMap = computed(() => {
  const map = new Map<string, TagVO>();
  tags.value.forEach(tag => map.set(String(tag.id), tag));
  return map;
});

async function loadTags() {
  if (!accountId.value) return;
  try {
    const { code, data } = await getAdminTags({
      accountId: accountId.value,
      moduleType: 1
    });
    if (code === 0) tags.value = data ?? [];
  } catch {
    tags.value = [];
  }
}

watch(accountId, loadTags, { immediate: true });

function tagsOf(row: any) {
  return (row.tagIds ?? [])
    .map(id => tagMap.value.get(String(id)))
    .filter(Boolean) as TagVO[];
}

async function openDetail(row: any) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    const { code, data } = await getAdminDiaryDetail(accountId.value, row.id);
    if (code === 0) detail.value = data;
  } finally {
    detailLoading.value = false;
  }
}

/** 编写走独立页面，跨账号模式由 accountId 查询参数带入 */
function openCreate() {
  if (!accountId.value) {
    message("请先选择账号", { type: "warning" });
    return;
  }
  router.push({ path: "/diary/edit", query: { accountId: accountId.value } });
}

function openEdit(row: any) {
  if (!accountId.value) return;
  router.push({
    path: "/diary/edit",
    query: { accountId: accountId.value, id: String(row.id) }
  });
}

async function remove(row: any) {
  const ok = await confirmAction(
    `删除《${row.title}》后将进入该账号的回收站。`,
    "删除日记",
    "删除"
  );
  if (!ok) return;
  const { code, message: msg } = await deleteAdminDiary(
    accountId.value,
    row.id
  );
  if (code === 0) {
    message("已移入回收站", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}
</script>

<template>
  <LrPage title="日记管理" accent="var(--lr-diary)">
    <section class="lr-surface">
      <LrTable :data="rows" :loading="loading" style="width: 100%">
        <template #toolbar>
          <LrAccountSelect v-model="accountId" />
          <el-input
            v-model="filters.keyword"
            placeholder="搜索标题或正文"
            clearable
            style="width: 220px"
            @keyup.enter="search"
          />
          <el-select
            v-model="filters.visibility"
            placeholder="可见范围"
            clearable
            style="width: 140px"
          >
            <el-option label="仅自己" :value="1" />
            <el-option label="共享" :value="2" />
            <el-option label="公开" :value="3" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="search"
            >查询</el-button
          >
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <span class="lr-toolbar-spacer" />
          <span class="lr-muted lr-num" style="font-size: 12px"
            >共 {{ total }} 条</span
          >
          <el-button
            v-perms="'diary:create'"
            type="primary"
            :icon="Plus"
            @click="openCreate"
          >
            写日记
          </el-button>
        </template>

        <template #empty>
          <LrEmpty
            title="没有匹配的日记"
            description="换一个关键词或可见范围试试；也可以先确认账号是否正确。"
          />
        </template>

        <el-table-column label="记录日期" width="118">
          <template #default="{ row }">
            <span class="lr-num">{{ formatDate(row.recordDate) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="日记" min-width="300">
          <template #default="{ row }">
            <div class="diary-cell" @click="openDetail(row)">
              <span class="diary-title">{{ row.title }}</span>
              <span class="diary-excerpt">{{
                markdownExcerpt(row.content, 120)
              }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="心情" width="86">
          <template #default="{ row }">
            <span class="lr-muted">{{ moodLabel(row.mood) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="可见" width="94">
          <template #default="{ row }">
            <span
              class="lr-chip"
              :style="{
                '--chip-color':
                  row.visibility === 3 ? '#0e9f6e' : 'var(--lr-ink-2)',
                '--chip-bg':
                  row.visibility === 3
                    ? 'rgb(14 159 110 / 10%)'
                    : 'var(--lr-surface-soft)'
              }"
            >
              {{ visibilityLabel(row.visibility) }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="标签" min-width="150">
          <template #default="{ row }">
            <div
              v-if="tagsOf(row).length"
              style="display: flex; flex-wrap: wrap; gap: 4px"
            >
              <span
                v-for="tag in tagsOf(row)"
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
            <span v-else class="lr-muted">—</span>
          </template>
        </el-table-column>

        <el-table-column label="互动" width="110">
          <template #default="{ row }">
            <span class="lr-muted lr-num" style="font-size: 12px">
              {{ row.likeCount ?? 0 }} 赞 · {{ row.commentCount ?? 0 }} 评
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="176" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">
              详情
            </el-button>
            <el-button
              v-perms="'diary:create'"
              link
              type="primary"
              @click="openEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-perms="'diary:delete'"
              link
              type="danger"
              @click="remove(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>

        <template #pagination>
          <el-pagination
            :current-page="current"
            :page-size="size"
            :total="total"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            background
            @current-change="pageChange"
            @size-change="sizeChange"
          />
        </template>
      </LrTable>

      <p
        v-if="error"
        style="padding: 0 16px 14px; font-size: 12px; color: var(--lr-danger)"
      >
        {{ error }}
      </p>
    </section>

    <el-drawer v-model="detailVisible" size="520px" title="日记详情">
      <div v-loading="detailLoading" style="min-height: 160px">
        <template v-if="detail">
          <h2
            style="
              margin: 0;
              font-size: 20px;
              font-weight: 650;
              letter-spacing: -0.01em;
            "
          >
            {{ detail.title }}
          </h2>
          <div class="lr-muted" style="margin-top: 8px; font-size: 12.5px">
            {{ formatDate(detail.recordDate) }} ·
            {{ visibilityLabel(detail.visibility) }}
            <template v-if="detail.locationName">
              · {{ detail.locationName }}</template
            >
          </div>
          <div
            style="display: flex; flex-wrap: wrap; gap: 4px; margin-top: 12px"
          >
            <span
              v-for="tag in (detail.tagIds ?? [])
                .map(id => tagMap.get(String(id)))
                .filter(Boolean) as TagVO[]"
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
          <div class="diary-content">
            <MarkdownPreview :content="detail.content" :dark="isDark" />
          </div>
          <div
            v-if="detail.mediaPaths?.length"
            style="
              display: grid;
              grid-template-columns: repeat(3, 1fr);
              gap: 8px;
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
              style="width: 100%; aspect-ratio: 1; border-radius: 10px"
            />
          </div>
        </template>
      </div>
    </el-drawer>
  </LrPage>
</template>

<style scoped lang="scss">
.diary-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
  cursor: pointer;
}

.diary-title {
  overflow: hidden;
  font-size: 13.5px;
  font-weight: 550;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.diary-cell:hover .diary-title {
  color: var(--lr-primary);
}

.diary-excerpt {
  display: -webkit-box;
  overflow: hidden;
  font-size: 12px;
  line-height: 1.55;
  color: var(--lr-ink-3);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 1;
}

.diary-content {
  padding-top: 16px;
  margin-top: 16px;
  color: var(--lr-ink);
  border-top: 1px solid var(--lr-line);
}

/* MarkdownPreview 自带阅读器留白，抽屉里收掉 */
.diary-content :deep(.markdown-preview) {
  padding: 0;
}
</style>

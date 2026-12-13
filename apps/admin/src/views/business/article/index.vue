<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { Plus } from "@element-plus/icons-vue";
import { useRouter } from "vue-router";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrPage from "@/components/lr/LrPage.vue";
import LrTable from "@/components/lr/LrTable.vue";
import LrDeleteButton from "@/components/lr/LrDeleteButton.vue";
import { resolveImage } from "@/utils/image";
import {
  deleteArticle,
  getArticleCategories,
  getArticleList,
  type ArticleCategoryVO,
  type ArticleVO
} from "@/api/article";

defineOptions({ name: "ArticleManage" });

const router = useRouter();

const rows = ref<ArticleVO[]>([]);
const total = ref(0);
const current = ref(1);
const size = ref(10);
const loading = ref(false);
const categories = ref<ArticleCategoryVO[]>([]);

const filter = reactive({
  keyword: "",
  categoryId: "" as string,
  published: "" as number | "",
  pinned: "" as number | ""
});

async function load(): Promise<void> {
  loading.value = true;
  try {
    const res = await getArticleList({
      current: current.value,
      size: size.value,
      keyword: filter.keyword || undefined,
      categoryId: filter.categoryId || undefined,
      published: filter.published === "" ? undefined : filter.published,
      pinned: filter.pinned === "" ? undefined : filter.pinned
    });
    rows.value = res.data?.list ?? [];
    total.value = res.data?.total ?? 0;
  } finally {
    loading.value = false;
  }
}

function search(): void {
  current.value = 1;
  void load();
}

function pageChange(page: number): void {
  current.value = page;
  void load();
}

async function remove(row: any): Promise<void> {
  const { code, message: msg } = await deleteArticle(row.id);
  if (code === 0) {
    message("文章已删除", { type: "success" });
    void load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}

function goCreate(): void {
  void router.push({ path: "/article/edit" });
}

function goEdit(row: any): void {
  void router.push({ path: "/article/edit", query: { id: row.id } });
}

onMounted(async () => {
  const cat = await getArticleCategories().catch(() => ({ data: [] }));
  categories.value = cat.data ?? [];
  void load();
});
</script>

<template>
  <LrPage>
    <LrTable
      :data="rows"
      :loading="loading"
      row-key="id"
      empty-title="还没有文章"
      empty-description="点右上角「写文章」，发布后才会出现在 H5 文章流。"
    >
      <template #toolbar>
        <el-input
          v-model="filter.keyword"
          clearable
          placeholder="搜索标题 / 摘要"
          style="width: 200px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-select
          v-model="filter.categoryId"
          clearable
          placeholder="全部分类"
          style="width: 130px"
          @change="search"
        >
          <el-option
            v-for="c in categories"
            :key="c.id"
            :label="c.name"
            :value="c.id"
          />
        </el-select>
        <el-select
          v-model="filter.published"
          clearable
          placeholder="全部状态"
          style="width: 130px"
          @change="search"
        >
          <el-option label="已发布" :value="1" />
          <el-option label="未发布" :value="0" />
        </el-select>
        <el-select
          v-model="filter.pinned"
          clearable
          placeholder="全部置顶"
          style="width: 130px"
          @change="search"
        >
          <el-option label="已置顶" :value="1" />
          <el-option label="未置顶" :value="0" />
        </el-select>
        <span class="lr-toolbar-spacer" />
        <el-button type="primary" :icon="Plus" @click="goCreate">
          写文章
        </el-button>
      </template>

      <el-table-column label="标题" min-width="260">
        <template #default="{ row }">
          <div class="cell-title">
            <el-image
              v-if="row.coverPath"
              :src="resolveImage(row.coverPath)"
              fit="cover"
              class="cell-cover"
              lazy
            />
            <div class="min-w-0">
              <p class="cell-title__text">{{ row.title }}</p>
              <p v-if="row.summary" class="cell-summary">
                {{ row.summary }}
              </p>
            </div>
          </div>
        </template>
      </el-table-column>

      <el-table-column label="分类" width="100">
        <template #default="{ row }">
          {{ row.categoryName || "未分类" }}
        </template>
      </el-table-column>

      <el-table-column label="状态" width="96" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.published === 1" type="success" effect="light"
            >已发布</el-tag
          >
          <el-tag v-else type="info" effect="plain">未发布</el-tag>
        </template>
      </el-table-column>

      <el-table-column label="置顶" width="80" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.pinned === 1" type="warning" effect="light"
            >置顶</el-tag
          >
          <span v-else class="lr-muted">—</span>
        </template>
      </el-table-column>

      <el-table-column
        label="浏览"
        prop="viewCount"
        width="80"
        align="center"
      />
      <el-table-column
        label="点赞"
        prop="likeCount"
        width="80"
        align="center"
      />
      <el-table-column
        label="评论"
        prop="commentCount"
        width="80"
        align="center"
      />

      <el-table-column label="操作" width="130" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="goEdit(row)">编辑</el-button>
          <LrDeleteButton title="删除这篇文章？" @confirm="remove(row)" />
        </template>
      </el-table-column>

      <template #pagination>
        <el-pagination
          :current-page="current"
          :page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          background
          @current-change="pageChange"
        />
      </template>
    </LrTable>
  </LrPage>
</template>

<style scoped lang="scss">
.cell-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.cell-cover {
  flex-shrink: 0;
  width: 52px;
  height: 40px;
  border-radius: 6px;
}

.cell-title__text {
  overflow: hidden;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cell-summary {
  overflow: hidden;
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>

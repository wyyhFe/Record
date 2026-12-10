<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { Plus, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { confirmAction } from "@/utils/confirm";
import { formatDate, visibilityLabel } from "@/utils/format";
import { markdownExcerpt } from "@/utils/markdown";
import { getDiaryList, deleteDiary, type DiaryVO } from "@/api/diary";
import { getTagList, type TagVO } from "@/api/tags";

defineOptions({ name: "MeDiary" });

const router = useRouter();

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

// 编写与详情都是独立页面，列表只负责跳转
function openCreate() {
  router.push("/me/diary/edit");
}

function openDetail(row: DiaryVO) {
  router.push(`/me/diary/detail/${row.id}`);
}

function openEdit(row: DiaryVO) {
  router.push({ path: "/me/diary/edit", query: { id: String(row.id) } });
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

@media (width <= 900px) {
  .diary-grid {
    grid-template-columns: 1fr;
  }
}
</style>

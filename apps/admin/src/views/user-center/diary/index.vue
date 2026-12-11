<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { Plus, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { confirmAction } from "@/utils/confirm";
import { visibilityLabel } from "@/utils/format";
import { markdownExcerpt } from "@/utils/markdown";
import LrTimeline from "@/components/lr/LrTimeline.vue";
import { getDiaryList, deleteDiary, type DiaryVO } from "@/api/diary";
import { getTagList, type TagVO } from "@/api/tags";

defineOptions({ name: "MeDiary" });

const router = useRouter();

const loading = ref(false);
const rows = ref<DiaryVO[]>([]);
const total = ref(0);
const current = ref(1);
const size = ref(20);
const keyword = ref("");

const tags = ref<TagVO[]>([]);
const tagMap = computed(() => {
  const map = new Map<string, TagVO>();
  tags.value.forEach(tag => map.set(String(tag.id), tag));
  return map;
});

/** 时间线按日记归属日期分组（后端已按 recordDate 倒序） */
const diaryDate = (item: any) => item.recordDate as string | undefined;

/** 时间线不做分页：首屏取一页，触底自动续拉下一页 */
const hasMore = computed(() => rows.value.length < total.value);

async function load(mode: "replace" | "append" = "replace") {
  loading.value = true;
  try {
    const { code, data } = await getDiaryList({
      current: current.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined
    });
    if (code === 0) {
      const list = data.list ?? [];
      rows.value = mode === "append" ? [...rows.value, ...list] : list;
      total.value = Number(data.total ?? 0);
      if (mode === "append") fillViewport();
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

function loadMore() {
  if (!hasMore.value || loading.value) return;
  current.value += 1;
  load("append");
}

// ============ 触底加载：哨兵进入视口即拉下一页 ============
const loadMoreRef = ref<HTMLElement | null>(null);
let observer: IntersectionObserver | null = null;

/** 追加一页后如果哨兵仍在视口内（内容没填满一屏），继续补下一页 */
async function fillViewport() {
  await nextTick();
  const el = loadMoreRef.value;
  if (!el) return;
  if (
    hasMore.value &&
    el.getBoundingClientRect().top < window.innerHeight + 240
  ) {
    loadMore();
  }
}

onMounted(async () => {
  await Promise.all([load(), loadTags()]);
  observer = new IntersectionObserver(
    entries => {
      if (entries[0]?.isIntersecting) loadMore();
    },
    { rootMargin: "240px 0px" }
  );
  if (loadMoreRef.value) observer.observe(loadMoreRef.value);
});

onBeforeUnmount(() => {
  observer?.disconnect();
  observer = null;
});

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
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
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

      <div v-else class="uc-card">
        <LrTimeline :items="rows" :date-of="diaryDate" accent="var(--lr-diary)">
          <template #item="{ item }">
            <article class="tl-card is-clickable" @click="openDetail(item)">
              <div class="tl-head">
                <span class="tl-title">{{ item.title }}</span>
                <span class="uc-pill">{{
                  visibilityLabel(item.visibility)
                }}</span>
              </div>
              <p class="tl-excerpt">{{ markdownExcerpt(item.content, 140) }}</p>
              <div v-if="item.mood || tagsOf(item).length" class="tl-meta">
                <span v-if="item.mood" class="diary-mood">{{ item.mood }}</span>
                <span
                  v-for="tag in tagsOf(item).slice(0, 3)"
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
              <div class="tl-actions">
                <el-button link type="primary" @click.stop="openEdit(item)">
                  编辑
                </el-button>
                <el-button link type="danger" @click.stop="remove(item)">
                  删除
                </el-button>
              </div>
            </article>
          </template>
        </LrTimeline>
      </div>

      <!-- 触底哨兵：进入视口即自动加载下一页，不做按钮点击 -->
      <div ref="loadMoreRef" class="diary-sentinel">
        <span v-if="loading">加载中…</span>
        <span v-else-if="!hasMore && rows.length > 0">已经到底了</span>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.diary-mood {
  font-size: 15px;
}

/* 触底加载的哨兵：无内容时只占一点高度，避免抖动 */
.diary-sentinel {
  padding: 12px 0 4px;
  font-size: 12px;
  color: var(--lr-ink-4);
  text-align: center;
}
</style>

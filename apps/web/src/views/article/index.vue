<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchArticleCategories, fetchArticleList } from '@/api/article'
import AppButton from '@/components/ui/AppButton.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import FilterTabs from '@/components/ui/FilterTabs.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import LoadMoreList from '@/components/ui/LoadMoreList.vue'
import ScrollTopFab from '@/components/ui/ScrollTopFab.vue'
import SkeletonList from '@/components/ui/SkeletonList.vue'
import { usePaging } from '@/composables/usePaging'
import { useAuthStore } from '@/stores/auth'
import type { ArticleCategoryItem, ArticleItem } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'
import { ossThumb } from '@/utils/oss'

const router = useRouter()
const authStore = useAuthStore()

const categories = ref<ArticleCategoryItem[]>([])
/** '' = 全部分类 */
const activeCategory = ref<string>('')

const paging = usePaging<ArticleItem>((page, size) =>
  fetchArticleList({
    current: page,
    size,
    categoryId: activeCategory.value || undefined
  })
)

function onCategoryChange(): void {
  paging.reset()
}

function goDetail(id: string): void {
  void router.push(`/articles/${id}`)
}

onMounted(async () => {
  const cats = await fetchArticleCategories().catch(() => [] as ArticleCategoryItem[])
  categories.value = cats
})
</script>

<template>
  <div class="page-shell--flat">
    <header class="mb-3 flex items-start justify-between gap-3">
      <div>
        <h1 class="text-display font-bold text-ink">文章</h1>
        <p class="mt-1 text-caption text-ink-3">知识沉淀与生活随笔</p>
      </div>
      <AppButton
        v-if="!authStore.isLoggedIn"
        size="small"
        variant="soft"
        @click="router.push({ name: 'login', query: { redirect: '/articles' } })"
      >
        登录
      </AppButton>
    </header>

    <FilterTabs
      v-if="categories.length > 0"
      v-model="activeCategory"
      class="mb-3"
      :options="[
        { label: '全部', value: '' },
        ...categories.map((c) => ({ label: c.name, value: c.id }))
      ]"
      @update:model-value="onCategoryChange"
    />

    <LoadMoreList
      :loading="paging.loading.value"
      :finished="paging.finished.value"
      :error="paging.error.value"
      :refreshing="paging.refreshing.value"
      :empty="paging.items.value.length === 0"
      @load="paging.loadMore"
      @refresh="paging.refresh"
    >
      <SkeletonList v-if="paging.loading.value && paging.items.value.length === 0" variant="image" :icon="false" :value="false" />
      <template #empty>
        <EmptyState
          emoji="📝"
          title="还没有文章"
          description="写下第一篇，慢慢沉淀"
        />
      </template>

      <div class="mt-3 flex flex-col gap-3">
        <article
          v-for="article in paging.items.value"
          :key="article.id"
          class="card card--hover"
          @click="goDetail(article.id)"
        >
          <div class="flex items-start gap-3">
            <div class="min-w-0 flex-1">
              <p class="flex items-center gap-1.5 text-caption text-ink-3">
                <span v-if="article.categoryName" class="rounded-soft bg-primary-soft px-1.5 py-0.5 text-meta text-primary">
                  {{ article.categoryName }}
                </span>
                <span
                  v-if="article.pinned === 1"
                  class="rounded-soft bg-checkin-soft px-1.5 py-0.5 text-meta text-checkin"
                >
                  置顶
                </span>
              </p>
              <h2 class="mt-1.5 line-clamp-2 text-body font-bold text-ink">
                {{ article.title }}
              </h2>
              <p v-if="article.summary" class="mt-1 line-clamp-2 text-caption text-ink-2">
                {{ article.summary }}
              </p>
            </div>
            <img
              v-if="article.coverPath"
              :src="ossThumb(article.coverPath, 320)"
              alt=""
              class="h-20 w-24 flex-shrink-0 rounded-small object-cover"
              loading="lazy"
              decoding="async"
            />
          </div>

          <div class="mt-2.5 flex items-center gap-4 text-meta text-ink-3">
            <span>{{ formatShortDateTime(article.publishedAt ?? article.createdAt) }}</span>
            <span class="flex items-center gap-1">
              <LineIcon name="eye" :size="15" />
              {{ article.viewCount ?? 0 }}
            </span>
            <span class="flex items-center gap-1">
              <LineIcon name="heart" :size="15" />
              {{ article.likeCount ?? 0 }}
            </span>
            <span class="flex items-center gap-1">
              <LineIcon name="comment" :size="15" />
              {{ article.commentCount ?? 0 }}
            </span>
          </div>
        </article>
      </div>
    </LoadMoreList>

    <ScrollTopFab />
  </div>
</template>

<style scoped>
/* 分类 tab 与卡片均复用全局 .card / .rounded-soft 设计 token */
</style>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showConfirmDialog, showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import {
  addArticleComment,
  deleteArticleComment,
  fetchArticleComments,
  fetchArticleDetail,
  toggleArticleLike
} from '@/api/article'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import ArticleMarkdown from '@/components/article/ArticleMarkdown.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { useAuthStore } from '@/stores/auth'
import type { ArticleComment, ArticleItem } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'
import { ossThumb } from '@/utils/oss'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const articleId = computed(() => String(route.params.id ?? ''))
const article = ref<ArticleItem | null>(null)
const comments = ref<ArticleComment[]>([])
const commentText = ref('')
const replyTo = ref<ArticleComment | null>(null)
const loading = ref(false)
const sending = ref(false)
const inputRef = ref<HTMLInputElement | null>(null)

/** 顶层评论（rootId 为空） */
const topComments = computed(() => comments.value.filter((c) => !c.rootId))
/** 按楼层根评论 ID 分组回复 */
const repliesByRoot = computed(() => {
  const map = new Map<string, ArticleComment[]>()
  for (const c of comments.value) {
    if (c.rootId) {
      const list = map.get(c.rootId) ?? []
      list.push(c)
      map.set(c.rootId, list)
    }
  }
  return map
})

function canDeleteComment(comment: ArticleComment): boolean {
  if (authStore.accountId === null) {
    return false
  }
  const uid = String(authStore.accountId)
  return (
    comment.userId === uid ||
    (article.value?.authorId != null && String(article.value.authorId) === uid)
  )
}

async function load(): Promise<void> {
  loading.value = true
  try {
    article.value = await fetchArticleDetail(articleId.value)
    comments.value = (await fetchArticleComments(articleId.value, 1, 50)).list ?? []
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onLike(): Promise<void> {
  if (!article.value) {
    return
  }
  if (!authStore.isLoggedIn) {
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  const prevLiked = article.value.liked ?? false
  const prevCount = article.value.likeCount ?? 0
  article.value.liked = !prevLiked
  article.value.likeCount = prevCount + (prevLiked ? -1 : 1)
  try {
    await toggleArticleLike(article.value.id)
  } catch (error) {
    article.value.liked = prevLiked
    article.value.likeCount = prevCount
    showFailToast(error instanceof ApiError ? error.message : '操作失败')
  }
}

function startReply(comment: ArticleComment): void {
  replyTo.value = comment
  inputRef.value?.focus()
}

function cancelReply(): void {
  replyTo.value = null
}

async function onComment(): Promise<void> {
  const text = commentText.value.trim()
  if (text.length === 0) {
    showFailToast('评论内容不能为空')
    return
  }
  sending.value = true
  try {
    await addArticleComment(articleId.value, {
      content: text,
      parentId: replyTo.value?.id
    })
    commentText.value = ''
    replyTo.value = null
    comments.value = (await fetchArticleComments(articleId.value, 1, 50)).list ?? []
    showSuccessToast('已评论')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '评论失败')
  } finally {
    sending.value = false
  }
}

async function onDeleteComment(comment: ArticleComment): Promise<void> {
  try {
    await showConfirmDialog({ title: '删除评论', message: '确定删除这条评论吗？' })
  } catch {
    return
  }
  try {
    await deleteArticleComment(comment.id)
    comments.value = comments.value.filter((c) => c.id !== comment.id)
    showSuccessToast('已删除')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar title="文章详情" />

    <van-loading v-if="loading && !article" class="py-16" vertical>加载中…</van-loading>

    <template v-else-if="article">
      <article class="card mt-2 overflow-hidden">
        <img
          v-if="article.coverPath"
          :src="ossThumb(article.coverPath, 1080)"
          alt=""
          class="h-48 w-full object-cover"
          loading="lazy"
          decoding="async"
        />

        <div class="p-[18px]">
          <div class="flex flex-wrap items-center gap-1.5 text-meta text-ink-3">
            <span
              v-if="article.categoryName"
              class="rounded-soft bg-primary-soft px-1.5 py-0.5 text-meta text-primary"
            >
              {{ article.categoryName }}
            </span>
            <span
              v-if="article.pinned === 1"
              class="rounded-soft bg-checkin-soft px-1.5 py-0.5 text-meta text-checkin"
            >
              置顶
            </span>
            <span>{{ formatShortDateTime(article.publishedAt ?? article.createdAt) }}</span>
          </div>

          <h1 class="mt-2.5 text-[20px] font-extrabold leading-snug tracking-tight text-ink">
            {{ article.title }}
          </h1>

          <div v-if="article.authorNickname" class="mt-3 flex items-center gap-2">
            <van-image
              round
              width="28"
              height="28"
              lazy-load
              :src="ossThumb(article.authorAvatar, 80) || ''"
              fit="cover"
            >
              <template #error>
                <span class="avatar-sm">{{ (article.authorNickname || '匿')[0] }}</span>
              </template>
            </van-image>
            <span class="text-caption font-bold text-ink-2">{{ article.authorNickname }}</span>
          </div>

          <div class="mt-4 border-t border-line pt-4">
            <ArticleMarkdown :text="article.content ?? ''" />
          </div>

          <!-- 点赞：发布即公开，登录后才能赞 -->
          <div class="mt-5 flex items-center gap-4 text-meta text-ink-3">
            <button
              type="button"
              class="pressable flex items-center gap-1.5"
              :class="{ 'liked': article.liked }"
              :aria-pressed="article.liked ?? false"
              @click="onLike"
            >
              <LineIcon :name="article.liked ? 'heartFill' : 'heart'" :size="16" />
              <span>{{ article.likeCount ?? 0 }}</span>
            </button>
            <span class="flex items-center gap-1.5">
              <LineIcon name="eye" :size="16" />
              {{ article.viewCount ?? 0 }}
            </span>
          </div>
        </div>
      </article>

      <!-- 评论区 -->
      <section class="card mt-3 p-4">
        <p class="text-body font-bold text-ink">评论 · {{ comments.length }}</p>

        <EmptyState v-if="comments.length === 0" emoji="💬" title="还没有评论" class="py-6" />

        <div v-else class="mt-1 flex flex-col">
          <div
            v-for="comment in topComments"
            :key="comment.id"
            class="comment-row border-b border-line py-3 last:border-b-0"
          >
            <div class="flex gap-2.5">
              <span class="avatar">{{ (comment.nickname || '匿')[0] }}</span>
              <div class="min-w-0 flex-1">
                <p class="text-caption font-bold text-ink">{{ comment.nickname || '匿名用户' }}</p>
                <p class="mt-1 text-[13px] leading-relaxed text-ink-2">{{ comment.content }}</p>
                <p class="mt-1 flex items-center gap-3 text-meta text-ink-4">
                  <span>{{ formatShortDateTime(comment.createdAt) }}</span>
                  <button
                    v-if="authStore.isLoggedIn"
                    type="button"
                    class="pressable"
                    @click="startReply(comment)"
                  >
                    回复
                  </button>
                  <button
                    v-if="canDeleteComment(comment)"
                    type="button"
                    class="pressable text-danger"
                    @click="onDeleteComment(comment)"
                  >
                    删除
                  </button>
                </p>

                <!-- 楼中楼回复 -->
                <div v-if="(repliesByRoot.get(comment.id) ?? []).length > 0" class="mt-2 flex flex-col gap-2">
                  <div
                    v-for="reply in repliesByRoot.get(comment.id) ?? []"
                    :key="reply.id"
                    class="rounded-medium bg-surface-soft p-2.5"
                  >
                    <p class="text-caption font-bold text-ink">
                      {{ reply.nickname || '匿名用户' }}
                      <span v-if="reply.replyNickname" class="font-normal text-ink-3">
                        回复 @{{ reply.replyNickname }}
                      </span>
                    </p>
                    <p class="mt-0.5 text-[13px] leading-relaxed text-ink-2">{{ reply.content }}</p>
                    <p class="mt-1 flex items-center gap-3 text-meta text-ink-4">
                      <span>{{ formatShortDateTime(reply.createdAt) }}</span>
                      <button
                        v-if="authStore.isLoggedIn"
                        type="button"
                        class="pressable"
                        @click="startReply(reply)"
                      >
                        回复
                      </button>
                      <button
                        v-if="canDeleteComment(reply)"
                        type="button"
                        class="pressable text-danger"
                        @click="onDeleteComment(reply)"
                      >
                        删除
                      </button>
                    </p>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 访客：登录后才能评论 -->
        <div v-if="!authStore.isLoggedIn" class="mt-3 flex items-center justify-between gap-3 rounded-medium bg-surface-soft p-3">
          <p class="text-caption text-ink-3">登录后可以点赞和评论</p>
          <AppButton size="small" @click="router.push({ name: 'login', query: { redirect: route.fullPath } })">
            登录
          </AppButton>
        </div>

        <!-- 回复目标提示 -->
        <div v-else-if="replyTo" class="mt-3 flex items-center gap-2 rounded-medium bg-surface-soft px-3 py-2 text-caption text-ink-3">
          <span>回复 @{{ replyTo.nickname || '匿名用户' }}</span>
          <button type="button" class="ml-auto pressable text-ink-4" @click="cancelReply">
            取消
          </button>
        </div>

        <!-- 底部评论输入 -->
        <div v-if="authStore.isLoggedIn" class="mt-3 flex h-11 items-center rounded-large bg-surface-soft pl-4 pr-1">
          <input
            ref="inputRef"
            v-model="commentText"
            class="min-w-0 flex-1 bg-transparent text-[13px] outline-none placeholder:text-ink-4"
            :placeholder="replyTo ? `回复 @${replyTo.nickname || '匿名用户'}…` : '写评论…'"
            maxlength="200"
            @keyup.enter="onComment"
          />
          <AppButton
            size="small"
            class="!rounded-full !px-3.5"
            :loading="sending"
            :disabled="commentText.trim().length === 0"
            @click="onComment"
          >
            发送
          </AppButton>
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.avatar {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  font-size: 13px;
  color: var(--color-primary);
  background: var(--color-primary-soft);
  border-radius: 50%;
}

.avatar-sm {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  font-size: 12px;
  color: var(--color-primary);
  background: var(--color-primary-soft);
  border-radius: 50%;
}

.liked {
  color: var(--color-danger);
}
</style>

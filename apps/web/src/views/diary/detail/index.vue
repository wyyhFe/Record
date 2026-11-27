<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showConfirmDialog, showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import {
  addComment,
  deleteDiary,
  fetchComments,
  fetchDiaryDetail,
  fetchPublicDiaryDetail,
  toggleLike
} from '@/api/diary'
import { ApiError } from '@/api/request'
import { fetchUserTags } from '@/api/tag'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import TagChip from '@/components/ui/TagChip.vue'
import { useAuthStore } from '@/stores/auth'
import type { DiaryComment, DiaryItem, TagItem } from '@/types/domain'
import { formatDate } from '@/utils/format'
import { ossUrl } from '@/utils/oss'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

/** 位置胶囊占位（不做跳转，仅展示） */
function noop(): void {}

const diaryId = computed(() => String(route.params.id ?? ''))
const diary = ref<DiaryItem | null>(null)
const comments = ref<DiaryComment[]>([])
const commentText = ref('')
const loading = ref(false)
const sending = ref(false)
const tagNameMap = ref<Record<string, string>>({})

const isOwner = computed(
  () => diary.value !== null && authStore.accountId !== null && diary.value.authorId === authStore.accountId
)

const metaParts = computed(() => {
  if (!diary.value) {
    return ''
  }
  const parts = [formatDate(new Date(diary.value.recordDate))]
  if (diary.value.weather) {
    parts.push(diary.value.weather)
  }
  if (diary.value.mood) {
    parts.push(diary.value.mood)
  }
  return parts.join(' · ')
})

/** 位置单独展示（长地址不与日期/天气/心情挤一行） */
const locationLine = computed(() => diary.value?.locationName ?? '')

const mediaPaths = computed(() => diary.value?.mediaPaths ?? [])
const diaryTagIds = computed(() => diary.value?.tagIds ?? [])
const diaryTags = computed(() =>
  diaryTagIds.value.map((id) => ({ id, name: tagNameMap.value[id] ?? '' })).filter((t) => t.name))
const singleMedia = computed(() => mediaPaths.value.length === 1)

async function load(): Promise<void> {
  loading.value = true
  try {
    diary.value = await fetchDiaryDetail(diaryId.value).catch(() => fetchPublicDiaryDetail(diaryId.value))
    comments.value = (await fetchComments(diaryId.value, 1, 50)).list ?? []
    const userTags = await fetchUserTags(1).catch(() => [] as TagItem[])
    tagNameMap.value = Object.fromEntries(userTags.map((tag) => [String(tag.id), tag.name]))
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onLike(): Promise<void> {
  if (!diary.value) {
    return
  }
  try {
    await toggleLike(diary.value.id)
    diary.value.likeCount += 1
    showSuccessToast('已点赞')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '操作失败')
  }
}

async function onComment(): Promise<void> {
  const text = commentText.value.trim()
  if (text.length === 0) {
    showFailToast('评论内容不能为空')
    return
  }
  sending.value = true
  try {
    await addComment(diaryId.value, { content: text })
    commentText.value = ''
    comments.value = (await fetchComments(diaryId.value, 1, 50)).list ?? []
    showSuccessToast('已评论')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '评论失败')
  } finally {
    sending.value = false
  }
}

async function onDelete(): Promise<void> {
  if (!isOwner.value) {
    return
  }
  try {
    await showConfirmDialog({ title: '删除日记', message: '删除后可到回收站恢复' })
  } catch {
    return
  }
  try {
    await deleteDiary(diaryId.value)
    showSuccessToast('已移入回收站')
    await router.replace('/diary')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败')
  }
}

function goEdit(): void {
  void router.push({ path: '/diary/edit', query: { id: diaryId.value } })
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar :title="diary?.recordDate ?? '日记详情'">
      <template v-if="isOwner" #right>
        <button type="button" class="topbtn" @click="goEdit">
          <LineIcon name="edit" :size="18" />
        </button>
        <button type="button" class="topbtn topbtn--danger ml-2" @click="onDelete">
          <LineIcon name="trash" :size="18" />
        </button>
      </template>
    </AppNavbar>

    <van-loading v-if="loading && !diary" class="py-16" vertical>加载中…</van-loading>

    <template v-else-if="diary">
      <!-- 渐变 hero -->
      <div class="card--hero relative mt-2 overflow-hidden">
        <span class="hero-circle" aria-hidden="true" />
        <p class="relative z-10 text-meta text-white/85">{{ metaParts }}</p>
        <p class="relative z-10 mt-3 text-[22px] font-extrabold leading-snug tracking-tight">
          {{ diary.title || '无题' }}
        </p>
        <button
          v-if="locationLine"
          type="button"
          class="loc-pill relative z-10 mt-3"
          @click="noop"
        >
          <span class="loc-ic">📍</span>
          <span class="loc-text">{{ locationLine }}</span>
        </button>
        <p class="relative z-10 mt-3 flex gap-4 text-meta text-white/80">
          <span class="flex items-center gap-1">
            <LineIcon name="eye" :size="15" />
            {{ diary.viewCount ?? 0 }}
          </span>
          <span class="flex items-center gap-1">
            <LineIcon name="heartFill" :size="15" />
            {{ diary.likeCount }}
          </span>
          <span class="flex items-center gap-1">
            <LineIcon name="comment" :size="15" />
            {{ comments.length }}
          </span>
        </p>
      </div>

      <!-- 正文 -->
      <article class="card mt-3 p-[18px]">
        <p class="whitespace-pre-wrap text-[14px] leading-[1.95] text-[#33343C]">{{ diary.content }}</p>

        <div v-if="mediaPaths.length > 0" class="mt-4">
          <img
            v-if="singleMedia"
            :src="ossUrl(mediaPaths[0])"
            alt=""
            class="h-[150px] w-full rounded-small object-cover"
          />
          <div v-else-if="mediaPaths.length === 2" class="grid grid-cols-2 gap-2">
            <img
              v-for="path in mediaPaths"
              :key="path"
              :src="ossUrl(path)"
              alt=""
              class="aspect-square w-full rounded-small object-cover"
            />
          </div>
          <div v-else class="grid grid-cols-3 gap-2">
            <img
              v-for="path in mediaPaths"
              :key="path"
              :src="ossUrl(path)"
              alt=""
              class="aspect-square w-full rounded-small object-cover"
            />
          </div>
        </div>

        <div v-if="diaryTags.length > 0" class="mt-4 flex flex-wrap gap-1.5">
          <TagChip v-for="tag in diaryTags" :key="tag.id" :name="tag.name" />
        </div>
      </article>

      <!-- 操作栏 -->
      <div class="acts card mt-3">
        <button type="button" class="act act--like" @click="onLike">
          <LineIcon name="heartFill" :size="19" />
          {{ diary.likeCount }}
        </button>
        <span class="act">
          <LineIcon name="comment" :size="19" />
          {{ comments.length }}
        </span>
        <span class="act">
          <LineIcon name="send" :size="19" />
          分享
        </span>
      </div>

      <!-- 评论 -->
      <section class="card mt-3 p-4">
        <p class="text-body font-bold text-ink">评论 · {{ comments.length }}</p>
        <EmptyState v-if="comments.length === 0" emoji="💬" title="还没有评论" class="py-6" />
        <div v-else class="mt-1 flex flex-col">
          <div
            v-for="comment in comments"
            :key="comment.id"
            class="comment-row flex gap-2.5 py-3"
          >
            <span class="avatar">{{ (comment.nickname || '匿')[0] }}</span>
            <div class="min-w-0 flex-1">
              <p class="text-caption font-bold text-ink">{{ comment.nickname || '匿名用户' }}</p>
              <p class="mt-1 text-[13px] leading-relaxed text-ink-2">{{ comment.content }}</p>
              <p class="mt-1 text-meta text-ink-4">{{ formatDate(new Date(comment.createdAt)) }}</p>
            </div>
          </div>
        </div>
      </section>

      <div class="action-bar">
        <div class="flex h-11 flex-1 items-center rounded-large bg-surface-soft px-4">
          <input
            v-model="commentText"
            class="w-full bg-transparent text-[13px] outline-none placeholder:text-ink-4"
            placeholder="写评论…"
            maxlength="200"
            @keyup.enter="onComment"
          />
        </div>
        <AppButton size="small" :loading="sending" @click="onComment">发送</AppButton>
      </div>
    </template>
  </div>
</template>

<style scoped>
.hero-circle {
  position: absolute;
  top: -40px;
  right: -40px;
  width: 160px;
  height: 160px;
  background: rgb(255 255 255 / 13%);
  border-radius: 50%;
}

.topbtn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: var(--color-primary);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  box-shadow: 0 2px 8px rgb(26 26 34 / 5%);
  cursor: pointer;
}

.topbtn--danger {
  color: var(--color-danger);
  border-color: rgb(239 68 68 / 25%);
}

.loc-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 100%;
  padding: 5px 11px;
  background: rgb(255 255 255 / 16%);
  border-radius: 999px;
  cursor: default;
}

.loc-ic {
  flex-shrink: 0;
  font-size: 12px;
}

.loc-text {
  overflow: hidden;
  font-size: 12px;
  color: rgb(255 255 255 / 92%);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.acts {
  display: flex;
  align-items: center;
  justify-content: space-around;
  padding: 12px 0;
}

.act {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-3);
}

.act--like {
  color: var(--color-danger);
}

.act--like :deep(svg) {
  fill: var(--color-danger);
}

.avatar {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  font-size: 15px;
  font-weight: 700;
  color: var(--color-primary);
  background: var(--tint-indigo);
  border-radius: 50%;
}

.comment-row + .comment-row {
  border-top: 1px solid var(--color-surface-soft);
}
</style>

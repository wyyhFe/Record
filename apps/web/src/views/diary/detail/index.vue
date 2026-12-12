<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { showConfirmDialog, showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'
import { useClipboard } from '@vueuse/core'

import {
  addComment,
  deleteComment,
  deleteDiary,
  fetchComments,
  fetchDiaryDetail,
  fetchPublicDiaryDetail,
  toggleLike
} from '@/api/diary'
import { ApiError } from '@/api/request'
import { fetchUserTags } from '@/api/tag'
import AiMarkdown from '@/components/ai/AiMarkdown.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import TagChip from '@/components/ui/TagChip.vue'
import { useAuthStore } from '@/stores/auth'
import type { DiaryComment, DiaryItem, TagItem } from '@/types/domain'
import { formatDate } from '@/utils/format'
import { ossThumb, ossUrl } from '@/utils/oss'
import { previewImages } from '@/utils/preview'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
/** legacy 回退：内网 http（非安全上下文）下 navigator.clipboard 不可用时仍能复制 */
const { copy, copied } = useClipboard({ legacy: true })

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

/** 当前登录用户能否删除某条评论：评论发布者本人 或 日记贴主 */
function canDeleteComment(comment: DiaryComment): boolean {
  if (authStore.accountId === null) {
    return false
  }
  const uid = String(authStore.accountId)
  return comment.userId === uid || (diary.value?.authorId != null && String(diary.value.authorId) === uid)
}

/** 删除评论（贴主或评论者本人） */
async function onDeleteComment(comment: DiaryComment): Promise<void> {
  try {
    await showConfirmDialog({ title: '删除评论', message: '确定删除这条评论吗？' })
  } catch {
    return
  }
  try {
    await deleteComment(comment.id)
    comments.value = comments.value.filter((c) => c.id !== comment.id)
    showSuccessToast('已删除')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败')
  }
}

/** 位置单独展示（长地址不与日期/天气/心情挤一行） */
const locationLine = computed(() => diary.value?.locationName ?? '')

const mediaPaths = computed(() => diary.value?.mediaPaths ?? [])
const diaryTagIds = computed(() => diary.value?.tagIds ?? [])
const diaryTags = computed(() =>
  diaryTagIds.value.map((id) => ({ id, name: tagNameMap.value[id] ?? '' })).filter((t) => t.name))
const singleMedia = computed(() => mediaPaths.value.length === 1)

/** 正文折叠：默认 3 行，展开后封顶 10 行内部滚动（内容不足 3 行时不显示按钮） */
const contentExpanded = ref(false)
const contentOverflow = ref(false)

function measureContentOverflow(): void {
  const el = document.querySelector<HTMLElement>('.diary-content')
  contentOverflow.value = el ? el.scrollHeight > el.clientHeight + 2 : false
}

/** 点图看大图：正文里放缩略图省流量，预览时才按原图加载 */
function openMedia(index: number): void {
  previewImages(
    mediaPaths.value.map((path) => ossUrl(path)),
    index
  )
}

async function load(): Promise<void> {
  loading.value = true
  try {
    if (authStore.isLoggedIn) {
      diary.value = await fetchDiaryDetail(diaryId.value).catch(() => fetchPublicDiaryDetail(diaryId.value))
      comments.value = (await fetchComments(diaryId.value, 1, 50)).list ?? []
      const userTags = await fetchUserTags(1).catch(() => [] as TagItem[])
      tagNameMap.value = Object.fromEntries(userTags.map((tag) => [String(tag.id), tag.name]))
    } else {
      // 访客：只读公开日记，不调任何需要登录的接口
      diary.value = await fetchPublicDiaryDetail(diaryId.value)
    }
    // 正文渲染后测量是否超出折叠高度（DOM 更新完才有真实 scrollHeight）
    await nextTick()
    measureContentOverflow()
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
  if (!authStore.isLoggedIn) {
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  // 乐观更新：本地先翻转，失败回滚
  const prevLiked = diary.value.liked ?? false
  const prevCount = diary.value.likeCount
  diary.value.liked = !prevLiked
  diary.value.likeCount = prevCount + (prevLiked ? -1 : 1)
  try {
    await toggleLike(diary.value.id)
  } catch (error) {
    diary.value.liked = prevLiked
    diary.value.likeCount = prevCount
    showFailToast(error instanceof ApiError ? error.message : '操作失败')
  }
}

/** 分享：优先系统分享面板，否则复制链接 */
async function onShare(): Promise<void> {
  const url = `${location.origin}/diary/detail/${diaryId.value}`
  if (typeof navigator.share === 'function') {
    try {
      await navigator.share({ title: diary.value?.title || '日记分享', url })
    } catch {
      // 用户取消分享面板不算错误
    }
    return
  }
  await copy(url)
  if (copied.value) {
    showSuccessToast('链接已复制')
  } else {
    showFailToast('复制失败，请手动复制地址')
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
      <!-- 日记纸质暖色 hero（区别于全局 primary 渐变，编辑感/日记本风格） -->
      <div class="diary-hero relative mt-2 overflow-hidden">
        <span class="hero-blob hero-blob--a" aria-hidden="true" />
        <span class="hero-blob hero-blob--b" aria-hidden="true" />
        <!-- hero 右上角：点赞切换 + 分享 -->
        <div class="hero-acts relative z-20">
          <button
            type="button"
            class="hero-act"
            :class="{ 'hero-act--liked': diary.liked }"
            :aria-pressed="diary.liked ?? false"
            @click="onLike"
          >
            <LineIcon :name="diary.liked ? 'heartFill' : 'heart'" :size="17" />
            <span class="hero-act-num">{{ diary.likeCount }}</span>
          </button>
          <button type="button" class="hero-act" aria-label="分享" @click="onShare">
            <LineIcon name="share" :size="17" />
          </button>
        </div>
        <div class="relative z-10 flex flex-wrap items-center gap-1.5 pr-20">
          <span class="meta-chip">{{ formatDate(new Date(diary.recordDate)) }}</span>
          <span v-if="diary.weather" class="meta-chip">{{ diary.weather }}</span>
          <span v-if="diary.mood" class="meta-chip">{{ diary.mood }}</span>
        </div>
        <p class="relative z-10 mt-3 text-[22px] font-extrabold leading-snug tracking-tight text-ink">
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
        <p class="relative z-10 mt-3 flex gap-4 text-meta text-ink-3">
          <span class="flex items-center gap-1">
            <LineIcon name="eye" :size="15" />
            {{ diary.viewCount ?? 0 }}
          </span>
          <span class="flex items-center gap-1">
            <LineIcon name="comment" :size="15" />
            {{ comments.length }}
          </span>
        </p>
      </div>

      <!-- 正文：markdown 渲染（AI 草稿/润写会带 **加粗**、列表等标记，按富文本展示）；
           默认折叠 3 行，展开后封顶 10 行内部滚动 -->
      <article class="card mt-3 p-[18px]">
        <AiMarkdown
          class="diary-content"
          :class="contentOverflow ? (contentExpanded ? 'diary-content--expanded' : 'diary-content--clamped') : ''"
          :text="diary.content"
        />
        <button
          v-if="contentOverflow"
          type="button"
          class="content-toggle pressable"
          @click="contentExpanded = !contentExpanded"
        >
          {{ contentExpanded ? '收起' : '展开全文' }}
        </button>

        <div v-if="mediaPaths.length > 0" class="mt-4">
          <img
            v-if="singleMedia"
            :src="ossThumb(mediaPaths[0], 720)"
            alt=""
            class="h-[150px] w-full cursor-pointer rounded-small object-cover"
            loading="lazy"
            decoding="async"
            @click="openMedia(0)"
          />
          <div v-else-if="mediaPaths.length === 2" class="grid grid-cols-2 gap-2">
            <img
              v-for="(path, index) in mediaPaths"
              :key="path"
              :src="ossThumb(path, 720)"
              alt=""
              class="aspect-square w-full cursor-pointer rounded-small object-cover"
              loading="lazy"
              decoding="async"
              @click="openMedia(index)"
            />
          </div>
          <div v-else class="grid grid-cols-3 gap-2">
            <img
              v-for="(path, index) in mediaPaths"
              :key="path"
              :src="ossThumb(path, 720)"
              alt=""
              class="aspect-square w-full cursor-pointer rounded-small object-cover"
              loading="lazy"
              decoding="async"
              @click="openMedia(index)"
            />
          </div>
        </div>

        <div v-if="diaryTags.length > 0" class="mt-4 flex flex-wrap gap-1.5">
          <TagChip v-for="tag in diaryTags" :key="tag.id" :name="tag.name" />
        </div>
      </article>

      <!-- 评论（登录后可见） -->
      <template v-if="authStore.isLoggedIn">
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
            <button
              v-if="canDeleteComment(comment)"
              type="button"
              class="comment-del"
              aria-label="删除评论"
              @click="onDeleteComment(comment)"
            >
              <LineIcon name="trash" :size="15" />
            </button>
          </div>
        </div>
      </section>

      <!-- 底部互动栏：评论输入 + 发送（点赞/分享移至 hero 右上角） -->
      <div class="action-bar">
        <div class="flex h-11 min-w-0 flex-1 items-center rounded-large bg-surface-soft pl-4 pr-1">
          <input
            v-model="commentText"
            class="min-w-0 flex-1 bg-transparent text-[13px] outline-none placeholder:text-ink-4"
            placeholder="写评论…"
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
      </div>
      </template>

      <!-- 访客：公开日记只读，登录后才能点赞/评论 -->
      <div v-else class="card mt-3 flex items-center justify-between gap-3 p-4">
        <p class="text-caption text-ink-3">登录后可以点赞、评论和收藏自己的生活</p>
        <AppButton size="small" @click="router.push({ name: 'login', query: { redirect: route.fullPath } })">
          登录
        </AppButton>
      </div>
    </template>
  </div>
</template>

<style scoped>
/* 正文排版：对齐原纯文本样式（AI 富文本与手写纯文本统一观感）。
   white-space 交给 AiMarkdown 自身（markdown 块级渲染不能 pre-wrap） */
.diary-content {
  font-size: 14px;
  line-height: 1.95;
  color: #33343c;
}

/* 折叠态：3 行封顶（27.3px/行），底部渐隐暗示有更多内容 */
.diary-content--clamped {
  max-height: 82px;
  overflow: hidden;
  mask-image: linear-gradient(to bottom, #000 65%, transparent 100%);
  -webkit-mask-image: linear-gradient(to bottom, #000 65%, transparent 100%);
}

/* 展开态：10 行封顶，超出内部滚动 */
.diary-content--expanded {
  max-height: 273px;
  overflow-y: auto;
  overscroll-behavior: contain;
}

.content-toggle {
  margin-top: 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-primary);
  background: none;
  border: none;
  cursor: pointer;
}

.diary-hero {
  padding: 18px;
  background: linear-gradient(150deg, #fff7ed 0%, #fdeee9 48%, #fdf2f8 100%);
  border: 1px solid rgb(251 146 60 / 14%);
  border-radius: var(--radius-xlarge);
  box-shadow: var(--shadow-card);
}

.hero-blob {
  position: absolute;
  border-radius: 50%;
}

.hero-blob--a {
  top: -48px;
  right: -36px;
  width: 150px;
  height: 150px;
  background: rgb(251 146 60 / 10%);
}

.hero-blob--b {
  bottom: -56px;
  left: -30px;
  width: 120px;
  height: 120px;
  background: rgb(236 72 153 / 8%);
}

.meta-chip {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-ink-2);
  background: rgb(255 255 255 / 72%);
  border: 1px solid rgb(251 146 60 / 14%);
  border-radius: 999px;
  backdrop-filter: blur(2px);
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
  background: rgb(255 255 255 / 78%);
  border: 1px solid rgb(251 146 60 / 16%);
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
  color: var(--color-ink-2);
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* hero 右上角互动按钮（点赞/分享） */
.hero-acts {
  position: absolute;
  top: 14px;
  right: 14px;
  display: flex;
  gap: 8px;
}

.hero-act {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 6px 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-ink-3);
  background: rgb(255 255 255 / 78%);
  border: 1px solid rgb(251 146 60 / 18%);
  border-radius: 999px;
  box-shadow: 0 2px 8px rgb(26 26 34 / 6%);
  cursor: pointer;
  transition: transform 0.15s ease;
}

.hero-act:active {
  transform: scale(0.92);
}

.hero-act--liked {
  color: var(--color-danger);
  border-color: rgb(239 68 68 / 25%);
  background: rgb(255 228 230 / 92%);
}

.hero-act--liked :deep(svg) {
  fill: var(--color-danger);
}

.hero-act-num {
  line-height: 1;
}

.bar-act {
  position: relative;
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  color: var(--color-ink-3);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: var(--radius-medium);
  box-shadow: 0 2px 8px rgb(26 26 34 / 5%);
  cursor: pointer;
  transition: transform 0.15s ease;
}

.bar-act:active {
  transform: scale(0.92);
}

.bar-act--liked {
  color: var(--color-danger);
  border-color: rgb(239 68 68 / 25%);
  background: var(--tint-rose);
}

.bar-act--liked :deep(svg) {
  fill: var(--color-danger);
}

.bar-act-num {
  position: absolute;
  top: -6px;
  right: -6px;
  min-width: 18px;
  padding: 1px 5px;
  font-size: 10px;
  font-weight: 700;
  line-height: 14px;
  color: #fff;
  text-align: center;
  background: var(--color-danger);
  border-radius: 999px;
}

/* 评论行删除按钮 */
.comment-del {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  align-self: center;
  width: 30px;
  height: 30px;
  color: var(--color-ink-4);
  background: transparent;
  border: none;
  border-radius: var(--radius-small);
  cursor: pointer;
}

.comment-del:active {
  color: var(--color-danger);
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
 
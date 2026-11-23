<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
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
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppSectionRow from '@/components/ui/AppSectionRow.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import TagChip from '@/components/ui/TagChip.vue'
import { useAuthStore } from '@/stores/auth'
import type { DiaryComment, DiaryItem, TagItem } from '@/types/domain'
import { formatDate } from '@/utils/format'
import { confirmAction } from '@/utils/dialog'
import { ossUrl } from '@/utils/oss'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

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
  if (diary.value.locationName) {
    parts.push(diary.value.locationName)
  }
  return parts.join(' · ')
})

const mediaPaths = computed(() => diary.value?.mediaPaths ?? [])
const diaryTagIds = computed(() => diary.value?.tagIds ?? [])
const diaryTags = computed(() =>
  diaryTagIds.value.map((id) => ({ id, name: tagNameMap.value[id] ?? '' })).filter((t) => t.name)
)

async function load(): Promise<void> {
  loading.value = true
  try {
    diary.value = await fetchDiaryDetail(diaryId.value).catch(() => fetchPublicDiaryDetail(diaryId.value))
    comments.value = (await fetchComments(diaryId.value, 1, 50)).list ?? []
    const userTags = await fetchUserTags(1).catch(() => [] as TagItem[])
    tagNameMap.value = Object.fromEntries(userTags.map((tag) => [String(tag.id), tag.name]))
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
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
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '操作失败')
  }
}

async function onComment(): Promise<void> {
  const text = commentText.value.trim()
  if (text.length === 0) {
    ElMessage('评论内容不能为空')
    return
  }
  sending.value = true
  try {
    await addComment(diaryId.value, { content: text })
    commentText.value = ''
    comments.value = (await fetchComments(diaryId.value, 1, 50)).list ?? []
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '评论失败')
  } finally {
    sending.value = false
  }
}

async function onDelete(): Promise<void> {
  if (!isOwner.value) {
    return
  }
  if (!(await confirmAction({ title: '删除日记', message: '确定删除这篇日记吗？删除后可到回收站恢复。', danger: true }))) {
    return
  }
  try {
    await deleteDiary(diaryId.value)
    await router.replace('/diary')
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '删除失败')
  }
}

function goEdit(): void {
  void router.push({ path: '/diary/edit', query: { id: diaryId.value } })
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="diary?.recordDate ?? '日记详情'" :sub="metaParts">
      <template v-if="isOwner">
        <el-button plain @click="goEdit">编辑</el-button>
        <el-button type="danger" plain @click="onDelete">删除</el-button>
      </template>
    </AppPageHead>

    <p v-if="loading && !diary" class="py-16 text-center text-caption text-ink-3">加载中…</p>

    <template v-else-if="diary">
      <!-- 渐变 hero -->
      <div class="card--hero">
        <p class="text-title font-extrabold tracking-tight text-white">
          {{ diary.title || '无题' }}
        </p>
        <p class="mt-2 flex gap-4 text-meta text-white/80">
          <span class="flex items-center gap-1"><LineIcon name="eye" :size="14" />{{ diary.viewCount ?? 0 }}</span>
          <span class="flex items-center gap-1"><LineIcon name="heartFill" :size="14" />{{ diary.likeCount }}</span>
          <span class="flex items-center gap-1"><LineIcon name="comment" :size="14" />{{ comments.length }}</span>
          <el-button v-if="!isOwner" type="primary" class="ml-auto" size="small" @click="onLike">
            👍 点赞
          </el-button>
        </p>
      </div>

      <!-- 正文 -->
      <AppCard class="mt-4">
        <p class="whitespace-pre-wrap text-body leading-[1.95] text-ink-2">{{ diary.content }}</p>

        <div v-if="mediaPaths.length > 0" class="mt-4 grid grid-cols-3 gap-2">
          <img
            v-for="path in mediaPaths"
            :key="path"
            :src="ossUrl(path)"
            alt=""
            class="aspect-square w-full rounded-small object-cover"
          />
        </div>

        <div v-if="diaryTags.length > 0" class="mt-4 flex flex-wrap gap-1.5">
          <TagChip v-for="tag in diaryTags" :key="tag.id" :name="tag.name" />
        </div>
      </AppCard>

      <!-- 评论 -->
      <AppCard class="mt-4">
        <AppSectionRow :title="`评论 · ${comments.length}`" />
        <AppEmpty v-if="comments.length === 0" text="还没有评论" icon="💬" />
        <div v-else class="flex flex-col">
          <div v-for="comment in comments" :key="comment.id" class="flex gap-2.5 border-b border-surface-soft py-3 last:border-b-0">
            <AppTintBox>{{ (comment.nickname || '匿')[0] }}</AppTintBox>
            <div class="min-w-0 flex-1">
              <p class="text-caption font-bold text-ink">{{ comment.nickname || '匿名用户' }}</p>
              <p class="mt-1 text-body leading-relaxed text-ink-2">{{ comment.content }}</p>
              <p class="mt-1 text-meta text-ink-4">{{ formatDate(new Date(comment.createdAt)) }}</p>
            </div>
          </div>
        </div>

        <div class="mt-4 flex gap-3">
          <el-input v-model="commentText" class="flex-1" placeholder="写评论…" :maxlength="200" @keyup.enter="onComment" />
          <el-button type="primary" :loading="sending" @click="onComment">发送</el-button>
        </div>
      </AppCard>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { fetchUserPublicDiaries } from '@/api/diary'
import { ApiError } from '@/api/request'
import { fetchPublicUserProfile } from '@/api/user'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import type { DiaryItem, PublicUserProfile } from '@/types/domain'
import { formatRelativeDate } from '@/utils/format'
import { ossUrl } from '@/utils/oss'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const accountId = String(route.params.id ?? '')

const profile = ref<PublicUserProfile | null>(null)
const diaries = ref<DiaryItem[]>([])
const loading = ref(false)

const initials = computed(() => (profile.value?.nickname || '?').slice(0, 1))

async function load(): Promise<void> {
  loading.value = true
  try {
    const [user, page] = await Promise.all([
      fetchPublicUserProfile(accountId),
      fetchUserPublicDiaries(accountId)
    ])
    profile.value = user
    diaries.value = page.list ?? []
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function onFollow(): void {
  ElMessage('关注功能开发中')
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'TA 的主页'" sub="看看 TA 记录的生活">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <AppEmpty v-if="loading" text="加载中…" icon="⏳" />

    <template v-else-if="profile">
      <!-- 渐变 hero -->
      <AppCard variant="hero" class="mb-4">
        <div class="flex items-center gap-3.5">
          <span class="avatar-lg">{{ initials }}</span>
          <div class="min-w-0">
            <p class="truncate text-[19px] font-extrabold">{{ profile.nickname }}</p>
            <p v-if="profile.signature" class="mt-1 text-meta leading-relaxed text-white/80">
              {{ profile.signature }}
            </p>
            <span class="mt-2 inline-block rounded-lg bg-white/20 px-2 py-1 text-meta font-bold">
              公开 {{ profile.publicDiaryCount }} 篇
            </span>
          </div>
        </div>
        <div class="mt-5 flex justify-around">
          <div class="flex flex-col items-center gap-1">
            <span class="text-[18px] font-extrabold">{{ profile.publicDiaryCount }}</span>
            <span class="text-meta text-white/80">公开日记</span>
          </div>
          <div class="flex flex-col items-center gap-1">
            <span class="text-[18px] font-extrabold">—</span>
            <span class="text-meta text-white/80">获赞</span>
          </div>
          <div class="flex flex-col items-center gap-1">
            <span class="text-[18px] font-extrabold">—</span>
            <span class="text-meta text-white/80">粉丝</span>
          </div>
        </div>
      </AppCard>

      <el-button type="primary" block class="mb-4" @click="onFollow">＋ 关注</el-button>

      <div class="flex items-center justify-between">
        <p class="text-body font-bold text-ink">TA 的日记</p>
        <span class="text-meta text-ink-3">共 {{ diaries.length }} 篇</span>
      </div>

      <AppEmpty v-if="diaries.length === 0" text="还没有公开日记" icon="📔" />

      <div v-else class="mt-3 grid grid-c3 gap-3">
        <AppCard
          v-for="diary in diaries"
          :key="diary.id"
          class="flex flex-col"
          @click="router.push(`/diary/detail/${diary.id}`)"
        >
          <div class="flex items-center gap-2">
            <AppTintBox tone="indigo">{{ initials }}</AppTintBox>
            <p class="truncate text-caption font-bold text-ink">{{ profile.nickname }}</p>
            <span class="ml-auto text-meta text-ink-3">{{ formatRelativeDate(diary.recordDate) }}</span>
          </div>
          <p class="mt-2 text-body font-semibold text-ink">{{ diary.title }}</p>
          <p class="mt-1 text-caption text-ink-2 ellipsis-2">{{ diary.content }}</p>
          <div v-if="diary.mediaPaths.length > 0" class="mt-2.5 flex gap-1.5">
            <img
              v-for="path in diary.mediaPaths.slice(0, 3)"
              :key="path"
              :src="ossUrl(path)"
              alt=""
              class="h-20 flex-1 rounded-small object-cover"
            />
          </div>
          <div class="mt-2.5 flex items-center gap-4 text-meta text-ink-3">
            <span class="flex items-center gap-1">❤ {{ diary.likeCount }}</span>
            <span class="flex items-center gap-1">💬 {{ diary.commentCount }}</span>
          </div>
        </AppCard>
      </div>
    </template>
  </div>
</template>

<style scoped>
.avatar-lg {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  font-size: 28px;
  font-weight: 800;
  color: #fff;
  background: rgb(255 255 255 / 20%);
  border: 2px solid rgb(255 255 255 / 40%);
  border-radius: 50%;
}
</style>

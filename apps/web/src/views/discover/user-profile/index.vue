<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { fetchUserPublicDiaries } from '@/api/diary'
import { ApiError } from '@/api/request'
import { fetchPublicUserProfile } from '@/api/user'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { DiaryItem, PublicUserProfile } from '@/types/domain'
import { formatRelativeDate } from '@/utils/format'
import { ossThumb } from '@/utils/oss'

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
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="TA 的主页" />

    <van-loading v-if="loading" class="py-16" vertical>加载中…</van-loading>

    <template v-else-if="profile">
      <!-- 渐变 hero -->
      <div class="card--hero mt-3">
        <div class="flex items-center gap-3.5">
          <van-image round width="64" height="64" lazy-load :src="ossThumb(profile.avatarPath, 160) || ''" fit="cover">
            <template #error>
              <div
                class="flex h-16 w-16 items-center justify-center rounded-full border-2 border-white/40 bg-white/20 text-[28px] font-extrabold"
              >
                {{ initials }}
              </div>
            </template>
          </van-image>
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
      </div>

      <div class="mt-3">
        <AppButton block @click="showSuccessToast('已关注')">
          <template #icon><LineIcon name="plus" :size="16" /></template>
          关注
        </AppButton>
      </div>

      <div class="mt-4 flex items-center justify-between">
        <p class="text-body font-bold text-ink">TA 的日记</p>
        <span class="text-meta text-ink-3">共 {{ diaries.length }} 篇</span>
      </div>

      <EmptyState v-if="diaries.length === 0" emoji="📖" title="还没有公开日记" />

      <div v-else class="mt-3 flex flex-col gap-3 pb-8">
        <article
          v-for="diary in diaries"
          :key="diary.id"
          class="card card--hover"
          @click="router.push(`/diary/detail/${diary.id}`)"
        >
          <div class="flex items-center gap-2">
            <span class="tint-box">{{ initials }}</span>
            <p class="truncate text-caption font-bold text-ink">{{ profile.nickname }}</p>
            <span class="ml-auto text-meta text-ink-3">{{ formatRelativeDate(diary.recordDate) }}</span>
          </div>
          <p class="mt-2 text-body font-semibold text-ink">{{ diary.title }}</p>
          <p class="mt-1 text-caption text-ink-2 ellipsis-2">{{ diary.content }}</p>
          <div v-if="diary.mediaPaths.length > 0" class="mt-2.5 flex gap-1.5">
            <img
              v-for="path in diary.mediaPaths.slice(0, 3)"
              :key="path"
              :src="ossThumb(path, 480)"
              alt=""
              class="h-20 flex-1 rounded-small object-cover"
              loading="lazy"
              decoding="async"
            />
          </div>
          <div class="mt-2.5 flex items-center gap-4 text-meta text-ink-3">
            <span class="flex items-center gap-1">
              <LineIcon name="heartFill" :size="16" />
              {{ diary.likeCount }}
            </span>
            <span class="flex items-center gap-1">
              <LineIcon name="comment" :size="16" />
              {{ diary.commentCount }}
            </span>
          </div>
        </article>
      </div>
    </template>
  </div>
</template>

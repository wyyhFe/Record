<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'

import { deleteMemorialDay, fetchMemorialDays } from '@/api/memorial'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import SkeletonList from '@/components/ui/SkeletonList.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { Id, MemorialDay } from '@/types/domain'
import { confirmAction } from '@/utils/dialog'

const router = useRouter()

const items = ref<MemorialDay[]>([])
const loading = ref(false)

/** 距离下一次纪念日的天数（annualRepeat 按年循环） */
function daysUntil(item: MemorialDay): number {
  const target = new Date(`${item.memorialDate}T00:00:00`)
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  let next = target
  if (item.annualRepeat) {
    next = new Date(today.getFullYear(), target.getMonth(), target.getDate())
    if (next.getTime() < today.getTime()) {
      next = new Date(today.getFullYear() + 1, target.getMonth(), target.getDate())
    }
  }
  return Math.round((next.getTime() - today.getTime()) / 86400000)
}

const sorted = computed(() =>
  [...items.value].sort((a, b) => (a.memorialDate < b.memorialDate ? -1 : 1))
)

const nextItem = computed(() => {
  if (items.value.length === 0) {
    return null
  }
  const withDays = items.value
    .map((item) => ({ item, days: daysUntil(item) }))
    .sort((a, b) => a.days - b.days)
  return withDays[0]
})

const tones = ['rose', 'indigo', 'green', 'amber'] as const

function toneOf(index: number): string {
  return tones[index % tones.length]
}

function daysLabel(days: number): string {
  if (days === 0) {
    return '就是今天'
  }
  return `${Math.abs(days)} 天${days < 0 ? '前' : '后'}`
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchMemorialDays()
    items.value = page.list ?? []
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onDelete(id: Id): Promise<void> {
  const ok = await confirmAction({
    title: '删除纪念日',
    message: '删除后不可恢复，确定删除？',
    confirmText: '删除',
    danger: true
  })
  if (!ok) {
    return
  }
  try {
    await deleteMemorialDay(id)
    showSuccessToast('已删除')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="纪念日">
      <template #right>
        <AppButton size="small" @click="router.push('/memorial/edit')">
          <template #icon><LineIcon name="plus" :size="16" /></template>
          新增
        </AppButton>
      </template>
    </AppNavbar>

    <SkeletonList v-if="loading && items.length === 0" variant="row" />

    <EmptyState
      v-else-if="items.length === 0"
      emoji="💝"
      title="还没有纪念日"
      description="记下那些不想忘记的日子"
      action-text="新建纪念日"
      @action="router.push('/memorial/edit')"
    />

    <template v-else>
      <!-- 下一个纪念日 hero -->
      <div class="card--hero mt-3">
        <p class="text-meta text-white/80">下一个纪念日</p>
        <p class="mt-1 text-[22px] font-extrabold">{{ nextItem?.item.title }}</p>
        <p class="mt-2 text-[13px] text-white/80">
          每年的 {{ nextItem?.item.memorialDate }}
        </p>
        <div class="mt-3 flex items-baseline gap-2">
          <span class="text-[40px] font-extrabold leading-none tracking-tight">
            {{ Math.abs(nextItem?.days ?? 0) }}
          </span>
          <span class="text-[13px] text-white/80">{{ daysLabel(nextItem?.days ?? 0) }}</span>
        </div>
      </div>

      <!-- 列表 -->
      <div class="mt-3 flex flex-col gap-3 pb-8">
        <article
          v-for="(item, index) in sorted"
          :key="item.id"
          class="card flex items-center gap-3.5"
        >
          <span class="tint-box tint-box--lg" :class="`tint--${toneOf(index)}`">💝</span>
          <div class="min-w-0 flex-1">
            <p class="truncate text-body font-bold text-ink">{{ item.title }}</p>
            <p class="mt-0.5 truncate text-meta text-ink-3">
              {{ item.type || '纪念日' }} · {{ item.memorialDate }}
              <span v-if="item.annualRepeat"> · 每年</span>
            </p>
            <p v-if="item.remark" class="mt-0.5 text-meta ellipsis-2 text-ink-3">
              {{ item.remark }}
            </p>
          </div>
          <div class="flex flex-col items-end gap-2">
            <span class="days-chip">{{ daysLabel(daysUntil(item)) }}</span>
            <div class="flex gap-1.5">
              <button
                type="button"
                class="mini-ghost"
                @click="router.push(`/memorial/edit?id=${item.id}`)"
              >
                编辑
              </button>
              <button type="button" class="mini-ghost mini-ghost--danger" @click="onDelete(item.id)">
                删除
              </button>
            </div>
          </div>
        </article>
      </div>
    </template>
  </div>
</template>

<style scoped>
.days-chip {
  padding: 6px 10px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-primary);
  white-space: nowrap;
  background: #eef0ff;
  border-radius: 10px;
}

.mini-ghost {
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-ink-2);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 8px;
  cursor: pointer;
}

.mini-ghost--danger {
  color: var(--color-danger);
  border-color: rgb(239 68 68 / 25%);
}
</style>

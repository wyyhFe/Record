<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { deleteMemorialDay, fetchMemorialDays } from '@/api/memorial'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import Sparkles from '@/components/inspira/sparkles/Sparkles.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import type { Id, MemorialDay } from '@/types/domain'
import { confirmAction } from '@/utils/dialog'
import { ElMessage } from 'element-plus'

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
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onDelete(id: Id): Promise<void> {
  if (!(await confirmAction({ title: '删除纪念日', message: '删除后不可恢复，确定删除？', danger: true }))) {
    return
  }
  try {
    await deleteMemorialDay(id)
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '删除失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'纪念日'" sub="记下那些不想忘记的日子">
      <el-button type="primary" @click="router.push('/memorial/edit')">＋ 新增</el-button>
    </AppPageHead>

    <template v-if="items.length > 0">
      <!-- 下一个纪念日 hero -->
      <AppCard variant="hero" class="mb-4 hero-wrap">
        <Sparkles class="memorial-sparkles" :particle-color="'rgba(255,255,255,0.55)'" :min-size="1" :max-size="2" :speed="2" :particle-density="14" />
        <p class="text-meta text-white/80">下一个纪念日</p>
        <p class="mt-1 text-[22px] font-extrabold">{{ nextItem?.item.title }}</p>
        <p class="mt-2 text-[13px] text-white/80">每年的 {{ nextItem?.item.memorialDate }}</p>
        <div class="mt-3 flex items-baseline gap-2">
          <span class="text-[40px] font-extrabold leading-none tracking-tight">
            {{ Math.abs(nextItem?.days ?? 0) }}
          </span>
          <span class="text-[13px] text-white/80">{{ daysLabel(nextItem?.days ?? 0) }}</span>
        </div>
      </AppCard>

      <!-- 列表 -->
      <div class="grid grid-c2 gap-3">
        <AppCard
          v-for="(item, index) in sorted"
          :key="item.id"
          class="flex items-center gap-3.5"
        >
          <AppTintBox :tone="toneOf(index) as 'rose' | 'indigo' | 'green' | 'amber'" :size="56">💝</AppTintBox>
          <div class="min-w-0 flex-1">
            <p class="truncate text-body font-bold text-ink">{{ item.title }}</p>
            <p class="mt-0.5 truncate text-meta text-ink-3">
              {{ item.type || '纪念日' }} · {{ item.memorialDate }}
              <span v-if="item.annualRepeat"> · 每年</span>
            </p>
            <p v-if="item.remark" class="mt-0.5 text-meta ellipsis-2 text-ink-3">{{ item.remark }}</p>
          </div>
          <div class="flex flex-col items-end gap-2">
            <span class="days-chip">{{ daysLabel(daysUntil(item)) }}</span>
            <div class="flex gap-1.5">
              <button type="button" class="mini-ghost" @click="router.push(`/memorial/edit?id=${item.id}`)">
                编辑
              </button>
              <button type="button" class="mini-ghost mini-ghost--danger" @click="onDelete(item.id)">
                删除
              </button>
            </div>
          </div>
        </AppCard>
      </div>
    </template>

    <AppEmpty v-else-if="loading" text="加载中…" icon="⏳" />
    <AppEmpty v-else text="还没有纪念日，点击右上角新建一个" icon="💝" />
  </div>
</template>

<style scoped>
.hero-wrap {
  position: relative;
  overflow: hidden;
}

.memorial-sparkles {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.5;
}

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

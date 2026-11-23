<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import { deleteDiary, fetchDiaryList } from '@/api/diary'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppSectionRow from '@/components/ui/AppSectionRow.vue'
import { useAsyncTask } from '@/composables/useAsyncTask'
import { Visibility, VISIBILITY_LABELS } from '@/constants/enums'
import type { DiaryItem } from '@/types/domain'
import { formatMonthDay, formatRelativeDate } from '@/utils/format'
import { confirmAction } from '@/utils/dialog'
import { ElMessage } from 'element-plus'
import Timeline from '@/components/inspira/timeline/Timeline.vue'
import MorphingTabs from '@/components/inspira/morphing-tabs/MorphingTabs.vue'

const router = useRouter()

const keyword = ref('')
const visibility = ref<number | undefined>(undefined)
const diaries = ref<DiaryItem[]>([])
const total = ref(0)
const loaded = ref(false)

const segments = [
  { label: '全部', value: 0 },
  { label: '公开', value: Visibility.PUBLIC },
  { label: '共享', value: Visibility.SHARED },
  { label: '私密', value: Visibility.PRIVATE }
]

/** 统计卡（本月已写/公开/共享/私密） */
const stats = ref({ total: 0, pub: 0, shared: 0, pri: 0 })

const { loading: _loading, run: load } = useAsyncTask(async () => {
  const result = await fetchDiaryList({
    current: 1,
    size: 50,
    keyword: keyword.value.trim() || undefined,
    visibility: visibility.value
  })
  diaries.value = result.list ?? []
  total.value = result.total
  stats.value = {
    total: result.total,
    pub: diaries.value.filter((d) => d.visibility === Visibility.PUBLIC).length,
    shared: diaries.value.filter((d) => d.visibility === Visibility.SHARED).length,
    pri: diaries.value.filter((d) => d.visibility === Visibility.PRIVATE).length
  }
  loaded.value = true
})

const visibilityLabel = computed(() => {
  if (visibility.value === undefined) return '全部'
  return segments.find(s => s.value === visibility.value)?.label ?? '全部'
})

function onSegmentChange(label: string): void {
  const seg = segments.find(s => s.label === label)
  visibility.value = seg ? (seg.value === 0 ? undefined : seg.value) : undefined
  void load()
}

function onSearch(): void {
  void load()
}

function visibilityBadge(value: number): 'primary' | 'success' | 'danger' {
  return value === Visibility.PRIVATE ? 'danger' : value === Visibility.SHARED ? 'primary' : 'success'
}

function goEdit(id: string): void {
  void router.push(`/diary/edit?id=${id}`)
}

async function goDelete(item: DiaryItem): Promise<void> {
  if (!(await confirmAction({ title: '删除日记', message: `确定删除日记《${item.title}》吗？删除后可在回收站恢复。`, danger: true }))) {
    return
  }
  try {
    await deleteDiary(item.id)
    await load()
  } catch (error) {
    ElMessage(error instanceof Error ? error.message : '删除失败')
  }
}

void load()
</script>

<template>
  <div class="page-shell">
    <AppPageHead title="日记" :sub="`共 ${total} 篇 · 好好收藏`">
      <MorphingTabs
        :tabs="segments.map(s => s.label)"
        :active-tab="visibilityLabel"
        @update:active-tab="onSegmentChange"
        class="diary-segments"
      />
      <el-input
        v-model="keyword"
        class="w-[180px]"
        placeholder="搜索日记…"
        clearable
        @keyup.enter="onSearch"
      />
      <el-button type="primary" @click="router.push('/diary/edit')">+ 写日记</el-button>
    </AppPageHead>

    <!-- 统计 -->
    <div class="grid grid-c4">
      <AppCard><div class="text-meta text-ink-3">本月已写</div><div class="mt-1.5 text-display font-extrabold text-ink">{{ stats.total }} 篇</div></AppCard>
      <AppCard><div class="text-meta text-ink-3">公开</div><div class="mt-1.5 text-display font-extrabold text-ink">{{ stats.pub }} 篇</div></AppCard>
      <AppCard><div class="text-meta text-ink-3">共享</div><div class="mt-1.5 text-display font-extrabold text-ink">{{ stats.shared }} 篇</div></AppCard>
      <AppCard><div class="text-meta text-ink-3">私密</div><div class="mt-1.5 text-display font-extrabold text-ink">{{ stats.pri }} 篇</div></AppCard>
    </div>

    <!-- 列表表 -->
    <AppCard class="mt-4">
      <AppSectionRow title="最近日记">
        <span class="text-caption text-ink-3">共 {{ total }} 篇</span>
      </AppSectionRow>
      <AppEmpty v-if="loaded && diaries.length === 0" text="还没有日记，写一篇吧" />
      <Timeline
        v-else
        :items="diaries.map(d => ({ id: String(d.id), label: formatMonthDay(d.recordDate) + ' · ' + formatRelativeDate(d.recordDate) }))"
        class="mt-2"
      >
        <template v-for="d in diaries" #[String(d.id)]>
          <div class="diary-tl-card" @click="goEdit(d.id)">
            <div class="diary-tl-head">
              <span class="diary-tl-title">{{ d.title || '（无标题）' }}</span>
              <el-tag :type="visibilityBadge(d.visibility)" size="small" effect="light" round>
                {{ VISIBILITY_LABELS[d.visibility] || '私密' }}
              </el-tag>
              <el-tag v-if="d.mood" type="primary" size="small" effect="plain" round>{{ d.mood }}</el-tag>
            </div>
            <p class="diary-tl-content">{{ d.content.replace(/\s+/g, ' ').trim() }}</p>
            <div class="diary-tl-foot">
              <span v-if="d.mediaPaths?.length" class="text-caption text-ink-3">📷 {{ d.mediaPaths.length }} 张</span>
              <span v-if="d.tagIds?.length" class="text-caption text-ink-3">{{ d.tagIds.length }} 个标签</span>
              <span class="spacer" />
              <el-button type="primary" link size="small" @click.stop="goEdit(d.id)">编辑</el-button>
              <el-button type="danger" link size="small" @click.stop="goDelete(d as any)">删除</el-button>
            </div>
          </div>
        </template>
      </Timeline>
    </AppCard>
  </div>
</template>

<style scoped>
.diary-tl-card {
  cursor: pointer;
  padding: 14px 18px;
  border-radius: 12px;
  border: 1px solid var(--color-line);
  background: var(--color-surface);
  transition: box-shadow .18s, border-color .18s;
}
.diary-tl-card:hover {
  border-color: var(--color-line-strong);
  box-shadow: 0 4px 16px rgb(79 70 229 / 8%);
}
.diary-tl-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.diary-tl-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-ink);
}
.diary-tl-content {
  margin: 6px 0 8px;
  color: var(--color-ink-3);
  font-size: 13px;
  line-height: 1.55;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.diary-tl-foot {
  display: flex;
  align-items: center;
  gap: 12px;
}
.diary-tl-foot .spacer { flex: 1; }
</style>

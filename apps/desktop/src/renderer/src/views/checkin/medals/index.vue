<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchMedals } from '@/api/checkin'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import type { Medal } from '@/types/domain'
import { ElMessage } from 'element-plus'

const router = useRouter()

const MEDAL_CATEGORY_LABELS: Record<string, string> = {
  STREAK: '连续',
  TOTAL: '累计',
  TIME: '时间',
  SPECIAL: '特别'
}

const tabOptions = [
  { label: '全部', value: 'all' },
  { label: '已获得', value: 'unlocked' },
  { label: '未获得', value: 'locked' }
]

const activeTab = ref<string>('all')
const medals = ref<Medal[]>([])
const loading = ref(false)

const unlockedCount = computed(() => medals.value.filter((item) => item.unlocked).length)
const visibleMedals = computed(() => {
  if (activeTab.value === 'unlocked') {
    return medals.value.filter((item) => item.unlocked)
  }
  if (activeTab.value === 'locked') {
    return medals.value.filter((item) => !item.unlocked)
  }
  return medals.value
})
const progress = computed(() =>
  medals.value.length > 0 ? Math.round((unlockedCount.value / medals.value.length) * 100) : 0
)

async function load(): Promise<void> {
  loading.value = true
  try {
    medals.value = await fetchMedals()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'我的勋章'" sub="每一枚都是坚持的见证">
      <el-button plain @click="router.push('/checkin')">返回打卡</el-button>
    </AppPageHead>

    <el-segmented
      :model-value="activeTab"
      :options="tabOptions.map((s) => ({ label: s.label, value: s.value }))"
      class="mb-4"
      @change="(v: any) => (activeTab = String(v))"
    />

    <AppCard class="mb-4 flex items-center gap-3">
      <span class="text-body font-semibold text-ink">
        已收集 <b class="text-primary">{{ unlockedCount }}</b> / {{ medals.length }} 枚勋章
      </span>
      <div class="ml-auto h-2 w-28 overflow-hidden rounded-full bg-surface-soft">
        <div
          class="h-full rounded-full"
          :style="{ width: `${progress}%`, background: 'var(--primary-gradient)' }"
        />
      </div>
      <span class="text-caption font-bold text-primary">{{ progress }}%</span>
    </AppCard>

    <AppEmpty v-if="loading" text="加载中…" icon="⏳" />
    <AppEmpty v-else-if="visibleMedals.length === 0" :text="activeTab === 'unlocked' ? '还没有获得的勋章' : '没有未获得的勋章'" icon="🎖️" />

    <div v-else class="grid grid-cols-4 gap-3">
      <article
        v-for="medal in visibleMedals"
        :key="medal.id"
        class="medal-card"
        :class="{ 'medal-card--locked': !medal.unlocked }"
      >
        <span class="medal-icon" :class="medal.unlocked ? 'medal-icon--on' : 'medal-icon--lock'">
          {{ medal.unlocked ? medal.icon : '🔒' }}
        </span>
        <p class="text-caption font-bold text-ink">{{ medal.name }}</p>
        <p class="text-meta text-ink-3">{{ MEDAL_CATEGORY_LABELS[medal.category] ?? medal.category }}</p>
        <p class="ellipsis-2 text-meta text-ink-3">{{ medal.description }}</p>
      </article>
    </div>
  </div>
</template>

<style scoped>
.medal-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 16px 8px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.medal-card--locked {
  opacity: 0.55;
}

.medal-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 60px;
  height: 60px;
  margin-bottom: 4px;
  font-size: 28px;
  border-radius: 50%;
}

.medal-icon--on {
  background: linear-gradient(135deg, #eef0ff, #c7d2fe);
}

.medal-icon--lock {
  background: #f1f2f6;
  filter: grayscale(1);
}
</style>

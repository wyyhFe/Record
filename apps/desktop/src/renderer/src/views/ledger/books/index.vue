<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { createBook, fetchBooks } from '@/api/books'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import AppTintBox from '@/components/ui/AppTintBox.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { LedgerBook } from '@/types/domain'
import { formatAmount } from '@/utils/format'
import { ElMessage } from 'element-plus'

const books = ref<LedgerBook[]>([])
const loading = ref(false)
const creating = ref(false)
const submitting = ref(false)
const newName = ref('')
const newDescription = ref('')

const totalExpense = computed(() =>
  books.value.reduce((sum, book) => sum + (book.monthExpense ?? 0), 0)
)
const totalCount = computed(() => books.value.reduce((sum, book) => sum + (book.entryCount ?? 0), 0))
const totalLabel = computed(() => `共 ${books.value.length} 个账本 · ${totalCount.value} 笔记录`)

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchBooks({ current: 1, size: 100 })
    books.value = page.list ?? []
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onCreate(): Promise<void> {
  if (newName.value.trim().length === 0) {
    ElMessage('请输入账本名称')
    return
  }
  submitting.value = true
  try {
    await createBook({
      name: newName.value.trim(),
      description: newDescription.value.trim() || undefined
    })
    creating.value = false
    newName.value = ''
    newDescription.value = ''
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '创建失败')
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead title="账本管理" :sub="totalLabel">
      <el-button type="primary" @click="creating = true">+ 新建账本</el-button>
    </AppPageHead>

    <!-- hero -->
    <AppCard variant="hero" class="mb-4">
      <div class="text-meta text-white/80">全部账本 · 本月总支出</div>
      <div class="mt-1 text-display font-extrabold text-white">¥ {{ formatAmount(totalExpense, true) }}</div>
      <div class="mt-1 text-meta text-white/70">{{ totalLabel }}</div>
    </AppCard>

    <div v-if="loading && books.length === 0" class="py-10 text-center text-caption text-ink-3">加载中…</div>

    <AppEmpty v-else-if="books.length === 0" text="还没有账本，创建一个开始记录收支" icon="📒" />

    <div v-else class="grid grid-c3">
      <AppCard v-for="(book, index) in books" :key="book.id" class="flex items-center gap-3.5">
        <AppTintBox tone="indigo"><LineIcon name="book" :size="22" /></AppTintBox>
        <div class="min-w-0 flex-1">
          <p class="truncate text-body font-bold text-ink">{{ book.name }}</p>
          <p class="mt-0.5 truncate text-meta text-ink-3">
            {{ book.entryCount ?? 0 }} 笔 · 本月 ¥{{ formatAmount(book.monthExpense, true) }}
          </p>
        </div>
        <div class="text-right">
          <p class="text-body font-extrabold text-ink">¥{{ formatAmount(book.monthExpense, true) }}</p>
          <p v-if="index === 0" class="mt-0.5 text-caption font-semibold text-primary">默认账本</p>
        </div>
      </AppCard>

      <button
        type="button"
        class="addbook"
        @click="creating = true"
      >
        <LineIcon name="plus" :size="18" />
        新建账本
      </button>
    </div>

    <!-- 新建弹窗 -->
    <el-dialog
      v-model="creating"
      title="新建账本"
      width="420px"
    >
      <div class="flex flex-col gap-3">
        <el-input v-model="newName" :maxlength="30" placeholder="账本名称（如：日常、旅行）" />
        <el-input v-model="newDescription" :maxlength="60" placeholder="描述（选填）" />
      </div>
      <template #footer>
        <el-button @click="creating = false">取消</el-button>
        <el-button type="primary" :disabled="submitting" @click="onCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.addbook {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 96px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-3);
  background: none;
  border: 1.5px dashed var(--color-line-strong);
  border-radius: var(--radius-large);
  cursor: pointer;
}

.addbook:hover {
  color: var(--color-primary);
  border-color: var(--color-primary);
}
</style>

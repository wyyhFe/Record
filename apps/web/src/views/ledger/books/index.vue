<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import { createBook, fetchBooks } from '@/api/books'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import SkeletonList from '@/components/ui/SkeletonList.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { formatAmount } from '@/utils/format'
import type { LedgerBook } from '@/types/domain'

const books = ref<LedgerBook[]>([])
const loading = ref(false)
const creating = ref(false)
const submitting = ref(false)
const newName = ref('')
const newDescription = ref('')

const tones = ['a', 'b', 'c'] as const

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
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onCreate(): Promise<void> {
  if (newName.value.trim().length === 0) {
    showFailToast('请输入账本名称')
    return
  }
  submitting.value = true
  try {
    await createBook({
      name: newName.value.trim(),
      description: newDescription.value.trim() || undefined
    })
    showSuccessToast('账本已创建')
    creating.value = false
    newName.value = ''
    newDescription.value = ''
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '创建失败')
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="账本管理" />

    <div class="card--hero mt-3">
      <p class="text-meta text-white/80">全部账本 · 本月总支出</p>
      <p class="mt-1 text-[30px] font-extrabold tracking-tight">¥ {{ formatAmount(totalExpense, true) }}</p>
      <p class="mt-1 text-meta text-white/70">{{ totalLabel }}</p>
    </div>

    <SkeletonList v-if="loading && books.length === 0" variant="row" />

    <EmptyState
      v-else-if="books.length === 0"
      emoji="📚"
      title="还没有账本"
      description="创建一个账本，开始记录收支"
      action-text="新建账本"
      @action="creating = true"
    />

    <div v-else class="mt-3 flex flex-col gap-3">
      <article v-for="(book, index) in books" :key="book.id" class="card flex items-center gap-3.5">
        <span class="tint-box tint-box--lg" :class="`tint--${tones[index % tones.length]}`">
          <LineIcon name="book" :size="22" />
        </span>
        <div class="min-w-0 flex-1">
          <p class="truncate text-body font-bold text-ink">{{ book.name }}</p>
          <p class="mt-0.5 truncate text-meta text-ink-3">
            {{ book.entryCount ?? 0 }} 笔 · 本月 ¥{{ formatAmount(book.monthExpense, true) }}
          </p>
        </div>
        <div class="text-right">
          <p class="text-body font-extrabold text-ink">¥{{ formatAmount(book.monthExpense, true) }}</p>
          <p v-if="index === 0" class="mt-0.5 text-caption font-semibold text-ink-3">默认账本</p>
        </div>
      </article>

      <button
        type="button"
        class="addbook"
        @click="creating = true"
      >
        <LineIcon name="plus" :size="18" />
        新建账本
      </button>
    </div>

    <van-popup v-model:show="creating" position="bottom" round>
      <div class="sheet px-5 pt-4">
        <div class="sheet-hairline" />
        <p class="sheet-title mb-4">新建账本</p>
        <div class="flex flex-col gap-4">
          <label class="field">
            <span class="field-label">账本名称</span>
            <input v-model="newName" class="field-box" type="text" maxlength="30" placeholder="如：日常、旅行、学习" />
          </label>
          <label class="field">
            <span class="field-label">描述 <em>选填</em></span>
            <input v-model="newDescription" class="field-box" type="text" maxlength="60" placeholder="一句话说明这个账本的用途" />
          </label>
        </div>
        <div class="mt-5 flex gap-3">
          <AppButton block variant="soft" @click="creating = false">取消</AppButton>
          <AppButton block :loading="submitting" @click="onCreate">创建</AppButton>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<style scoped>
.addbook {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 52px;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-ink-3);
  background: none;
  border: 1.5px dashed #c9ccd8;
  border-radius: 16px;
  cursor: pointer;
}

/* 新建账本弹窗：带标签的输入框（名称 / 描述 视觉分组） */
.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.field-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-2);
}

.field-label em {
  font-style: normal;
  font-size: 11px;
  font-weight: 500;
  color: var(--color-ink-4);
}

.field-box {
  width: 100%;
  height: 46px;
  padding: 0 14px;
  font-size: 15px;
  color: var(--color-ink);
  background: var(--color-surface-soft, #f5f6fa);
  border: 1px solid var(--color-line);
  border-radius: 12px;
  outline: none;
  transition: border-color 0.2s, background 0.2s;
}

.field-box:focus {
  border-color: var(--color-primary);
  background: #fff;
}

.field-box::placeholder {
  color: var(--color-ink-4, #b3b8c2);
}
</style>

<script setup lang="ts">
/**
 * 填码导入弹层：输入 zip 解压码 + 选目标账本 → 后端解压解析 xlsx 自动入账。
 * bookId 不传 = 使用第一个账本（无账本时后端自动建「小米钱包」）。
 */
import { ref, watch } from 'vue'
import { showFailToast } from 'vant'

import { fetchBooks } from '@/api/books'
import { importBillMailRecord, type BillMailImportResult, type BillMailRecord } from '@/api/billMail'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import type { LedgerBook } from '@/types/domain'

const props = defineProps<{
  show: boolean
  record: BillMailRecord | null
}>()

const emit = defineEmits<{
  'update:show': [value: boolean]
  imported: [result: BillMailImportResult]
}>()

const password = ref('')
const bookId = ref('')
const books = ref<LedgerBook[]>([])
const loadingBooks = ref(false)
const importing = ref(false)

watch(
  () => props.show,
  async (visible) => {
    if (!visible) {
      return
    }
    password.value = ''
    bookId.value = ''
    loadingBooks.value = true
    try {
      const page = await fetchBooks({ current: 1, size: 50 })
      books.value = page.list ?? []
    } catch {
      books.value = []
    } finally {
      loadingBooks.value = false
    }
  }
)

function close(): void {
  emit('update:show', false)
}

async function onSubmit(): Promise<void> {
  if (!props.record) {
    return
  }
  if (!password.value.trim()) {
    showFailToast('请填写 zip 解压码')
    return
  }
  importing.value = true
  try {
    const result = await importBillMailRecord(props.record.id, {
      password: password.value.trim(),
      bookId: bookId.value || undefined
    })
    emit('imported', result)
    close()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '导入失败')
  } finally {
    importing.value = false
  }
}
</script>

<template>
  <van-popup
    :show="show"
    position="bottom"
    round
    close-on-click-overlay
    @update:show="emit('update:show', $event)"
  >
    <div v-if="record" class="px-4 pb-6 pt-5">
      <p class="text-section font-bold text-ink">填码导入</p>
      <p class="mt-1 truncate text-meta text-ink-3">{{ record.attachmentName }}</p>

      <van-field
        v-model="password"
        class="mt-3 rounded-large bg-surface-soft"
        label="解压码"
        type="password"
        placeholder="zip 附件的解压密码"
        clearable
      />

      <p class="mx-1 mt-4 text-meta font-semibold text-ink-2">导入到账本</p>
      <div class="mt-2 flex flex-col gap-2">
        <button
          type="button"
          class="book-row"
          :class="{ 'book-row--active': bookId === '' }"
          @click="bookId = ''"
        >
          <span class="text-body font-medium text-ink">默认账本</span>
          <span class="text-meta text-ink-3">第一个账本</span>
        </button>
        <button
          v-for="book in books"
          :key="book.id"
          type="button"
          class="book-row"
          :class="{ 'book-row--active': bookId === book.id }"
          @click="bookId = book.id"
        >
          <span class="text-body font-medium text-ink">{{ book.name }}</span>
        </button>
      </div>

      <div class="mt-5 flex gap-3">
        <AppButton variant="ghost" class="flex-1" @click="close">取消</AppButton>
        <AppButton class="flex-[2]" :loading="importing" @click="onSubmit">开始导入</AppButton>
      </div>
    </div>
  </van-popup>
</template>

<style scoped>
.book-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 12px 14px;
  border: 1px solid var(--color-line);
  border-radius: 12px;
  background: var(--color-surface);
  text-align: left;
}

.book-row--active {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
}
</style>

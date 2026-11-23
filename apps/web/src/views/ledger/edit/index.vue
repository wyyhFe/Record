<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { fetchBooks } from '@/api/books'
import { fetchMonthLedger } from '@/api/ledger'
import { createLedgerEntry, updateLedgerEntry } from '@/api/ledger-form'
import { ApiError } from '@/api/request'
import { LedgerType } from '@/constants/enums'
import type { LedgerBook } from '@/types/domain'
import { formatDate, formatMonthDay } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const editingId = computed(() => (typeof route.query.id === 'string' ? route.query.id : ''))
const isEdit = computed(() => editingId.value !== '')

const amount = ref('')
const remark = ref('')
const type = ref<number>(LedgerType.EXPENSE)
const entryDate = ref(formatDate(new Date()))
const books = ref<LedgerBook[]>([])
const bookId = ref('')
const saving = ref(false)
const showBookPicker = ref(false)
const showDatePicker = ref(false)
const datePickerValue = ref<string[]>(entryDate.value.split('-'))

const bookColumns = computed(() => books.value.map((book) => ({ text: book.name, value: book.id })))
const selectedBookName = computed(
  () => books.value.find((book) => book.id === bookId.value)?.name ?? '选择账本'
)

/** 分类（内置数组，预留外接）；icon 为 line-SVG path */
const categories = [
  { label: '食品', icon: 'M4 7h16v12H4zM4 11h16M8 7V5h8v2' },
  { label: '餐饮', icon: 'M6 3v8a3 3 0 0 0 6 0V3M6 3h6M9 3v18M18 3c-2 3-2 5-2 7a2 2 0 0 0 4 0V3z' },
  { label: '交通', icon: 'M4 17h16M4 17l4-5h8l4 5M8 12V7h8v5' },
  { label: '购物', icon: 'M6 2l6 5 6-5v20H6zM6 2l6 5 6-5' },
  { label: '居住', icon: 'M3 11l9-8 9 8v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM9 21v-8h6v8' },
  { label: '健康', icon: 'M12 21s-7-4.5-9-9a5 5 0 0 1 9-2 5 5 0 0 1 9 2c-2 4.5-9 9-9 9z' },
  { label: '娱乐', icon: 'M6 6h12v12H6zM12 12a3 3 0 1 0 0 .01zM9 9h.01M15 9h.01' },
  { label: '学习', icon: 'M5 4h11a2 2 0 0 1 2 2v14H7a2 2 0 0 1-2-2zM9 8h5' },
  { label: '人情', icon: 'M4 12h16M12 4v16' },
  { label: '收入', icon: 'M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM9 9l6 6M15 9l-6 6' }
]
const activeCategory = ref('食品')

async function loadBooks(): Promise<void> {
  try {
    const page = await fetchBooks()
    books.value = page.list ?? []
    if (books.value.length > 0) {
      bookId.value = books.value[0].id
    }
  } catch {
    showFailToast('账本加载失败')
  }
}

async function loadEntry(id: string): Promise<void> {
  try {
    const now = new Date()
    const page = await fetchMonthLedger(now.getFullYear(), now.getMonth() + 1)
    const entry = (page.list ?? []).find((item) => item.id === id)
    if (!entry) {
      return
    }
    amount.value = String(entry.amount)
    remark.value = entry.remark ?? ''
    type.value = entry.type
    entryDate.value = entry.entryDate
    datePickerValue.value = entry.entryDate.split('-')
    if (entry.bookId) {
      bookId.value = entry.bookId
    }
  } catch {
    showFailToast('加载失败')
  }
}

function onBookConfirm({ selectedValues }: { selectedValues: string[] }): void {
  bookId.value = selectedValues[0]
  showBookPicker.value = false
}

function onDateConfirm(): void {
  entryDate.value = datePickerValue.value.join('-')
  showDatePicker.value = false
}

function onCancel(): void {
  router.back()
}

async function onSubmit(): Promise<void> {
  const parsed = Number(amount.value)
  if (!Number.isFinite(parsed) || parsed <= 0) {
    showFailToast('请输入正确的金额')
    return
  }
  if (bookId.value === '') {
    showFailToast('请先选择账本')
    return
  }
  saving.value = true
  try {
    const payload = {
      bookId: bookId.value,
      type: type.value,
      amount: parsed,
      entryDate: entryDate.value,
      remark: remark.value.trim() || undefined,
      tagIds: [] as string[]
    }
    if (isEdit.value) {
      await updateLedgerEntry(editingId.value, payload)
      showSuccessToast('已保存')
    } else {
      await createLedgerEntry(payload)
      showSuccessToast('记账成功')
    }
    await router.back()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadBooks()
  if (isEdit.value) {
    await loadEntry(editingId.value)
  }
})
</script>

<template>
  <div class="page-shell--flat">
    <div class="ledger-bg">
      <div class="h">记账</div>
      <div class="c" />
    </div>
    <div class="ledger-mask" />

    <van-popup
      :show="true"
      position="bottom"
      round
      :style="{ background: 'transparent' }"
      class="ledger-sheet-wrap"
    >
      <div class="sheet">
        <div class="sheet-handle" />
        <div class="sheet-head">
          <span class="sheet-title">{{ isEdit ? '编辑流水' : '记一笔' }}</span>
          <button type="button" class="sheet-close" @click="onCancel">✕</button>
        </div>

        <!-- 金额 -->
        <div class="amount-row">
          <span class="amount-sym">¥</span>
          <input v-model="amount" class="amount-input" type="text" inputmode="decimal" placeholder="0.00" />
          <span class="amount-cursor" />
        </div>

        <!-- 支出/收入 -->
        <div class="seg">
          <button
            type="button"
            class="seg-item"
            :class="{ 'seg-item--on': type === LedgerType.EXPENSE }"
            @click="type = LedgerType.EXPENSE"
          >
            支出
          </button>
          <button
            type="button"
            class="seg-item"
            :class="{ 'seg-item--on': type === LedgerType.INCOME }"
            @click="type = LedgerType.INCOME"
          >
            收入
          </button>
        </div>

        <!-- 分类 -->
        <p class="cat-title">选择分类</p>
        <div class="cats">
          <button
            v-for="cat in categories"
            :key="cat.label"
            type="button"
            class="cat"
            :class="{ 'cat--on': activeCategory === cat.label }"
            @click="activeCategory = cat.label"
          >
            <span class="cat-ic"><svg viewBox="0 0 24 24"><path :d="cat.icon" /></svg></span>
            <span class="cat-lb">{{ cat.label }}</span>
          </button>
        </div>

        <!-- 备注/日期/账本 -->
        <div class="rows">
          <div class="row">
            <span class="row-ic">
              <svg viewBox="0 0 24 24"><path d="M4 6h16v12H4zM8 10h8" /></svg>
            </span>
            <input v-model="remark" class="row-input" type="text" maxlength="100" placeholder="写点什么…" />
          </div>
          <button type="button" class="row" @click="showDatePicker = true">
            <span class="row-ic">
              <svg viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="16" rx="2" /><path d="M3 10h18M8 3v4M16 3v4" /></svg>
            </span>
            <span class="row-label">日期</span>
            <span class="row-value">{{ formatMonthDay(entryDate) }}</span>
            <span class="row-chev">›</span>
          </button>
          <button type="button" class="row" @click="showBookPicker = true">
            <span class="row-ic">
              <svg viewBox="0 0 24 24"><path d="M3 11l9-8 9 8v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" /></svg>
            </span>
            <span class="row-label">账本</span>
            <span class="row-value">{{ selectedBookName }}</span>
            <span class="row-chev">›</span>
          </button>
        </div>

        <!-- 底部按钮 -->
        <div class="foot">
          <button type="button" class="btn btn--cancel" @click="onCancel">取消</button>
          <button type="button" class="btn btn--ok" :disabled="saving" @click="onSubmit">
            {{ saving ? '保存中…' : '保存这笔' }}
          </button>
        </div>
      </div>
    </van-popup>

    <van-popup v-model:show="showBookPicker" position="bottom" round>
      <van-picker
        :columns="bookColumns"
        title="选择账本"
        @confirm="onBookConfirm"
        @cancel="showBookPicker = false"
      />
    </van-popup>

    <van-popup v-model:show="showDatePicker" position="bottom" round>
      <van-date-picker
        v-model="datePickerValue"
        title="选择日期"
        :min-date="new Date(2000, 0, 1)"
        :max-date="new Date()"
        @confirm="onDateConfirm"
        @cancel="showDatePicker = false"
      />
    </van-popup>
  </div>
</template>

<style scoped>
.page-shell--flat {
  position: relative;
  min-height: 100vh;
  background: #1a1a22;
  overflow: hidden;
}

.ledger-bg {
  position: absolute;
  inset: 0;
  background: #f5f6fa;
  opacity: 0.35;
  filter: blur(2px);
}

.ledger-bg .h {
  padding: 52px 20px 0;
  font-size: 24px;
  font-weight: 800;
  color: #1a1a22;
}

.ledger-bg .c {
  height: 280px;
  margin: 16px 20px;
  background: #fff;
  border: 1px solid #eceef3;
  border-radius: 18px;
}

.ledger-mask {
  position: absolute;
  inset: 0;
  background: rgb(26 26 34 / 50%);
}

.ledger-sheet-wrap {
  display: flex;
  align-items: flex-end;
  background: transparent;
}

.sheet {
  width: 100%;
  padding: 16px 20px 30px;
  background: #fff;
  border-radius: 28px 28px 0 0;
  box-shadow: 0 -10px 40px rgb(0 0 0 / 20%);
}

.sheet-handle {
  width: 38px;
  height: 5px;
  margin: 0 auto 14px;
  background: #dfe2e9;
  border-radius: 3px;
}

.sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}

.sheet-title {
  font-size: 19px;
  font-weight: 800;
  color: var(--color-ink);
}

.sheet-close {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  font-size: 14px;
  color: var(--color-ink-3);
  background: #f0f1f5;
  border: none;
  border-radius: 50%;
  cursor: pointer;
}

.amount-row {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 6px;
  padding: 10px 0 2px;
}

.amount-sym {
  font-size: 20px;
  font-weight: 700;
  color: var(--color-primary);
}

.amount-input {
  width: 180px;
  font-size: 44px;
  font-weight: 800;
  letter-spacing: -1px;
  color: var(--color-primary);
  background: none;
  border: none;
  outline: none;
  text-align: center;
}

.amount-input::placeholder {
  color: #c5c9d3;
}

.amount-cursor {
  display: inline-block;
  width: 2px;
  height: 30px;
  margin-left: 2px;
  vertical-align: middle;
  background: var(--color-primary);
}

.seg {
  display: flex;
  justify-content: center;
  gap: 14px;
  margin: 14px 0 18px;
}

.seg-item {
  position: relative;
  padding: 0 2px 6px;
  font-size: 14px;
  font-weight: 700;
  color: #b3b8c2;
  background: none;
  border: none;
  cursor: pointer;
}

.seg-item--on {
  color: var(--color-primary);
}

.seg-item--on::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 3px;
  background: var(--color-primary);
  border-radius: 2px;
}

.cat-title {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-ink-2);
}

.cats {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px 6px;
  margin-bottom: 6px;
}

.cat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  background: none;
  border: none;
  cursor: pointer;
}

.cat-ic {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 50px;
  height: 50px;
  background: #f5f6fa;
  border-radius: 16px;
  transition: all 0.2s;
}

.cat-ic svg {
  width: 23px;
  height: 23px;
  fill: none;
  stroke: #8a8f9c;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.cat-lb {
  font-size: 11px;
  color: var(--color-ink-3);
}

.cat--on .cat-ic {
  background: #eef0ff;
  box-shadow: inset 0 0 0 2px var(--color-primary);
}

.cat--on .cat-ic svg {
  stroke: var(--color-primary);
}

.cat--on .cat-lb {
  font-weight: 700;
  color: var(--color-primary);
}

.rows {
  margin-top: 10px;
  border-top: 1px solid #f0f1f5;
}

.row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 13px 2px;
  background: none;
  border: none;
  border-bottom: 1px solid #f0f1f5;
  cursor: pointer;
}

.row:last-child {
  border-bottom: none;
}

.row-ic {
  display: flex;
  width: 20px;
}

.row-ic svg {
  width: 17px;
  height: 17px;
  fill: none;
  stroke: #b3b8c2;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.row-input {
  flex: 1;
  font-size: 14px;
  font-weight: 500;
  color: var(--color-ink);
  background: none;
  border: none;
  outline: none;
}

.row-input::placeholder {
  color: #b3b8c2;
}

.row-label {
  flex: 1;
  font-size: 14px;
  font-weight: 500;
  color: var(--color-ink);
  text-align: left;
}

.row-value {
  font-size: 13px;
  color: var(--color-ink-2);
}

.row-chev {
  color: #c5c9d3;
  font-size: 17px;
}

.foot {
  display: flex;
  gap: 10px;
  margin-top: 16px;
}

.btn {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  height: 50px;
  font-size: 15px;
  font-weight: 700;
  border: none;
  border-radius: 16px;
  cursor: pointer;
}

.btn--cancel {
  color: var(--color-ink-3);
  background: #f0f1f5;
}

.btn--ok {
  color: #fff;
  background: var(--color-primary);
  box-shadow: 0 6px 16px rgb(79 70 229 / 30%);
}

.btn--ok:disabled {
  opacity: 0.7;
}
</style>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { fetchBooks } from '@/api/books'
import { fetchMonthLedger } from '@/api/ledger'
import { createLedgerEntry, updateLedgerEntry } from '@/api/ledger-form'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import { LedgerType } from '@/constants/enums'
import type { LedgerBook } from '@/types/domain'
import { formatDate } from '@/utils/format'
import { ElMessage } from 'element-plus'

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
    ElMessage('账本加载失败')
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
    if (entry.bookId) {
      bookId.value = entry.bookId
    }
  } catch {
    ElMessage('加载失败')
  }
}

function onCancel(): void {
  router.back()
}

async function onSubmit(): Promise<void> {
  const parsed = Number(amount.value)
  if (!Number.isFinite(parsed) || parsed <= 0) {
    ElMessage('请输入正确的金额')
    return
  }
  if (bookId.value === '') {
    ElMessage('请先选择账本')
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
      ElMessage('已保存')
    } else {
      await createLedgerEntry(payload)
      ElMessage('记账成功')
    }
    await router.back()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '保存失败')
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
  <div class="page-shell">
    <AppPageHead :title="isEdit ? '编辑流水' : '记一笔'" sub="记录每一笔收入与支出">
      <el-button plain @click="onCancel">取消</el-button>
      <el-button type="primary" :disabled="saving" @click="onSubmit">{{ saving ? '保存中…' : '保存这笔' }}</el-button>
    </AppPageHead>

    <div class="grid grid-c2 items-start">
      <!-- 左列：金额 + 类型 + 分类 -->
      <AppCard>
        <div class="amount-row">
          <span class="text-headline font-bold text-primary">¥</span>
          <input v-model="amount" class="amount-input" type="text" inputmode="decimal" placeholder="0.00" />
        </div>

        <el-segmented
          :model-value="type"
          :options="[
            { label: '支出', value: LedgerType.EXPENSE },
            { label: '收入', value: LedgerType.INCOME }
          ]"
          class="mt-4"
          @change="(v: any) => (type = Number(v))"
        />

        <p class="mt-5 text-caption font-semibold text-ink-2">选择分类</p>
        <div class="mt-3 grid grid-c5">
          <button
            v-for="cat in categories"
            :key="cat.label"
            type="button"
            class="icon-cell"
            :class="{ on: activeCategory === cat.label }"
            @click="activeCategory = cat.label"
          >
            <span class="em">
              <svg viewBox="0 0 24 24" class="cat-svg"><path :d="cat.icon" /></svg>
            </span>
            <span>{{ cat.label }}</span>
          </button>
        </div>
      </AppCard>

      <!-- 右列：备注/日期/账本 -->
      <AppCard>
        <div class="field mb-4">
          <label>账本</label>
          <el-select v-model="bookId" placeholder="选择账本" class="w-full">
            <el-option v-for="book in books" :key="book.id" :label="book.name" :value="book.id" />
          </el-select>
        </div>
        <div class="field mb-4">
          <label>日期</label>
          <el-date-picker v-model="entryDate" type="date" value-format="YYYY-MM-DD" :clearable="false" class="w-full" />
        </div>
        <div class="field">
          <label>备注</label>
          <el-input v-model="remark" :maxlength="100" placeholder="写点什么…" />
        </div>
      </AppCard>
    </div>
  </div>
</template>

<style scoped>
.amount-row {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 6px;
  padding: 10px 0 2px;
}

.amount-input {
  width: 220px;
  font-size: 40px;
  font-weight: 800;
  letter-spacing: -1px;
  color: var(--color-primary);
  background: none;
  border: none;
  outline: none;
  text-align: center;
}

.amount-input::placeholder {
  color: var(--color-ink-4);
}

.cat-svg {
  width: 22px;
  height: 22px;
  fill: none;
  stroke: currentcolor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.icon-cell .em {
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>

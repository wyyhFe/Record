<script setup lang="ts">
/**
 * AI 记账意图确认卡（契约 6.1.2 parse_bill_intent 出参）。
 *
 * 两段式：AI 只给「意图」，用户在卡上核对/修改金额、收支、日期、备注后点确认，
 * 由父组件调普通 REST 建单（不经 agent 写库）。AI 分类名仅做展示提示，
 * 实际分类在记账表单体系内由用户后续完善——本卡先落 remark 摘要。
 */
import { computed, ref, watch } from 'vue'

import { LedgerType } from '@/constants/enums'
import type { AiBillIntent } from '@/types/ai'
import { formatDate } from '@/utils/format'
import AiConfirmCard from './AiConfirmCard.vue'

const props = defineProps<{
  intent: AiBillIntent
}>()

const emit = defineEmits<{
  (e: 'confirm', payload: { type: number; amount: number; entryDate: string; remark?: string }): void
  (e: 'cancel'): void
}>()

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/
/** 日期提示无法解析（相对描述/缺失）时回落今天，由用户在卡上修正 */
const FALLBACK_DATE = () => formatDate(new Date())

const amountInput = ref('')
const direction = ref<number>(LedgerType.EXPENSE)
const entryDate = ref(FALLBACK_DATE())
const remark = ref('')
const dateEditing = ref(false)

/** 金额解析失败（如"花了些钱"无数字）→ 禁用确认键 */
const amountValid = computed(() => {
  const value = Number(amountInput.value)
  return Number.isFinite(value) && value > 0
})

watch(
  () => props.intent,
  (intent) => {
    amountInput.value = intent.amount !== undefined && intent.amount > 0 ? String(intent.amount) : ''
    direction.value = intent.direction === 'income' ? LedgerType.INCOME : LedgerType.EXPENSE
    entryDate.value = DATE_RE.test(intent.entryDateHint ?? '') ? (intent.entryDateHint as string) : FALLBACK_DATE()
    dateEditing.value = !DATE_RE.test(intent.entryDateHint ?? '')
    remark.value = intent.remark ?? ''
  },
  { immediate: true }
)

function onConfirm(): void {
  if (!amountValid.value) return
  emit('confirm', {
    type: direction.value,
    amount: Number(amountInput.value),
    entryDate: entryDate.value,
    remark: remark.value.trim() || undefined
  })
}
</script>

<template>
  <AiConfirmCard
    title="AI 记账确认"
    icon="money"
    hint="来自 AI 解析，请核对金额与日期后保存"
    :confirm-text="intent.ambiguities?.length ? '确认（有疑问）' : '确认保存'"
    :confirm-disabled="!amountValid"
    @confirm="onConfirm"
    @cancel="emit('cancel')"
  >
    <!-- 金额 + 收支 -->
    <div class="bill-row">
      <span class="bill-sym">¥</span>
      <input
        v-model="amountInput"
        class="bill-amount"
        type="text"
        inputmode="decimal"
        placeholder="0.00"
      />
      <div class="bill-seg">
        <button
          type="button"
          class="bill-seg__item"
          :class="{ 'bill-seg__item--on': direction === LedgerType.EXPENSE }"
          @click="direction = LedgerType.EXPENSE"
        >
          支出
        </button>
        <button
          type="button"
          class="bill-seg__item"
          :class="{ 'bill-seg__item--on': direction === LedgerType.INCOME }"
          @click="direction = LedgerType.INCOME"
        >
          收入
        </button>
      </div>
    </div>

    <!-- AI 提示的备注/分类摘要 -->
    <p v-if="intent.categoryName || intent.remark" class="bill-meta">
      AI 识别：{{ [intent.categoryName, intent.remark].filter(Boolean).join(' · ') }}
    </p>

    <!-- 歧义提示 -->
    <p v-if="intent.ambiguities?.length" class="bill-ambiguity">
      {{ intent.ambiguities.join('；') }}
    </p>

    <!-- 日期行：AI 给了相对描述时允许直接改 -->
    <div class="bill-row bill-row--date">
      <span class="bill-label">日期</span>
      <input
        v-if="dateEditing"
        v-model="entryDate"
        class="bill-date-input"
        type="date"
        :max="formatDate(new Date())"
      />
      <span v-else class="bill-date-text">{{ entryDate }}</span>
    </div>

    <!-- 备注编辑 -->
    <input
      v-model="remark"
      class="bill-remark"
      type="text"
      maxlength="100"
      placeholder="备注（可修改）"
    />
  </AiConfirmCard>
</template>

<style scoped>
.bill-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.bill-sym {
  font-size: 16px;
  font-weight: 700;
  color: var(--color-primary);
}

.bill-amount {
  width: 120px;
  font-size: 26px;
  font-weight: 800;
  color: var(--color-ink);
  background: none;
  border: none;
  outline: none;
}

.bill-seg {
  display: flex;
  gap: 6px;
  margin-left: auto;
}

.bill-seg__item {
  padding: 5px 12px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-ink-3);
  background: var(--color-surface-soft);
  border: none;
  border-radius: 10px;
}

.bill-seg__item--on {
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.bill-meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--color-ink-3);
}

.bill-ambiguity {
  margin-top: 6px;
  font-size: 12px;
  color: var(--color-warning);
}

.bill-row--date {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--color-line);
}

.bill-label {
  font-size: 13px;
  color: var(--color-ink-2);
}

.bill-date-text {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink);
}

.bill-date-input {
  padding: 4px 8px;
  font-size: 13px;
  color: var(--color-ink);
  background: var(--color-surface-soft);
  border: 1px solid var(--color-line);
  border-radius: 8px;
}

.bill-remark {
  width: 100%;
  margin-top: 10px;
  padding: 8px 10px;
  font-size: 13px;
  color: var(--color-ink);
  background: var(--color-surface-soft);
  border: none;
  border-radius: 10px;
  outline: none;
}
</style>

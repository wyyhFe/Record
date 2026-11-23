<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { createMemorialDay, fetchMemorialDays, updateMemorialDay } from '@/api/memorial'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import { formatDate } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const MEMORIAL_TYPES = [
  { label: '恋爱', value: 'LOVE', emoji: '💑' },
  { label: '生日', value: 'BIRTHDAY', emoji: '🎂' },
  { label: '毕业', value: 'GRADUATION', emoji: '🎓' },
  { label: '结婚', value: 'MARRIAGE', emoji: '💍' },
  { label: '家庭', value: 'FAMILY', emoji: '👨‍👩‍👧' },
  { label: '入职', value: 'WORK', emoji: '💼' },
  { label: '成就', value: 'ACHIEVEMENT', emoji: '🏆' },
  { label: '其他', value: 'MEMORIAL', emoji: '✨' }
] as const

const editingId = computed(() => (typeof route.query.id === 'string' ? route.query.id : ''))
const isEdit = computed(() => editingId.value !== '')

const title = ref('')
const type = ref<string>('MEMORIAL')
const memorialDate = ref(formatDate(new Date()))
const annualRepeat = ref(true)
const remark = ref('')
const saving = ref(false)
const showPicker = ref(false)
const pickerValue = ref<string[]>(memorialDate.value.split('-'))

async function load(): Promise<void> {
  if (!isEdit.value) {
    return
  }
  try {
    const page = await fetchMemorialDays()
    const item = (page.list ?? []).find((row) => row.id === editingId.value)
    if (!item) {
      return
    }
    title.value = item.title
    type.value = item.type || 'MEMORIAL'
    memorialDate.value = item.memorialDate
    pickerValue.value = item.memorialDate.split('-')
    annualRepeat.value = item.annualRepeat
    remark.value = item.remark ?? ''
  } catch {
    showFailToast('加载失败')
  }
}

function onDateConfirm(): void {
  memorialDate.value = pickerValue.value.join('-')
  showPicker.value = false
}

async function onSubmit(): Promise<void> {
  if (title.value.trim().length === 0) {
    showFailToast('请输入纪念日标题')
    return
  }
  saving.value = true
  try {
    const payload = {
      title: title.value.trim(),
      type: type.value.trim() || 'MEMORIAL',
      memorialDate: memorialDate.value,
      annualRepeat: annualRepeat.value,
      remark: remark.value.trim() || undefined
    }
    if (isEdit.value) {
      await updateMemorialDay(editingId.value, payload)
      showSuccessToast('已保存')
    } else {
      await createMemorialDay(payload)
      showSuccessToast('已创建')
    }
    await router.replace('/memorial')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar :title="isEdit ? '编辑纪念日' : '新建纪念日'">
      <template #right>
        <AppButton size="small" :loading="saving" @click="onSubmit">保存</AppButton>
      </template>
    </AppNavbar>

    <div class="mt-4 flex flex-col gap-4">
      <!-- 名称 -->
      <div class="field">
        <span class="field-label">名称</span>
        <input v-model="title" class="field-box" type="text" maxlength="40" placeholder="如：第一次旅行" />
      </div>

      <!-- 类型网格 -->
      <div class="field">
        <span class="field-label">类型</span>
        <div class="grid grid-cols-4 gap-2.5">
          <button
            v-for="opt in MEMORIAL_TYPES"
            :key="opt.value"
            type="button"
            class="type-cell"
            :class="{ 'type-cell--on': type === opt.value }"
            @click="type = opt.value"
          >
            <span class="text-[18px]">{{ opt.emoji }}</span>
            <span class="text-meta">{{ opt.label }}</span>
          </button>
        </div>
      </div>

      <!-- 日期 / 每年重复 / 备注 -->
      <div class="group">
        <div class="group-row">
          <span class="group-label">日期</span>
          <button type="button" class="row-value row-value--link" @click="showPicker = true">
            {{ memorialDate }}
            <LineIcon name="chevron-right" :size="15" />
          </button>
        </div>
        <div class="group-row">
          <span class="group-label">每年重复</span>
          <van-switch v-model="annualRepeat" size="20px" />
        </div>
        <div class="group-row group-row--last">
          <span class="group-label">备注</span>
          <input v-model="remark" class="row-input" type="text" maxlength="100" placeholder="选填" />
        </div>
      </div>

      <div class="mt-2">
        <AppButton block :loading="saving" @click="onSubmit">
          {{ saving ? '保存中…' : '保存纪念日' }}
        </AppButton>
      </div>
    </div>

    <van-popup v-model:show="showPicker" position="bottom" round>
      <van-date-picker
        v-model="pickerValue"
        title="纪念日期"
        :min-date="new Date(1950, 0, 1)"
        :max-date="new Date(2100, 11, 31)"
        @confirm="onDateConfirm"
        @cancel="showPicker = false"
      />
    </van-popup>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.field-label {
  padding-left: 2px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-ink-2);
}

.field-box {
  width: 100%;
  padding: 14px;
  font-size: 14px;
  color: var(--color-ink);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 14px;
  box-shadow: 0 2px 8px rgb(26 26 34 / 3%);
  outline: none;
}

.field-box::placeholder {
  color: var(--color-ink-4);
}

.type-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  height: 58px;
  color: var(--color-ink-3);
  background: var(--color-surface);
  border: 1.5px solid var(--color-line);
  border-radius: 14px;
  cursor: pointer;
}

.type-cell--on {
  color: var(--color-primary);
  background: #eef0ff;
  border-color: var(--color-primary);
}

.group {
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 12px rgb(26 26 34 / 4%);
}

.group-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--color-surface-soft);
}

.group-row--last {
  border-bottom: none;
}

.group-label {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-ink);
}

.row-value {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  color: var(--color-ink-3);
  background: none;
  border: none;
  cursor: pointer;
}

.row-input {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  color: var(--color-ink-2);
  background: none;
  border: none;
  outline: none;
  text-align: right;
}

.row-input::placeholder {
  color: var(--color-ink-4);
}
</style>

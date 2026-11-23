<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { createMemorialDay, fetchMemorialDays, updateMemorialDay } from '@/api/memorial'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import { formatDate } from '@/utils/format'
import { ElMessage } from 'element-plus'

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
    annualRepeat.value = item.annualRepeat
    remark.value = item.remark ?? ''
  } catch {
    ElMessage('加载失败')
  }
}

async function onSubmit(): Promise<void> {
  if (title.value.trim().length === 0) {
    ElMessage('请输入纪念日标题')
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
    } else {
      await createMemorialDay(payload)
    }
    await router.replace('/memorial')
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="isEdit ? '编辑纪念日' : '新建纪念日'" sub="记下那些不想忘记的日子">
      <el-button plain @click="router.back()">取消</el-button>
      <el-button type="primary" :disabled="saving" @click="onSubmit">{{ saving ? '保存中…' : '保存' }}</el-button>
    </AppPageHead>

    <div class="grid grid-c2 items-start">
      <AppCard>
        <div class="flex flex-col gap-4">
          <div class="field">
            <label>名称</label>
            <el-input v-model="title" :maxlength="40" placeholder="如：第一次旅行" />
          </div>

          <div class="field">
            <span class="field-label">日期</span>
            <el-date-picker v-model="memorialDate" type="date" value-format="YYYY-MM-DD" :clearable="false" class="w-full" />
          </div>

          <div class="field">
            <span class="field-label">每年重复</span>
            <label class="inline-flex items-center gap-2 text-body text-ink">
              <input v-model="annualRepeat" type="checkbox" class="h-4 w-4 accent-[#4f46e5]" />
              每年重复提醒
            </label>
          </div>

          <div class="field">
            <label>备注</label>
            <el-input v-model="remark" :maxlength="100" placeholder="选填" />
          </div>
        </div>
      </AppCard>

      <!-- 类型网格 -->
      <AppCard>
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
      </AppCard>
    </div>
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
  padding: 10px 12px;
  font-size: 14px;
  color: var(--color-ink);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 9px;
  outline: none;
}

.field-box:focus {
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgb(79 70 229 / 12%);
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
</style>

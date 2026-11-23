<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'

import { createCheckinTask } from '@/api/checkin-form'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { formatDate } from '@/utils/format'
import { ElMessage } from 'element-plus'

const router = useRouter()

const name = ref('')
const description = ref('')
const startDate = ref(formatDate(new Date()))
const saving = ref(false)

/** 图标（内置数组，预留外接）；icon 为 LineIcon name */
const icons = ['clock', 'list', 'sun', 'star', 'book', 'card', 'check', 'plus', 'done', 'user']
const activeIcon = ref('clock')

const frequencyOptions = ['每天', '工作日', '每周', '自定义']
const frequency = ref('每天')

async function onSubmit(): Promise<void> {
  if (name.value.trim().length === 0) {
    ElMessage('请输入任务名称')
    return
  }
  saving.value = true
  try {
    await createCheckinTask({
      name: name.value.trim(),
      description: description.value.trim() || undefined,
      startDate: startDate.value
    })
    await router.replace('/checkin')
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '创建失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'新建打卡任务'" sub="培养一个好习惯，从今天开始">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <div class="grid grid-c2 items-start">
      <!-- 左列：基础信息 -->
      <AppCard>
        <div class="flex flex-col gap-4">
          <div class="field">
            <label>任务名称</label>
            <el-input v-model="name" :maxlength="30" placeholder="如：每天读书 30 分钟" />
          </div>
          <div class="field">
            <label>描述</label>
            <el-input v-model="description" :maxlength="100" placeholder="选填，写给自己的提醒" />
          </div>
          <div class="field">
            <span class="field-label">开始日期</span>
            <el-date-picker v-model="startDate" type="date" value-format="YYYY-MM-DD" :clearable="false" class="w-full" />
          </div>
        </div>
      </AppCard>

      <!-- 右列：图标 + 频率 -->
      <AppCard>
        <div class="field">
          <span class="field-label">选择图标</span>
          <div class="grid grid-cols-5 gap-2.5">
            <button
              v-for="ic in icons"
              :key="ic"
              type="button"
              class="icon-cell"
              :class="{ 'icon-cell--on': activeIcon === ic }"
              @click="activeIcon = ic"
            >
              <LineIcon :name="ic" :size="22" />
            </button>
          </div>
        </div>

        <div class="field mt-4">
          <span class="field-label">重复频率</span>
          <div class="flex flex-wrap gap-2">
            <button
              v-for="opt in frequencyOptions"
              :key="opt"
              type="button"
              class="freq-chip"
              :class="{ 'freq-chip--on': frequency === opt }"
              @click="frequency = opt"
            >
              {{ opt }}
            </button>
          </div>
        </div>

        <el-button type="primary" block class="mt-4 h-11 w-full" :disabled="saving" @click="onSubmit">
          {{ saving ? '创建中…' : '创建任务' }}
        </el-button>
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

.icon-cell {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 52px;
  color: var(--color-ink-3);
  background: var(--color-surface);
  border: 1.5px solid var(--color-line);
  border-radius: 14px;
  cursor: pointer;
}

.icon-cell--on {
  color: var(--color-primary);
  background: var(--tint-indigo);
  border-color: var(--color-primary);
}

.freq-chip {
  padding: 8px 16px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-2);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 12px;
  cursor: pointer;
}

.freq-chip--on {
  color: #fff;
  background: var(--color-primary);
  border-color: var(--color-primary);
}
</style>

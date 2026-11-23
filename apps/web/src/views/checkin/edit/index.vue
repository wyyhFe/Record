<script setup lang="ts">
import { ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'

import { createCheckinTask } from '@/api/checkin-form'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import { formatDate } from '@/utils/format'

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
    showFailToast('请输入任务名称')
    return
  }
  saving.value = true
  try {
    await createCheckinTask({
      name: name.value.trim(),
      description: description.value.trim() || undefined,
      startDate: startDate.value
    })
    showSuccessToast('任务已创建')
    await router.replace('/checkin')
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '创建失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="page-shell--flat pb-24">
    <AppNavbar title="新建打卡任务" />

    <div class="mt-4 flex flex-col gap-4">
      <!-- 任务名称 -->
      <div class="field">
        <span class="field-label">任务名称</span>
        <input v-model="name" class="field-box" type="text" maxlength="30" placeholder="如：每天读书 30 分钟" />
      </div>

      <!-- 选择图标 -->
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

      <!-- 重复频率 -->
      <div class="field">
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

      <!-- 描述 / 开始日期 -->
      <div class="group">
        <div class="group-row">
          <span class="group-label">描述</span>
          <input v-model="description" class="row-input" type="text" maxlength="100" placeholder="选填，写给自己的提醒" />
        </div>
        <div class="group-row group-row--last">
          <span class="group-label">开始日期</span>
          <span class="row-value">{{ startDate }}</span>
        </div>
      </div>

      <div class="mt-2">
        <AppButton block :loading="saving" @click="onSubmit">
          {{ saving ? '创建中…' : '创建任务' }}
        </AppButton>
      </div>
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
  gap: 12px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--color-surface-soft);
}

.group-row--last {
  border-bottom: none;
}

.group-label {
  flex-shrink: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-ink);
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

.row-value {
  margin-left: auto;
  font-size: 14px;
  color: var(--color-ink-3);
}
</style>

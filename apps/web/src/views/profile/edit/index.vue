<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'

import { fetchUserProfile, updateUserProfile } from '@/api/user'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import MediaPicker from '@/components/ui/MediaPicker.vue'
import { GENDER_OPTIONS, Gender } from '@/constants/enums'
import { formatDate } from '@/utils/format'

const router = useRouter()

const nickname = ref('')
const signature = ref('')
const gender = ref<number>(Gender.UNKNOWN)
const birthday = ref('')
const avatarPaths = ref<string[]>([])
const saving = ref(false)
const showDatePicker = ref(false)
const pickerValue = ref<string[]>([formatDate(new Date()).slice(0, 4), '01', '01'])

async function load(): Promise<void> {
  try {
    const profile = await fetchUserProfile()
    nickname.value = profile.nickname
    signature.value = profile.signature ?? ''
    gender.value = profile.gender
    birthday.value = profile.birthday ?? ''
    if (profile.birthday) {
      pickerValue.value = profile.birthday.split('-')
    }
    if (profile.avatarPath) {
      avatarPaths.value = [profile.avatarPath]
    }
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  }
}

function onDateConfirm(): void {
  birthday.value = pickerValue.value.join('-')
  showDatePicker.value = false
}

async function onSubmit(): Promise<void> {
  if (nickname.value.trim().length === 0) {
    showFailToast('请输入昵称')
    return
  }
  saving.value = true
  try {
    await updateUserProfile({
      nickname: nickname.value.trim(),
      avatarPath: avatarPaths.value[0],
      gender: gender.value,
      birthday: birthday.value || undefined,
      signature: signature.value.trim() || undefined
    })
    showSuccessToast('已保存')
    await router.back()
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
    <AppNavbar title="编辑资料" />

    <div class="mt-3 flex flex-col gap-4">
      <!-- 头像 -->
      <section class="card flex items-center gap-4">
        <span class="text-body text-ink-2">头像</span>
        <MediaPicker v-model="avatarPaths" dir="avatar" :max="1" class="ml-auto" />
      </section>

      <!-- 昵称 -->
      <section class="card">
        <label class="mb-2 block text-caption font-bold text-ink-3">昵称</label>
        <input
          v-model="nickname"
          class="field-input"
          type="text"
          maxlength="20"
          placeholder="给自己起个名字"
        />
      </section>

      <!-- 性别 -->
      <section class="card">
        <label class="mb-2 block text-caption font-bold text-ink-3">性别</label>
        <div class="flex gap-2">
          <button
            v-for="option in GENDER_OPTIONS"
            :key="option.value"
            type="button"
            class="gender-chip pressable"
            :class="{ 'gender-chip--on': gender === option.value }"
            @click="gender = option.value"
          >
            {{ option.label }}
          </button>
        </div>
      </section>

      <!-- 生日 -->
      <section class="card pressable" @click="showDatePicker = true">
        <div class="flex items-center justify-between">
          <span class="text-body text-ink-2">生日</span>
          <span class="text-body font-semibold" :class="birthday ? 'text-ink' : 'text-ink-4'">
            {{ birthday || '未设置' }}
            <span class="text-ink-4">›</span>
          </span>
        </div>
      </section>

      <!-- 签名 -->
      <section class="card">
        <label class="mb-2 block text-caption font-bold text-ink-3">签名</label>
        <textarea
          v-model="signature"
          class="field-input min-h-[64px] resize-none"
          maxlength="60"
          placeholder="一句话介绍自己"
        />
      </section>
    </div>

    <div class="mt-8">
      <AppButton block :loading="saving" @click="onSubmit">保存</AppButton>
    </div>

    <van-popup v-model:show="showDatePicker" position="bottom" round>
      <van-date-picker
        v-model="pickerValue"
        title="选择生日"
        :min-date="new Date(1950, 0, 1)"
        :max-date="new Date()"
        @confirm="onDateConfirm"
        @cancel="showDatePicker = false"
      />
    </van-popup>
  </div>
</template>

<style scoped>
.field-input {
  width: 100%;
  font-size: 15px;
  color: var(--color-ink);
  background: none;
  border: none;
  outline: none;
}

.field-input::placeholder {
  color: var(--color-ink-4);
}

.gender-chip {
  padding: 8px 20px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-3);
  background: var(--color-surface-soft);
  border: 1px solid var(--color-line);
  border-radius: 20px;
}

.gender-chip--on {
  color: var(--color-primary);
  background: var(--tint-indigo);
  border-color: var(--color-primary);
}
</style>

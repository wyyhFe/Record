<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchUserProfile, updateUserProfile } from '@/api/user'
import { ApiError } from '@/api/request'
import AppCard from '@/components/ui/AppCard.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import MediaPicker from '@/components/ui/MediaPicker.vue'
import { GENDER_OPTIONS, Gender } from '@/constants/enums'
import { ElMessage } from 'element-plus'

const router = useRouter()

const nickname = ref('')
const signature = ref('')
const gender = ref<number>(Gender.UNKNOWN)
const birthday = ref('')
const avatarPaths = ref<string[]>([])
const saving = ref(false)

async function load(): Promise<void> {
  try {
    const profile = await fetchUserProfile()
    nickname.value = profile.nickname
    signature.value = profile.signature ?? ''
    gender.value = profile.gender
    birthday.value = profile.birthday ?? ''
    if (profile.avatarPath) {
      avatarPaths.value = [profile.avatarPath]
    }
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  }
}

async function onSubmit(): Promise<void> {
  if (nickname.value.trim().length === 0) {
    ElMessage('请输入昵称')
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
    await router.back()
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
    <AppPageHead :title="'编辑资料'" sub="让 TA 更了解你">
      <el-button plain @click="router.back()">取消</el-button>
      <el-button type="primary" :disabled="saving" @click="onSubmit">{{ saving ? '保存中…' : '保存' }}</el-button>
    </AppPageHead>

    <div class="grid grid-c2 items-start">
      <!-- 左列 -->
      <div class="flex flex-col gap-4">
        <AppCard class="flex items-center gap-4">
          <span class="text-body text-ink-2">头像</span>
          <MediaPicker v-model="avatarPaths" dir="avatar" :max="1" class="ml-auto" />
        </AppCard>

        <AppCard>
          <div class="field">
            <label>昵称</label>
            <el-input v-model="nickname" :maxlength="20" placeholder="给自己起个名字" />
          </div>
        </AppCard>

        <AppCard>
          <div class="field">
            <span class="field-label">生日</span>
            <el-date-picker v-model="birthday" type="date" value-format="YYYY-MM-DD" :clearable="false" class="w-full" />
          </div>
        </AppCard>
      </div>

      <!-- 右列 -->
      <div class="flex flex-col gap-4">
        <AppCard>
          <div class="field">
            <span class="field-label">性别</span>
            <el-radio-group v-model="gender">
              <el-radio-button v-for="option in GENDER_OPTIONS" :key="option.value" :value="option.value">
                {{ option.label }}
              </el-radio-button>
            </el-radio-group>
          </div>
        </AppCard>

        <AppCard>
          <div class="field">
            <label>签名</label>
            <el-input v-model="signature" type="textarea" :rows="3" :maxlength="60" placeholder="一句话介绍自己" />
          </div>
        </AppCard>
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
</style>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { streamAiRewrite } from '@/api/ai'
import { createDiary, fetchDiaryDetail, updateDiary } from '@/api/diary'
import { reverseGeocode } from '@/api/location'
import { ApiError } from '@/api/request'
import { fetchUserTags } from '@/api/tag'
import AppCard from '@/components/ui/AppCard.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import EmojiPickerPopup from '@/components/ui/EmojiPickerPopup.vue'
import MediaPicker from '@/components/ui/MediaPicker.vue'
import TagChip from '@/components/ui/TagChip.vue'
import { MOOD_OPTIONS, VISIBILITY_OPTIONS, Visibility, WEATHER_OPTIONS } from '@/constants/enums'
import type { CreateDiaryPayload, DiaryItem, DiaryLocationInput, TagItem } from '@/types/domain'
import { formatDate } from '@/utils/format'
import MorphingTabs from '@/components/inspira/morphing-tabs/MorphingTabs.vue'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()

const editingId = computed(() => (typeof route.query.id === 'string' ? route.query.id : ''))
const isEdit = computed(() => editingId.value !== '')

const title = ref('')
const content = ref('')
const recordDate = ref(formatDate(new Date()))
const visibility = ref<number>(Visibility.PRIVATE)

const visibilityLabel = computed(() => {
  return VISIBILITY_OPTIONS.find(o => o.value === visibility.value)?.label ?? '私有'
})

function onVisibilityChange(label: string): void {
  const opt = VISIBILITY_OPTIONS.find(o => o.label === label)
  if (opt) visibility.value = opt.value
}
const weather = ref('')
const mood = ref('')
const mediaPaths = ref<string[]>([])
const tagIds = ref<string[]>([])
const location = ref<DiaryLocationInput | null>(null)
const tags = ref<TagItem[]>([])
const saving = ref(false)
const locating = ref(false)
const showWeatherPicker = ref(false)
const showMoodPicker = ref(false)
const rewriting = ref(false)
let rewriteController: { close(): void } | null = null
let rewriteOriginal = ''

async function loadTags(): Promise<void> {
  try {
    tags.value = await fetchUserTags(1)
  } catch {
    // 标签加载失败不阻塞写作
  }
}

async function loadDetail(id: string): Promise<void> {
  try {
    const detail: DiaryItem = await fetchDiaryDetail(id)
    title.value = detail.title
    content.value = detail.content
    recordDate.value = detail.recordDate
    visibility.value = detail.visibility
    weather.value = detail.weather ?? ''
    mood.value = detail.mood ?? ''
    mediaPaths.value = detail.mediaPaths ?? []
    tagIds.value = detail.tagIds ?? []
    if (detail.locationName) {
      location.value = {
        locationName: detail.locationName,
        address: detail.address,
        province: detail.province,
        city: detail.city,
        district: detail.district,
        latitude: detail.latitude,
        longitude: detail.longitude,
        sourceType: detail.locationSourceType
      }
    }
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  }
}

function toggleTag(id: string): void {
  const index = tagIds.value.indexOf(id)
  if (index >= 0) {
    tagIds.value.splice(index, 1)
  } else {
    tagIds.value.push(id)
  }
}

async function onLocate(): Promise<void> {
  if (!navigator.geolocation) {
    ElMessage('当前浏览器不支持定位')
    return
  }
  locating.value = true
  navigator.geolocation.getCurrentPosition(
    async (position) => {
      try {
        location.value = {
          ...(await reverseGeocode(position.coords.latitude, position.coords.longitude)),
          latitude: position.coords.latitude,
          longitude: position.coords.longitude,
          sourceType: 1
        }
      } catch {
        ElMessage('定位解析失败')
      } finally {
        locating.value = false
      }
    },
    () => {
      locating.value = false
      ElMessage('定位失败，请检查权限')
    },
    { timeout: 8000 }
  )
}

/** AI 润写：调后端流式接口，逐字替换正文 */
function onAiRewrite(): void {
  const original = content.value.trim()
  if (!original) {
    ElMessage('先写点内容再润写')
    return
  }
  rewriteOriginal = original
  rewriting.value = true
  content.value = ''
  rewriteController = streamAiRewrite({
    text: original,
    onMessage(chunk) {
      content.value += chunk
    },
    onDone() {
      rewriting.value = false
      rewriteOriginal = ''
      ElMessage('润写完成')
    },
    onError(message) {
      rewriting.value = false
      content.value = rewriteOriginal
      rewriteOriginal = ''
      ElMessage(message)
    }
  })
}

function onStopRewrite(): void {
  rewriteController?.close()
  rewriteController = null
  rewriting.value = false
  content.value = rewriteOriginal || content.value
  rewriteOriginal = ''
}

async function onSubmit(): Promise<void> {
  if (content.value.trim().length === 0) {
    ElMessage('日记内容不能为空')
    return
  }
  saving.value = true
  try {
    const payload: CreateDiaryPayload = {
      title: title.value.trim(),
      content: content.value.trim(),
      recordDate: recordDate.value,
      visibility: visibility.value,
      weather: weather.value.trim() || undefined,
      mood: mood.value.trim() || undefined,
      location: location.value ?? undefined,
      mediaList: mediaPaths.value.map((path, index) => ({
        mediaType: 1,
        filePath: path,
        sortOrder: index
      })),
      tagIds: tagIds.value
    }
    if (isEdit.value) {
      await updateDiary(editingId.value, payload)
      ElMessage('已保存')
    } else {
      await createDiary(payload)
      ElMessage('记录成功')
    }
    await router.back()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  void loadTags()
  if (isEdit.value) {
    void loadDetail(editingId.value)
  }
})
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="isEdit ? '编辑日记' : '写日记'" :sub="isEdit ? '修改内容后保存' : '记录今天发生的点滴'">
      <el-button plain @click="router.back()">取消</el-button>
      <el-button type="primary" :loading="saving" @click="onSubmit">{{ saving ? '保存中…' : '保存' }}</el-button>
    </AppPageHead>

    <div class="grid grid-c2 items-start">
      <!-- 左列：内容 -->
      <AppCard>
        <!-- 标题（选填） -->
        <div class="field mb-4">
          <label>标题（选填）</label>
          <el-input v-model="title" :maxlength="40" placeholder="给今天起个标题" />
        </div>

        <!-- 内容 + AI 润写 -->
        <div class="field mb-4">
          <label>内容</label>
          <div class="relative">
            <el-input
              v-model="content"
              type="textarea"
              :rows="10"
              :maxlength="5000"
              placeholder="今天发生了什么…"
              class="w-full"
            />
            <button
              type="button"
              class="rewrite-btn"
              :disabled="rewriting"
              @click="rewriting ? onStopRewrite() : onAiRewrite()"
            >
              <span>✨</span>
              {{ rewriting ? '停止' : 'AI 润写' }}
            </button>
          </div>
        </div>

        <!-- 图片 -->
        <div class="field mb-4">
          <label>图片（最多 9 张）</label>
          <MediaPicker v-model="mediaPaths" dir="diary" :max="9" />
        </div>
      </AppCard>

      <!-- 右列：元信息 -->
      <AppCard>
        <div class="field mb-4">
          <label>谁可以看</label>
          <MorphingTabs
            :tabs="[...VISIBILITY_OPTIONS].map(o => o.label)"
            :active-tab="visibilityLabel"
            @update:active-tab="onVisibilityChange"
            class="w-full"
          />
        </div>

        <div class="field mb-4">
          <label>心情</label>
          <button type="button" class="picker-row" @click="showMoodPicker = true">
            <span class="text-body">{{ mood ? `${MOOD_OPTIONS.find((o) => o.label === mood)?.emoji} ${mood}` : '选择心情' }}</span>
            <span class="text-caption text-ink-3">›</span>
          </button>
        </div>

        <div class="field mb-4">
          <label>天气</label>
          <button type="button" class="picker-row" @click="showWeatherPicker = true">
            <span class="text-body">{{ weather ? `${WEATHER_OPTIONS.find((o) => o.label === weather)?.emoji} ${weather}` : '选择天气' }}</span>
            <span class="text-caption text-ink-3">›</span>
          </button>
        </div>

        <div class="field mb-4">
          <label>日期</label>
          <el-date-picker v-model="recordDate" type="date" :clearable="false" :max-date="new Date()" class="w-full" />
        </div>

        <div class="field mb-4">
          <label>位置</label>
          <button type="button" class="picker-row" @click="onLocate">
            <span class="text-body">{{ location?.locationName ?? '未添加' }}</span>
            <span class="text-caption text-ink-3">{{ locating ? '定位中…' : '›' }}</span>
          </button>
        </div>

        <div v-if="tags.length > 0" class="field">
          <label>标签</label>
          <div class="flex flex-wrap gap-2">
            <TagChip
              v-for="tag in tags"
              :key="tag.id"
              :name="tag.name"
              :color="tag.color"
              :active="tagIds.includes(tag.id)"
              class="cursor-pointer"
              @click="toggleTag(tag.id)"
            />
          </div>
        </div>
      </AppCard>
    </div>

    <EmojiPickerPopup
      v-model:show="showWeatherPicker"
      v-model="weather"
      title="选择天气"
      :options="[...WEATHER_OPTIONS]"
    />
    <EmojiPickerPopup
      v-model:show="showMoodPicker"
      v-model="mood"
      title="此刻的心情"
      :options="[...MOOD_OPTIONS]"
    />
  </div>
</template>

<style scoped>
.picker-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  height: 38px;
  padding: 0 12px;
  background: var(--color-surface);
  border: 1px solid var(--color-line-strong);
  border-radius: var(--radius-small);
  cursor: pointer;
}

.picker-row:hover {
  border-color: var(--color-primary);
}

.rewrite-btn {
  position: absolute;
  right: 8px;
  bottom: 8px;
  display: flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 14px;
  font-size: 12px;
  font-weight: 600;
  color: #fff;
  background: var(--primary-gradient);
  border: none;
  border-radius: 15px;
  box-shadow: var(--shadow-btn);
  cursor: pointer;
  z-index: 2;
}

.rewrite-btn:disabled {
  opacity: 0.7;
}
</style>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { streamAiRewrite } from '@/api/ai'
import { createDiary, fetchDiaryDetail, updateDiary } from '@/api/diary'
import { reverseGeocode } from '@/api/location'
import { ApiError } from '@/api/request'
import { fetchUserTags } from '@/api/tag'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmojiPickerPopup from '@/components/ui/EmojiPickerPopup.vue'
import MediaPicker from '@/components/ui/MediaPicker.vue'
import TagChip from '@/components/ui/TagChip.vue'
import { MOOD_OPTIONS, VISIBILITY_OPTIONS, Visibility, WEATHER_OPTIONS } from '@/constants/enums'
import type { CreateDiaryPayload, DiaryItem, DiaryLocationInput, TagItem } from '@/types/domain'
import { formatDate } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const editingId = computed(() => (typeof route.query.id === 'string' ? route.query.id : ''))
const isEdit = computed(() => editingId.value !== '')

const title = ref('')
const content = ref('')
const recordDate = ref(formatDate(new Date()))
const visibility = ref<number>(Visibility.PRIVATE)
const weather = ref('')
const mood = ref('')
const mediaPaths = ref<string[]>([])
const tagIds = ref<string[]>([])
const location = ref<DiaryLocationInput | null>(null)
const tags = ref<TagItem[]>([])
const saving = ref(false)
const locating = ref(false)
const showDatePicker = ref(false)
const showWeatherPicker = ref(false)
const showMoodPicker = ref(false)
const rewriting = ref(false)
let rewriteController: { close(): void } | null = null
let rewriteOriginal = ''

const datePickerValue = ref<string[]>(recordDate.value.split('-'))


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
    const [year, month, day] = detail.recordDate.split('-')
    datePickerValue.value = [year, month, day]
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  }
}

function onDateConfirm(): void {
  recordDate.value = datePickerValue.value.join('-')
  showDatePicker.value = false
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
    showFailToast('当前浏览器不支持定位')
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
        showFailToast('定位解析失败')
      } finally {
        locating.value = false
      }
    },
    () => {
      locating.value = false
      showFailToast('定位失败，请检查权限')
    },
    { timeout: 8000 }
  )
}

/** AI 润写：调后端流式接口，逐字替换正文 */
function onAiRewrite(): void {
  const original = content.value.trim()
  if (!original) {
    showFailToast('先写点内容再润写')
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
      showSuccessToast('润写完成')
    },
    onError(message) {
      rewriting.value = false
      content.value = rewriteOriginal
      rewriteOriginal = ''
      showFailToast(message)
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
    showFailToast('日记内容不能为空')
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
      showSuccessToast('已保存')
    } else {
      await createDiary(payload)
      showSuccessToast('记录成功')
    }
    await router.back()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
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
  <div class="page-shell--flat pb-24">
    <AppNavbar :title="isEdit ? '编辑日记' : '写日记'">
      <template #right>
        <button
          type="button"
          class="save-btn"
          :disabled="saving"
          @click="onSubmit"
        >
          {{ saving ? '保存中…' : '保存' }}
        </button>
      </template>
    </AppNavbar>

    <div class="mt-3">
      <!-- 标题（选填） -->
      <div class="title-row">
        <input
          v-model="title"
          class="title-input"
          type="text"
          maxlength="40"
          placeholder="给今天起个标题（选填）"
        />
        <span class="title-tag">选填</span>
      </div>

      <!-- 谁可以看 -->
      <div class="vis-row">
        <span class="vis-label">谁可以看</span>
        <div class="vis-seg">
          <button
            v-for="option in VISIBILITY_OPTIONS"
            :key="option.value"
            type="button"
            class="vis-item"
            :class="{ 'vis-item--on': visibility === option.value }"
            @click="visibility = option.value"
          >
            {{ option.label }}
          </button>
        </div>
      </div>

      <!-- 内容 + AI 润写 -->
      <div class="content-card">
        <textarea
          v-model="content"
          class="content-input"
          rows="8"
          placeholder="今天发生了什么…"
          maxlength="5000"
        />
        <button
          type="button"
          class="rewrite-btn"
          :disabled="rewriting"
          @click="rewriting ? onStopRewrite() : onAiRewrite()"
        >
          <span class="rewrite-ic">✨</span>
          {{ rewriting ? '停止' : 'AI 润写' }}
        </button>
      </div>

      <!-- 心情 / 天气 -->
      <div class="meta-row">
        <button type="button" class="meta-chip" @click="showMoodPicker = true">
          <span class="meta-ic">{{ mood ? MOOD_OPTIONS.find((o) => o.label === mood)?.emoji : '😊' }}</span>
          {{ mood || '心情' }}
          <span class="meta-chev">›</span>
        </button>
        <button type="button" class="meta-chip" @click="showWeatherPicker = true">
          <span class="meta-ic">{{ weather ? WEATHER_OPTIONS.find((o) => o.label === weather)?.emoji : '☀️' }}</span>
          {{ weather || '天气' }}
          <span class="meta-chev">›</span>
        </button>
      </div>

      <!-- 图片 -->
      <div class="mt-4">
        <p class="form-label mb-2">图片（最多 9 张）</p>
        <MediaPicker v-model="mediaPaths" dir="diary" :max="9" />
      </div>

      <!-- 日期 -->
      <div class="mt-4">
        <p class="form-label mb-2">日期</p>
        <button type="button" class="field-row" @click="showDatePicker = true">
          <span>{{ recordDate }}</span>
          <span class="meta-chev">›</span>
        </button>
      </div>

      <!-- 位置 -->
      <div class="mt-4">
        <p class="form-label mb-2">位置</p>
        <button type="button" class="field-row" @click="onLocate">
          <span>{{ location?.locationName ?? '未添加' }}</span>
          <span class="meta-chev">{{ locating ? '定位中…' : '›' }}</span>
        </button>
      </div>

      <!-- 标签 -->
      <div v-if="tags.length > 0" class="mt-4">
        <p class="form-label mb-2">标签</p>
        <div class="flex flex-wrap gap-2">
          <TagChip
            v-for="tag in tags"
            :key="tag.id"
            :name="tag.name"
            :color="tag.color"
            :active="tagIds.includes(tag.id)"
            class="pressable"
            @click="toggleTag(tag.id)"
          />
        </div>
      </div>

      <button
        type="button"
        class="action-bar mt-6 rounded-large border border-line bg-surface py-3.5 text-caption font-semibold text-ink"
        @click="onSubmit"
      >
        {{ saving ? '保存中…' : '保存' }}
      </button>
    </div>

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
.save-btn {
  height: 32px;
  padding: 0 16px;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: var(--color-primary);
  border: none;
  border-radius: 16px;
  box-shadow: 0 4px 12px rgb(79 70 229 / 30%);
  cursor: pointer;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 16px;
  margin-bottom: 12px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 16px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.title-input {
  flex: 1;
  min-width: 0;
  font-size: 17px;
  font-weight: 700;
  color: var(--color-ink);
  background: none;
  border: none;
  outline: none;
}

.title-input::placeholder {
  color: var(--color-ink-4);
  font-weight: 700;
}

.title-tag {
  flex-shrink: 0;
  padding: 2px 8px;
  font-size: 11px;
  font-weight: 700;
  color: var(--color-primary);
  background: var(--tint-indigo);
  border-radius: 7px;
}

.vis-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 0 4px;
  margin-bottom: 12px;
}

.vis-label {
  font-size: 12px;
  color: var(--color-ink-3);
}

.vis-seg {
  display: inline-flex;
  padding: 3px;
  background: #eef0f4;
  border-radius: 14px;
}

.vis-item {
  padding: 5px 14px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-ink-3);
  background: none;
  border: none;
  border-radius: 11px;
  cursor: pointer;
}

.vis-item--on {
  color: var(--color-primary);
  background: var(--color-surface);
  box-shadow: 0 2px 6px rgb(26 26 34 / 8%);
}

.content-card {
  position: relative;
  padding: 18px 16px;
  margin-bottom: 12px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.content-input {
  display: block;
  width: 100%;
  min-height: 180px;
  font-size: 15px;
  line-height: 1.75;
  color: var(--color-ink-2);
  background: none;
  border: none;
  outline: none;
  resize: none;
}

.content-input::placeholder {
  color: var(--color-ink-4);
}

.rewrite-btn {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 9px 14px;
  margin-top: 10px;
  margin-left: auto;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: var(--color-primary);
  border: none;
  border-radius: 18px;
  box-shadow: 0 4px 12px rgb(79 70 229 / 40%);
  cursor: pointer;
}

.rewrite-btn:disabled {
  opacity: 0.7;
}

.rewrite-ic {
  font-size: 14px;
}

.meta-row {
  display: flex;
  gap: 6px;
  margin-bottom: 12px;
}

.meta-chip {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 6px 11px;
  font-size: 12px;
  color: var(--color-ink-3);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 10px;
  cursor: pointer;
}

.meta-ic {
  font-size: 13px;
}

.meta-chev {
  color: #c5c9d3;
  font-size: 12px;
}

.field-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 14px 16px;
  font-size: 14px;
  color: var(--color-ink);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 16px;
  cursor: pointer;
}
</style>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useRoute, useRouter } from 'vue-router'

import { streamAiRewrite } from '@/api/ai'
import { createDiary, fetchDiaryDetail, updateDiary } from '@/api/diary'
import { reverseGeocode } from '@/api/location'
import { ApiError } from '@/api/request'
import { createTag, fetchUserTags } from '@/api/tag'
import { fetchCurrentWeather } from '@/api/weather'
import { TagModule } from '@/constants/enums'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmojiPickerPopup from '@/components/ui/EmojiPickerPopup.vue'
import MediaPicker from '@/components/ui/MediaPicker.vue'
import AiMarkdown from '@/components/ai/AiMarkdown.vue'
import { MOOD_OPTIONS, VISIBILITY_OPTIONS, Visibility, WEATHER_OPTIONS, mapWeatherText } from '@/constants/enums'
import type { CreateDiaryPayload, DiaryItem, DiaryLocationInput, TagItem } from '@/types/domain'
import { formatDate } from '@/utils/format'
import { currentPosition } from '@/utils/geolocation'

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
const showTagPicker = ref(false)
const rewriting = ref(false)
let rewriteController: { close(): void } | null = null
let rewriteOriginal = ''

/** 正文编辑/预览双态：AI 润写输出 markdown，textarea 显示裸符号，预览态用 AiMarkdown 渲染 */
const previewMode = ref(false)

function toggleContentMode(): void {
  previewMode.value = !previewMode.value
  if (!previewMode.value) {
    // 切回编辑态时 textarea 高度按内容重新撑开
    nextTick(autoResize)
  }
}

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

/** 属性卡标签行的摘要文案 */
const tagSummary = computed(() => {
  if (tagIds.value.length === 0) return '未添加'
  const names = tags.value
    .filter((tag) => tagIds.value.includes(tag.id))
    .map((tag) => tag.name)
  return names.length <= 3 ? names.join('、') : `${names.slice(0, 3).join('、')} 等${names.length}个`
})

/** 弹窗右上角「清空」：一次清掉全部已选（null 为清空哨兵） */
function toggleTag(id: string | null): void {
  if (id === null) {
    tagIds.value = []
    return
  }
  const index = tagIds.value.indexOf(id)
  if (index >= 0) {
    tagIds.value.splice(index, 1)
  } else {
    tagIds.value.push(id)
  }
}

async function onLocate(): Promise<void> {
  locating.value = true
  try {
    const position = await currentPosition(8000)
    try {
      const { latitude, longitude } = position.coords
      const data = await reverseGeocode(latitude, longitude)
      // adcode 只用于查天气，不落库（DiaryLocationInput 不含该字段）
      const { adcode, ...locationInput } = data
      location.value = {
        ...locationInput,
        // 逆地理接口不回 locationName，展示层用详细地址兜底
        locationName: data.locationName || data.address,
        latitude,
        longitude,
        sourceType: 1
      }
      // 天气是锦上添花：失败静默，且不覆盖用户已手选的天气
      if (adcode && !weather.value) {
        try {
          const now = await fetchCurrentWeather(adcode)
          const mapped = mapWeatherText(now.text)
          if (mapped && !weather.value) {
            weather.value = mapped
          }
        } catch {
          // 天气接口失败不影响定位结果
        }
      }
    } catch {
      showFailToast('定位解析失败')
    } finally {
      locating.value = false
    }
  } catch (error) {
    showFailToast(error instanceof Error ? error.message : '定位失败，请检查权限')
  } finally {
    locating.value = false
  }
}

/** AI 润写：调后端流式接口，逐字替换正文；流式期间切预览态实时渲染 markdown */
function onAiRewrite(): void {
  const original = content.value.trim()
  if (!original) {
    showFailToast('先写点内容再润写')
    return
  }
  rewriteOriginal = original
  rewriting.value = true
  content.value = ''
  previewMode.value = true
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

/** 内容框自适应增高：默认三行，超出后内部滚动，封顶 max-height */
const contentEl = ref<HTMLTextAreaElement | null>(null)
function autoResize(): void {
  const el = contentEl.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${el.scrollHeight}px`
}

onMounted(() => {
  void loadTags()
  if (isEdit.value) {
    void loadDetail(editingId.value)
  } else {
    applyAiDraftPrefill()
  }
})

/**
 * AI 日记草稿预填（B3，契约 6.1.2 draft_diary）：
 * AiDiaryDraftCard 确认后经 query 带入 aiTitle/aiBody/aiTags/aiMood。
 * 标签名匹配已有日记标签打勾，匹配不到的自动建标签（moduleType=日记）。
 */
async function applyAiDraftPrefill(): Promise<void> {
  const aiTitle = typeof route.query.aiTitle === 'string' ? route.query.aiTitle : ''
  const aiBody = typeof route.query.aiBody === 'string' ? route.query.aiBody : ''
  if (aiTitle === '' && aiBody === '') {
    return
  }
  title.value = aiTitle
  content.value = aiBody
  const aiMood = typeof route.query.aiMood === 'string' ? route.query.aiMood : ''
  const matchedMood = MOOD_OPTIONS.find((option) => aiMood.includes(option.label))
  mood.value = matchedMood ? matchedMood.label : aiMood

  const aiTags = typeof route.query.aiTags === 'string' ? route.query.aiTags : ''
  const names = aiTags.split(/、|,|，/).map((name) => name.trim()).filter(Boolean)
  if (names.length === 0) {
    return
  }
  await loadTags()
  const byName = new Map(tags.value.map((tag) => [tag.name, tag]))
  for (const name of names) {
    const existing = byName.get(name)
    if (existing) {
      if (!tagIds.value.includes(existing.id)) {
        tagIds.value.push(existing.id)
      }
      continue
    }
    try {
      const created = await createTag({ name, moduleType: TagModule.DIARY })
      tags.value.push(created)
      tagIds.value.push(created.id)
    } catch {
      // 建标签失败不阻塞预填，草稿正文已就位
    }
  }
  // 预填完成即清 query，刷新/回退不重复建标签
  router.replace({ query: { ...route.query, aiTitle: undefined, aiBody: undefined, aiTags: undefined, aiMood: undefined } })
}
</script>

<template>
  <div class="page-shell--flat pb-10">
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
      <!-- 正文卡：标题 + 谁可以看 + 内容 + AI 润写 -->
      <div class="content-card">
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

        <textarea
          v-if="!previewMode"
          ref="contentEl"
          v-model="content"
          class="content-input"
          rows="3"
          placeholder="今天发生了什么…"
          maxlength="5000"
          @input="autoResize"
        />
        <div v-else class="content-preview">
          <AiMarkdown v-if="content" :text="content" />
          <p v-else class="content-preview--empty">暂无内容</p>
        </div>
        <div class="content-actions">
          <button
            type="button"
            class="mode-btn"
            :disabled="rewriting"
            @click="toggleContentMode"
          >
            {{ previewMode ? '✏️ 编辑' : '👁️ 预览' }}
          </button>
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
      </div>

      <!-- 图片 -->
      <div class="panel mt-4">
        <p class="panel-label">图片 <span class="panel-hint">最多 9 张</span></p>
        <MediaPicker v-model="mediaPaths" dir="diary" :max="9" />
      </div>

      <!-- 属性卡：日期 / 位置 / 心情 / 天气 -->
      <div class="attr-card mt-4">
        <button type="button" class="attr-row" @click="showDatePicker = true">
          <span class="attr-label">📅 日期</span>
          <span class="attr-value">{{ recordDate }}<span class="meta-chev">›</span></span>
        </button>
        <button type="button" class="attr-row" @click="onLocate">
          <span class="attr-label">📍 位置</span>
          <span class="attr-value">{{ location?.locationName ?? '未添加' }}<span class="meta-chev">{{ locating ? '定位中…' : '›' }}</span></span>
        </button>
        <button type="button" class="attr-row" @click="showMoodPicker = true">
          <span class="attr-label">{{ mood ? MOOD_OPTIONS.find((o) => o.label === mood)?.emoji : '😊' }} 心情</span>
          <span class="attr-value">{{ mood || '此刻的心情' }}<span class="meta-chev">›</span></span>
        </button>
        <button type="button" class="attr-row" @click="showWeatherPicker = true">
          <span class="attr-label">{{ weather ? WEATHER_OPTIONS.find((o) => o.label === weather)?.emoji : '☀️' }} 天气</span>
          <span class="attr-value">{{ weather || '今天的天气' }}<span class="meta-chev">›</span></span>
        </button>
        <button v-if="tags.length > 0" type="button" class="attr-row" @click="showTagPicker = true">
          <span class="attr-label">🏷️ 标签</span>
          <span class="attr-value">{{ tagSummary }}<span class="meta-chev">›</span></span>
        </button>
      </div>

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

    <!-- 标签多选弹窗 -->
    <van-popup v-model:show="showTagPicker" position="bottom" round closeable>
      <div class="px-5 pb-6 pt-3">
        <div class="flex items-baseline justify-between pr-7">
          <p class="text-section font-bold text-ink">选择标签</p>
          <p class="text-caption text-ink-4">共 {{ tags.length }} 个</p>
        </div>
        <div class="mt-4 flex flex-wrap gap-2">
          <button
            v-for="tag in tags"
            :key="tag.id"
            type="button"
            class="tag-option"
            :class="{ 'tag-option--on': tagIds.includes(tag.id) }"
            @click="toggleTag(tag.id)"
          >
            <span class="tag-dot" :style="{ background: tag.color || 'var(--color-ink-4)' }" />
            <span
              class="tag-name"
              :style="!tagIds.includes(tag.id) && tag.color ? { color: tag.color } : undefined"
            >
              {{ tag.name }}
            </span>
            <svg
              v-if="tagIds.includes(tag.id)"
              class="tag-check"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="3"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <path d="M20 6L9 17l-5-5" />
            </svg>
          </button>
        </div>
        <div class="mt-4 flex gap-3">
          <van-button block round plain type="primary" @click="showTagPicker = false">
            取消
          </van-button>
          <van-button block round type="primary" @click="showTagPicker = false">
            确定{{ tagIds.length > 0 ? `（已选 ${tagIds.length}）` : '' }}
          </van-button>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<style scoped>
.title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 10px;
  margin-bottom: 10px;
  border-bottom: 1px solid var(--color-surface-soft);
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
  padding-bottom: 12px;
  margin-bottom: 12px;
  border-bottom: 1px solid var(--color-surface-soft);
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
  height: auto;
  min-height: 84px;
  max-height: 320px;
  overflow-y: auto;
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

/* 预览态：与 textarea 同尺寸约束，markdown 渲染 */
.content-preview {
  min-height: 84px;
  max-height: 320px;
  overflow-y: auto;
  font-size: 15px;
  line-height: 1.75;
  color: var(--color-ink-2);
}

.content-preview--empty {
  color: var(--color-ink-4);
}

.content-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
}

.mode-btn {
  padding: 9px 12px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink-2);
  background: var(--color-surface-soft);
  border: 1px solid var(--color-line);
  border-radius: 18px;
  cursor: pointer;
}

.mode-btn:disabled {
  opacity: 0.5;
}

.rewrite-btn {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 9px 14px;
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

/* 属性卡：日期/位置/心情/天气 合并为一张卡片，行内左侧 label 右侧值 */
.attr-card {
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 16px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.attr-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
  padding: 13px 16px;
  background: none;
  border: none;
  border-bottom: 1px solid var(--color-surface-soft);
  cursor: pointer;
}

.attr-row:last-child {
  border-bottom: none;
}

.attr-label {
  flex-shrink: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-ink);
}

.attr-value {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
  overflow: hidden;
  font-size: 13px;
  color: var(--color-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.meta-chev {
  color: #c5c9d3;
  font-size: 12px;
}

.attr-value .meta-chev {
  flex-shrink: 0;
}

/* 通用面板：图片/标签区，统一卡片外观（与 attr-card 同风格） */
.panel {
  padding: 14px 16px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 16px;
  box-shadow: 0 2px 10px rgb(26 26 34 / 4%);
}

.panel-label {
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-ink-2);
}

.panel-hint {
  font-size: 11px;
  font-weight: 400;
  color: var(--color-ink-4);
}

/* 标签弹窗内的小号可点标签：彩点 + 名称，选中加对勾 */
.tag-option {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  font-size: 13px;
  font-weight: 500;
  color: var(--color-ink-2);
  background: var(--color-surface-soft);
  border: 1px solid var(--color-line);
  border-radius: 999px;
  transition: all 150ms ease;
}

.tag-option:active {
  transform: scale(0.96);
}

.tag-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  flex-shrink: 0;
}

.tag-option--on {
  color: var(--color-primary);
  background: var(--tint-indigo);
  border-color: var(--color-primary);
}

.tag-option--on .tag-name {
  color: var(--color-primary) !important;
}

.tag-check {
  width: 12px;
  height: 12px;
  color: var(--color-primary);
}

/* 保存大按钮：主色实底，与导航栏保存呼应 */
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

.save-btn:disabled {
  opacity: 0.7;
  cursor: default;
}
</style>

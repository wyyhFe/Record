<script setup lang="ts">
/**
 * AI 日记草稿预览卡（契约 6.1.2 draft_diary 出参）。
 *
 * 不再跳转编辑页：卡片只做预览（标题/心情/标签摘要），日记正文直接在
 * AI 消息正文里展示；用户点「一键写入日记」后由父组件直接调 createDiary
 * 落库（recordDate=今天、visibility=私密），写完卡片即消失。
 */
import { computed, ref, watch } from 'vue'

import { MOOD_OPTIONS } from '@/constants/enums'
import type { AiDiaryDraft } from '@/types/ai'
import AiConfirmCard from './AiConfirmCard.vue'

const props = defineProps<{
  draft: AiDiaryDraft
}>()

const emit = defineEmits<{
  (e: 'confirm'): void
  (e: 'cancel'): void
}>()

const title = ref('')
const tagsText = ref('')
const mood = ref('')

watch(
  () => props.draft,
  (draft) => {
    title.value = draft.title ?? ''
    tagsText.value = (draft.suggestedTags ?? []).join('、')
    mood.value = draft.moodHint ?? ''
  },
  { immediate: true }
)

/** 心情建议与内置情绪选项对上时显示 emoji，否则展示原文 */
const moodLabel = computed(() => {
  if (!mood.value) return ''
  const matched = MOOD_OPTIONS.find((option) => mood.value.includes(option.label))
  return matched ? `${matched.emoji} ${matched.label}` : mood.value
})
</script>

<template>
  <AiConfirmCard
    title="AI 日记草稿"
    icon="diary"
    hint="正文已在上方展示，确认后直接写入今天日记（私密可见）"
    confirm-text="一键写入日记"
    @confirm="emit('confirm')"
    @cancel="emit('cancel')"
  >
    <p v-if="title" class="draft-title">{{ title }}</p>
    <div class="draft-meta">
      <span v-if="moodLabel" class="draft-chip">{{ moodLabel }}</span>
      <span v-for="tag in tagsText.split(/、|,|，/).map((t) => t.trim()).filter(Boolean)" :key="tag" class="draft-chip">
        #{{ tag }}
      </span>
    </div>
  </AiConfirmCard>
</template>

<style scoped>
.draft-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-ink);
}

.draft-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.draft-chip {
  padding: 3px 10px;
  font-size: 11px;
  color: var(--color-primary);
  background: var(--color-primary-soft);
  border-radius: 999px;
}
</style>

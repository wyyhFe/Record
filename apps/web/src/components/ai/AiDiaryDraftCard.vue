<script setup lang="ts">
/**
 * AI 日记草稿卡（契约 6.1.2 draft_diary 出参）。
 *
 * 草稿不落库：确认后经 query 把 title/body/tags/mood 带到 /diary/edit 预填，
 * 用户在编辑页自由修改后自己保存（visibility 等敏感字段不由 AI 决定）。
 */
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { MOOD_OPTIONS } from '@/constants/enums'
import type { AiDiaryDraft } from '@/types/ai'
import AiConfirmCard from './AiConfirmCard.vue'
import AiMarkdown from './AiMarkdown.vue'

const props = defineProps<{
  draft: AiDiaryDraft
}>()

const emit = defineEmits<{
  (e: 'cancel'): void
}>()

const router = useRouter()

const title = ref('')
const body = ref('')
const tagsText = ref('')
const mood = ref('')

watch(
  () => props.draft,
  (draft) => {
    title.value = draft.title ?? ''
    body.value = draft.body ?? ''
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

function onConfirm(): void {
  router.push({
    path: '/diary/edit',
    query: {
      aiTitle: title.value.trim(),
      aiBody: body.value.trim(),
      aiTags: tagsText.value.trim(),
      aiMood: mood.value.trim()
    }
  })
}
</script>

<template>
  <AiConfirmCard
    title="AI 日记草稿"
    icon="diary"
    hint="AI 生成的草稿，确认后进入编辑页完善"
    confirm-text="去编辑"
    :confirm-disabled="body.trim() === ''"
    @confirm="onConfirm"
    @cancel="emit('cancel')"
  >
    <p v-if="title" class="draft-title">{{ title }}</p>
    <!-- 草稿正文按 markdown 渲染（AI 草稿带 **加粗**/列表等标记，与详情页展示一致） -->
    <div class="draft-body">
      <AiMarkdown :text="body" />
    </div>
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

.draft-body {
  margin-top: 6px;
  padding: 10px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--color-ink-2);
  background: var(--color-surface-soft);
  border-radius: 10px;
  max-height: 140px;
  overflow-y: auto;
  overscroll-behavior: contain;
}

/* markdown 块在草稿框内贴齐（AiMarkdown 继承字号行高，块级自带间距） */
.draft-body :deep(p) {
  margin: 0 0 6px;
}

.draft-body :deep(p:last-child) {
  margin-bottom: 0;
}

.draft-body :deep(ul),
.draft-body :deep(ol) {
  margin: 4px 0 6px;
  padding-left: 16px;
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

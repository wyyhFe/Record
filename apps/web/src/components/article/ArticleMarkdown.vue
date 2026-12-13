<script setup lang="ts">
/**
 * 文章正文 markdown 渲染：marked 解析 + DOMPurify 消毒 + v-html。
 *
 * 正文是后台 MarkdownEditor 产出的 Markdown 源文，与 AI 流式不同：
 * 内容完整、不流式，不需要半包/松散修复；按博客排版（15px / 1.85 行高）。
 */
import DOMPurify from 'dompurify';
import { computed } from 'vue';
import { marked } from 'marked';

const props = defineProps<{
  /** 待渲染的 markdown 文本 */
  text: string;
}>();

// 外链安全：给所有 <a> 加 target="_blank" + rel="noopener noreferrer"，
// 防新页拿到本页 window 引用（reverse tabnabbing）。
DOMPurify.addHook('afterSanitizeAttributes', (node) => {
  if (node.tagName === 'A') {
    node.setAttribute('target', '_blank');
    node.setAttribute('rel', 'noopener noreferrer');
  }
});

const safe = computed(() => {
  const raw = marked.parse(props.text || '', {
    async: false,
    gfm: true,
    // 博客正文不做「换行即 <br>」（那是聊天语义），保留段落结构
    breaks: false
  });
  return DOMPurify.sanitize(raw, { ADD_ATTR: ['target', 'rel'] });
});
</script>

<template>
  <!-- eslint-disable-next-line vue/no-v-html —— 内容已过 DOMPurify -->
  <div class="article-md" v-html="safe" />
</template>

<style scoped>
.article-md {
  font-size: 15px;
  line-height: 1.85;
  color: var(--color-ink);
  word-break: break-word;
}

.article-md :deep(p) {
  margin: 0 0 12px;
}

.article-md :deep(p:last-child) {
  margin-bottom: 0;
}

.article-md :deep(h1),
.article-md :deep(h2),
.article-md :deep(h3),
.article-md :deep(h4),
.article-md :deep(h5),
.article-md :deep(h6) {
  margin: 18px 0 8px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--color-ink);
}

.article-md :deep(h1) {
  font-size: 20px;
}

.article-md :deep(h2) {
  font-size: 18px;
}

.article-md :deep(h3) {
  font-size: 16px;
}

.article-md :deep(ul),
.article-md :deep(ol) {
  margin: 0 0 12px;
  padding-left: 20px;
}

.article-md :deep(li) {
  margin: 4px 0;
}

.article-md :deep(blockquote) {
  margin: 0 0 12px;
  padding: 2px 0 2px 12px;
  color: var(--color-ink-3);
  border-left: 3px solid var(--color-line);
}

.article-md :deep(img) {
  max-width: 100%;
  height: auto;
  border-radius: var(--radius-small, 6px);
}

.article-md :deep(pre) {
  margin: 0 0 12px;
  padding: 10px 12px;
  overflow-x: auto;
  font-size: 13px;
  background: var(--color-surface-soft);
  border-radius: var(--radius-small, 6px);
}

.article-md :deep(code) {
  padding: 1px 5px;
  font-size: 13px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  background: var(--color-surface-soft);
  border-radius: 4px;
}

.article-md :deep(pre code) {
  padding: 0;
  background: transparent;
}

.article-md :deep(a) {
  color: var(--color-primary);
}

.article-md :deep(table) {
  display: block;
  max-width: 100%;
  margin: 0 0 12px;
  overflow-x: auto;
  border-collapse: collapse;
}

.article-md :deep(th),
.article-md :deep(td) {
  padding: 4px 8px;
  border: 1px solid var(--color-line);
  font-size: 13px;
}

.article-md :deep(hr) {
  margin: 16px 0;
  border: none;
  border-top: 1px solid var(--color-line);
}
</style>

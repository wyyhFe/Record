<script setup lang="ts">
/**
 * AI 正文 markdown 渲染：marked 解析 + DOMPurify 消毒 + v-html。
 *
 * 为什么不用裸插值：AI 会返回 markdown（**加粗**、*斜体*、- 列表、代码块等），
 * 裸插值会把符号原样展示；v-html 必须先 sanitize（AI 返回内容不可信，防 XSS）。
 * 流式期间上游 markdown 可能处于半包状态（未闭合 ```/**），marked 容错解析，
 * 后续增量到达会整段重算，接受轻微闪烁（与主流 AI 客户端一致）。
 */
import DOMPurify from 'dompurify';
import { computed } from 'vue';
import { marked } from 'marked';

const props = defineProps<{
  /** 待渲染的 markdown 文本（流式增量不断增长） */
  text: string;
}>();

// GFM 表格/删除线/自动链接；换行符转 <br>（聊天场景用户期待所见即所得）
marked.setOptions({ gfm: true, breaks: true });

const html = computed(() => DOMPurify.sanitize(marked.parse(props.text, { async: false })));
</script>

<template>
  <!-- eslint-disable-next-line vue/no-v-html —— 内容已过 DOMPurify -->
  <div class="ai-md" v-html="html" />
</template>

<style scoped>
.ai-md {
  /* 气泡外层是 whitespace-pre-wrap（纯文本用），markdown 块间换行符会被重复渲染，这里归位 */
  white-space: normal;
  font-size: inherit;
  line-height: inherit;
  color: inherit;
  word-break: break-word;
}

/* markdown 元素在气泡内贴齐：外层已有 whitespace-pre-wrap，块级元素自带间距，覆盖首尾 */
.ai-md :deep(p) {
  margin: 0 0 6px;
}

.ai-md :deep(p:last-child) {
  margin-bottom: 0;
}

.ai-md :deep(ul),
.ai-md :deep(ol) {
  margin: 4px 0 6px;
  padding-left: 18px;
}

.ai-md :deep(li) {
  margin: 2px 0;
}

.ai-md :deep(strong) {
  font-weight: 700;
  color: var(--color-ink);
}

.ai-md :deep(em) {
  font-style: italic;
}

.ai-md :deep(code) {
  padding: 1px 5px;
  font-size: 12px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  background: var(--color-surface-soft);
  border-radius: 4px;
}

.ai-md :deep(pre) {
  margin: 6px 0;
  padding: 8px 10px;
  overflow-x: auto;
  background: var(--color-surface-soft);
  border-radius: 8px;
}

.ai-md :deep(pre code) {
  padding: 0;
  background: transparent;
}

.ai-md :deep(h1),
.ai-md :deep(h2),
.ai-md :deep(h3),
.ai-md :deep(h4) {
  margin: 8px 0 4px;
  font-size: 14px;
  font-weight: 700;
}

.ai-md :deep(blockquote) {
  margin: 4px 0 6px;
  padding-left: 8px;
  border-left: 2px solid var(--color-line);
  color: var(--color-ink-3);
}

.ai-md :deep(table) {
  margin: 6px 0;
  border-collapse: collapse;
}

.ai-md :deep(th),
.ai-md :deep(td) {
  padding: 3px 8px;
  border: 1px solid var(--color-line);
  font-size: 12px;
}

.ai-md :deep(hr) {
  margin: 6px 0;
  border: none;
  border-top: 1px solid var(--color-line);
}

.ai-md :deep(a) {
  color: var(--color-primary);
}
</style>

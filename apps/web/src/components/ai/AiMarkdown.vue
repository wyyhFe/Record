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

// 外链安全：给所有 <a> 加 target="_blank" + rel="noopener noreferrer"，
// 防新页拿到本页 window 引用（reverse tabnabbing）。ADD_ATTR 允许这两个属性通过消毒。
DOMPurify.addHook('afterSanitizeAttributes', (node) => {
  if (node.tagName === 'A') {
    node.setAttribute('target', '_blank');
    node.setAttribute('rel', 'noopener noreferrer');
  }
});

/**
 * 行中块级标记兜底：模型经常把标题塞在句中（"……更完整。 ## 小节"），
 * 行中的 ## 不在行首，marked 不识别 → 裸显示符号。这里在句中出现的
 * " ## " 前补换行，让标题/引用/列表标记总是落在行首。
 * （代码块内的此类文本可能被误切，聊天场景可接受）
 */
function normalizeLooseMarkdown(text: string): string {
  return text
    .replace(/([^\n#])\s+(#{1,6}\s)/g, '$1\n\n$2')
    .replace(/([^\n>])\s+(>\s)/g, '$1\n\n$2')
    .replace(/([^\n>])[ \t]+([-*+]\s)/g, '$1\n$2');
}

/**
 * 流式半包兜底：AI 流式输出到一半时 ** 或 * 可能还没闭合，marked 会把它
 * 后面所有文本错误渲染成加粗/斜体（直到遇到下一个同符号才结束）。
 * 这里数一下 ** / * 的奇偶，奇数说明有未闭合的开标记，局部补一个闭合符号
 * 让已生成内容保持可读；只作用于本次渲染的副本，不改原始数据。
 */
function closeDanglingEmphasis(text: string): string {
  let result = text;
  const boldCount = (result.match(/\*\*/g) ?? []).length;
  if (boldCount % 2 === 1) {
    result += '**';
  }
  // 剥掉已经配对的 ** 后再数单 *，避免把 ** 里的星号重复计入
  const italicCount = (result.replace(/\*\*/g, '').match(/(?<!\*)\*(?!\*)/g) ?? []).length;
  if (italicCount % 2 === 1) {
    result += '*';
  }
  return result;
}

const html = computed(() => {
  const raw = marked.parse(closeDanglingEmphasis(normalizeLooseMarkdown(props.text)), {
    async: false,
  });
  return DOMPurify.sanitize(raw, { ADD_ATTR: ['target', 'rel'] });
});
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
  /* 表格在窄气泡里会超宽，滚动只发生在表格容器内，不撑破气泡 */
  display: block;
  max-width: 100%;
  margin: 6px 0;
  overflow-x: auto;
  border-collapse: collapse;
}

.ai-md :deep(th),
.ai-md :deep(td) {
  padding: 3px 8px;
  border: 1px solid var(--color-line);
  font-size: 12px;
}

/* AI 内容里的图片：限宽保比例，不撑破气泡；加载失败留高度 */
.ai-md :deep(img) {
  max-width: 100%;
  height: auto;
  border-radius: 6px;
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

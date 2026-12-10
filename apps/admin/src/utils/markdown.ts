/**
 * 把 Markdown 源文压成纯文本摘要。
 *
 * 列表卡片只展示一段纯文本：直接塞源文会把 `## 标题` `**加粗**` `[链接](url)`
 * 这类语法原样显示出来，所以先剥掉符号再截断。只用于展示，不要用它生成写回后端的内容。
 */
export function markdownExcerpt(source: string, maxLength = 100): string {
  if (!source) return "";

  const text = source
    // 代码块整段丢掉：摘要里出现一段代码没有意义
    .replace(/```[\s\S]*?```/g, " ")
    .replace(/~~~[\s\S]*?~~~/g, " ")
    // 图片没有文字可留，链接只留可读文字
    .replace(/!\[[^\]]*\]\([^)]*\)/g, " ")
    .replace(/\[([^\]]*)\]\([^)]*\)/g, "$1")
    // 行内代码保留内容，HTML 标签整体去掉
    .replace(/`([^`]*)`/g, "$1")
    .replace(/<[^>]+>/g, " ")
    // 行首标记：标题 / 引用 / 列表 / 任务勾选框 / 有序列表
    .replace(
      /^\s{0,3}(?:#{1,6}\s+|>\s?|[-*+]\s+(?:\[[ xX]\]\s+)?|\d+[.)]\s+)/gm,
      ""
    )
    // 分割线
    .replace(/^\s{0,3}([-*_])\s*(?:\1\s*){2,}$/gm, " ")
    // 强调符号：先处理双符号，否则 ** 会被单符号规则拆坏
    .replace(/(\*\*|__)(.*?)\1/g, "$2")
    .replace(/(\*|_)(.*?)\1/g, "$2")
    .replace(/~~(.*?)~~/g, "$1")
    // 表格的分隔行（| --- | :--: |）整行丢掉，否则会留一串短横线
    .replace(/^[ \t]*\|?[\s:|-]+\|?[ \t]*$/gm, " ")
    // 表格竖线
    .replace(/\|/g, " ")
    // 收尾压缩空白
    .replace(/\s+/g, " ")
    .trim();

  if (text.length <= maxLength) return text;
  return `${text.slice(0, maxLength).trimEnd()}…`;
}

package com.record.modules.article.util;

import java.util.regex.Pattern;

/**
 * Markdown 工具：剥语法标记取纯文本、摘要。
 * 正文按 Markdown 源文落库（{@code @wyyhfe/lr-markdown-editor} 输出），纯文本用于摘要兜底。
 */
public final class MarkdownTextUtil {

    /** 代码块围栏行。 */
    private static final Pattern FENCE_PATTERN = Pattern.compile("(?m)^\\s*```[ \\t]*.*$");
    /** 图片 ![alt](url) → alt。 */
    private static final Pattern IMAGE_PATTERN = Pattern.compile("!\\[([^\\]]*)]\\([^)]*\\)");
    /** 链接 [text](url) → text。 */
    private static final Pattern LINK_PATTERN = Pattern.compile("\\[([^\\]]*)]\\([^)]*\\)");
    /** 行内标记：反引号 / 加粗 / 斜体 / 删除线。 */
    private static final Pattern INLINE_MARKUP_PATTERN = Pattern.compile("[`~]+|\\*{1,3}|_{1,3}");
    /** 行首标记：标题 # / 引用 > / 列表 - * + / 有序 1. 。 */
    private static final Pattern LINE_LEAD_PATTERN =
            Pattern.compile("(?m)^[ \\t]*(#{1,6}[ \\t]+|>[ \\t]*|[-*+][ \\t]+|\\d+[.)][ \\t]+)");
    /** HTML 标签兜底。 */
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("(?s)<[^>]+>");
    private static final Pattern BLANK_PATTERN = Pattern.compile("[\\s\\u00a0]+");

    private MarkdownTextUtil() {
    }

    /**
     * Markdown → 纯文本（剥语法标记、还原常见实体、折叠空白）。
     */
    public static String toPlainText(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        String text = markdown;
        text = FENCE_PATTERN.matcher(text).replaceAll(" ");
        text = IMAGE_PATTERN.matcher(text).replaceAll("$1");
        text = LINK_PATTERN.matcher(text).replaceAll("$1");
        text = INLINE_MARKUP_PATTERN.matcher(text).replaceAll("");
        text = LINE_LEAD_PATTERN.matcher(text).replaceAll("");
        text = HTML_TAG_PATTERN.matcher(text).replaceAll(" ");
        text = decodeEntities(text);
        return BLANK_PATTERN.matcher(text).replaceAll(" ").trim();
    }

    /**
     * 取纯文本摘要（不足 max 原样返回，超出加省略号）。
     */
    public static String summaryOf(String text, int max) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    private static String decodeEntities(String text) {
        return text.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&#x2F;", "/");
    }
}

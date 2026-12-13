package com.record.modules.article.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("MarkdownTextUtil 单元测试")
class MarkdownTextUtilTest {

    @Test
    @DisplayName("剥 Markdown 语法标记取纯文本")
    void toPlainText_stripsMarkdown() {
        String md = "# 标题\n**加粗** 和 *斜体* 与 `代码`\n\n- 列表项\n> 引用\n\n[链接](https://a.b) ![图](img.png)";
        assertEquals("标题 加粗 和 斜体 与 代码 列表项 引用 链接 图", MarkdownTextUtil.toPlainText(md));
    }

    @Test
    @DisplayName("空输入返回空串")
    void toPlainText_blankReturnsEmpty() {
        assertEquals("", MarkdownTextUtil.toPlainText(""));
        assertEquals("", MarkdownTextUtil.toPlainText(null));
    }

    @Test
    @DisplayName("摘要截断加省略号，不足返回原文")
    void summaryOf_truncates() {
        assertEquals("abcde…", MarkdownTextUtil.summaryOf("abcdefgh", 5));
        assertEquals("abc", MarkdownTextUtil.summaryOf("abc", 5));
        assertNull(MarkdownTextUtil.summaryOf("", 5));
    }
}

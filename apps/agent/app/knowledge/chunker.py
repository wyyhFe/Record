"""文本切片 —— 对齐 Java KnowledgeTextSplitter.splitText / findSentenceBoundary。

按句读边界切分，尽量保留语义完整；切片大小/重叠由配置（rag.chunk_size/rag.chunk_overlap）控制。
与 Java 逐字节对齐，保证同一篇文档在 Java / Python 两侧切出相同 chunk。
"""

from __future__ import annotations

# 句末/强分隔（优先级从高到低）
_NEWLINE_CHARS = "\n\r"
_SENTENCE_END_CHARS = "。．！？!?；;"
_CLAUSE_CHARS = "，,、；;"
_BOUNDARY_WINDOW = 50


def find_sentence_boundary(text: str, position: int, search_from: int) -> int:
    """在 [search_from, position) 区间内回扫最近的分隔符，返回分隔符之后的下标；找不到返回 position。

    与 Java findSentenceBoundary 一致：换行 > 句末标点 > 从句标点。
    """
    if search_from < 0:
        search_from = 0
    # 换行
    for i in range(position - 1, search_from - 1, -1):
        if text[i] in _NEWLINE_CHARS:
            return i + 1
    # 句末标点
    for i in range(position - 1, search_from - 1, -1):
        if text[i] in _SENTENCE_END_CHARS:
            return i + 1
    # 从句标点
    for i in range(position - 1, search_from - 1, -1):
        if text[i] in _CLAUSE_CHARS:
            return i + 1
    return position


def split_text(text: str, size: int, overlap: int) -> list[str]:
    """按 size/overlap 切片，尽量在句读边界断开；返回非空 chunk 列表（已 strip）。"""
    if not text or not text.strip():
        return []
    if size <= 0:
        size = 600
    if overlap < 0 or overlap >= size:
        overlap = min(overlap, size // 2)

    text_len = len(text)
    chunks: list[str] = []
    start = 0
    while start < text_len:
        end = min(start + size, text_len)
        if end < text_len:
            search_from = max(start, end - _BOUNDARY_WINDOW)
            break_at = find_sentence_boundary(text, end, search_from)
            if break_at > start:
                end = break_at
        chunk = text[start:end].strip()
        if chunk:
            chunks.append(chunk)
        new_start = end - overlap
        if new_start <= start:
            # 防御：重叠过大导致原地踏步（理论上下面的 new_start>=start 已保证推进，这里兜底）
            new_start = end
        start = new_start
        if start >= text_len:
            break
    return chunks
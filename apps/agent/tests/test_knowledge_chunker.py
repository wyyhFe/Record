"""知识库切片算法测试 —— 验证 split_text / find_sentence_boundary 与 Java KnowledgeTextSplitter 对齐。"""

from __future__ import annotations

from app.knowledge.chunker import find_sentence_boundary, split_text


def test_split_text_empty_returns_empty():
    assert split_text("", 600, 100) == []
    assert split_text("   \n  ", 600, 100) == []


def test_split_text_short_single_chunk():
    text = "这是一段很短的文本。"
    chunks = split_text(text, 600, 100)
    assert chunks == [text]


def test_split_text_respects_size():
    # 20 个字符，size=10 → 至少切成 2 块，每块 <=10（strip 后）
    text = "a" * 20
    chunks = split_text(text, 10, 0)
    assert len(chunks) >= 2
    assert all(len(c) <= 10 for c in chunks)


def test_split_text_prefers_sentence_boundary():
    # size=20，第 20 个字符附近有句号，应优先在句号后断开
    text = "第一句。" + "x" * 30
    chunks = split_text(text, 20, 0)
    # 第一块应以句号结尾（句子边界优先）
    assert chunks[0].endswith("。") or len(chunks[0]) < 20


def test_split_text_overlap_advances():
    # 有重叠时也要推进，不能死循环
    text = "甲" * 100
    chunks = split_text(text, 30, 10)
    assert len(chunks) >= 3
    assert all(c for c in chunks)


def test_find_sentence_boundary_newline():
    text = "abc\ndef"
    # position=7（末尾），从 0 回扫 → 换行在 index 3，返回 4
    assert find_sentence_boundary(text, 7, 0) == 4


def test_find_sentence_boundary_sentence_punct():
    text = "你好。世界"
    # position=5，句号在 index 2 → 返回 3
    assert find_sentence_boundary(text, 5, 0) == 3


def test_find_sentence_boundary_none_returns_position():
    text = "abcdef"
    assert find_sentence_boundary(text, 3, 0) == 3
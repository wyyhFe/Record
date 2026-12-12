"""工具层纯函数单测（不依赖 DB/网络）。

覆盖契约见 docs/specs/agent-integration-plan.md（SSE 帧 / ToolResult + draft_diary）：
- SSE 帧：单行 JSON、tool_call/tool_result 配对、summary 截断 ≤60
- run_tool：未知工具与执行异常收口为 ok=False
- 注册表：draft_diary 登记的 schema 形状
"""

from __future__ import annotations

import json
from unittest.mock import patch

from app.ai.graph import tools as gt


class TestSseFrames:
    def test_tool_call_single_line_json(self) -> None:
        frame = gt.sse_tool_call("draft_diary", {"text": "和朋友爬山"})
        assert frame.startswith("event: tool_call\ndata: ")
        assert frame.endswith("\n\n")
        payload = json.loads(frame.split("data: ", 1)[1].strip())
        assert payload == {"name": "draft_diary", "args": {"text": "和朋友爬山"}}
        # 单行合法 JSON：data 段不允许换行
        data_segment = frame.split("data: ", 1)[1]
        assert "\n" not in data_segment.strip()

    def test_tool_call_no_ascii_escaping(self) -> None:
        frame = gt.sse_tool_call("t", {"keyword": "吃饭"})
        assert "吃饭" in frame  # ensure_ascii=False
        assert "\\u" not in frame

    def test_tool_result_pairs_by_name_and_ok(self) -> None:
        result = gt.ToolResult(name="draft_diary", ok=True, summary="ok", data={})
        payload = json.loads(gt.sse_tool_result(result).split("data: ", 1)[1])
        assert payload == {"name": "draft_diary", "summary": "ok", "ok": True}

    def test_summary_clipped_to_60(self) -> None:
        result = gt.ToolResult(name="t", ok=True, summary="长" * 80, data={})
        payload = json.loads(gt.sse_tool_result(result).split("data: ", 1)[1])
        assert len(payload["summary"]) <= 60

    def test_ai_card_kind_is_diary(self) -> None:
        payload = json.loads(gt.sse_ai_card(gt.DRAFT_DIARY, {"title": "t"}).split("data: ", 1)[1])
        assert payload["kind"] == "diary"

    def test_content_frame_keeps_multiline_markdown(self) -> None:
        frame = gt.sse_content_frame("## 标题\n\n正文")
        assert frame.startswith("event: content\n")
        assert "data: 正文" in frame


class TestDraftDiary:
    def test_empty_text_fails_gracefully(self) -> None:
        result = gt.draft_diary(1, {"text": "  "})
        assert result.ok is False
        assert result.summary

    def test_parses_title_and_body(self) -> None:
        result = gt.draft_diary(1, {"text": "标题：爬山\n正文：和朋友去爬山，累但开心"})
        assert result.ok is True
        assert result.data["title"] == "爬山"
        assert "累但开心" in result.data["body"]

    def test_card_kind_mapping_only_diary(self) -> None:
        assert gt.CARD_KIND_BY_TOOL == {gt.DRAFT_DIARY: "diary"}
        assert frozenset({gt.DRAFT_DIARY}) == gt.PARSE_TOOL_NAMES


class TestRunTool:
    def test_unknown_tool_ok_false(self) -> None:
        result = gt.run_tool(1, "not_exist", {})
        assert result.ok is False
        assert "未知工具" in result.summary

    def test_exception_wrapped_ok_false(self) -> None:
        def boom(_user_id: int, _args: dict) -> gt.ToolResult:
            raise ValueError("x")

        spec = gt.ToolSpec(name="boom_tool", description="", parameters={}, exec=boom)
        with patch.dict(gt._TOOLS, {"boom_tool": spec}):
            result = gt.run_tool(1, "boom_tool", {})
        assert result.ok is False

    def test_writes_call_log_with_tool_name(self, tmp_path) -> None:  # noqa: ARG001
        calls: list[dict] = []

        def _fake_save(session_factory, **kwargs) -> None:
            calls.append(kwargs)

        with patch.object(gt, "save_agent_tool_call_log", _fake_save):
            gt.run_tool(7, gt.DRAFT_DIARY, {}, session_factory=lambda: None)
        assert calls and calls[0]["user_id"] == 7 and calls[0]["tool_name"] == gt.DRAFT_DIARY


class TestRegistry:
    def test_draft_diary_registered_with_schema(self) -> None:
        spec = gt.get_tool(gt.DRAFT_DIARY)
        assert spec is not None
        assert spec.parameters["required"] == ["text"]

    def test_function_schemas_shape(self) -> None:
        schemas = gt.function_schemas()
        assert schemas and schemas[0]["type"] == "function"
        assert schemas[0]["function"]["name"] == gt.DRAFT_DIARY

    def test_only_diary_tool_remains(self) -> None:
        assert {spec.name for spec in gt.all_tools()} == {gt.DRAFT_DIARY}
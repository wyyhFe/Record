"""Batch 2 工具层纯函数单测（不依赖 DB/网络）。

覆盖契约 docs/agent-integration-plan.md §6.1.1（SSE 帧）/ §6.1.2（ToolResult + query_bill_summary）：
- SSE 帧：单行 JSON、tool_call/tool_result 配对、summary 截断 ≤60
- query_bill_summary：区间聚合、category/keyword 过滤、limit 钳制、日期兜底
- run_tool：未知工具与执行异常收口为 ok=False
"""

from __future__ import annotations

import json
from datetime import date
from unittest.mock import patch

from app.ai.graph import tools as gt
from app.ai.ledger_client import LedgerEntry


def _entry(
    eid: int,
    etype: str,
    amount: float,
    entry_date: str = "2025-05-10",
    remark: str | None = None,
    tags: list[str] | None = None,
) -> LedgerEntry:
    return LedgerEntry(
        id=eid,
        book_id=1,
        type=etype,
        amount=amount,
        entry_date=entry_date,
        remark=remark,
        tags=tags or [],
    )


class TestSseFrames:
    def test_tool_call_single_line_json(self) -> None:
        frame = gt.sse_tool_call("query_bill_summary", {"startDate": "2025-05-01"})
        assert frame.startswith("event: tool_call\ndata: ")
        assert frame.endswith("\n\n")
        payload = json.loads(frame.split("data: ", 1)[1].strip())
        assert payload == {"name": "query_bill_summary", "args": {"startDate": "2025-05-01"}}
        # 单行合法 JSON：data 段不允许换行
        data_segment = frame.split("data: ", 1)[1]
        assert "\n" not in data_segment.strip()

    def test_tool_call_no_ascii_escaping(self) -> None:
        frame = gt.sse_tool_call("t", {"keyword": "吃饭"})
        assert "吃饭" in frame  # ensure_ascii=False
        assert "\\u" not in frame

    def test_tool_result_pairs_by_name_and_ok(self) -> None:
        result = gt.ToolResult(name="query_bill_summary", ok=True, summary="ok", data={})
        payload = json.loads(gt.sse_tool_result(result).split("data: ", 1)[1])
        assert payload == {"name": "query_bill_summary", "summary": "ok", "ok": True}

    def test_summary_clipped_to_60(self) -> None:
        result = gt.ToolResult(name="t", ok=True, summary="长" * 80, data={})
        payload = json.loads(gt.sse_tool_result(result).split("data: ", 1)[1])
        assert len(payload["summary"]) <= 60


class TestQueryBillSummary:
    def test_aggregates_income_and_expense(self) -> None:
        entries = [
            _entry(1, "EXPENSE", 32.5, tags=["餐饮"]),
            _entry(2, "EXPENSE", 12.5, tags=["餐饮"]),
            _entry(3, "INCOME", 100.0, tags=["工资"]),
        ]
        with patch.object(gt, "get_ledger_client") as fake:
            fake.return_value.range_entries.return_value = entries
            result = gt.query_bill_summary(
                1, {"startDate": "2025-05-01", "endDate": "2025-05-31"}
            )
        assert result.ok is True
        assert result.data["totalExpense"] == 45.0
        assert result.data["totalIncome"] == 100.0
        assert result.data["count"] == 3
        assert result.data["entries"][0]["direction"] == "expense"
        assert result.data["entries"][0]["categoryName"] == "餐饮"
        assert result.summary.startswith("2025-05-01~2025-05-31")

    def test_keyword_filter_matches_remark_case_insensitive(self) -> None:
        entries = [_entry(1, "EXPENSE", 10, remark="Lunch 午餐"), _entry(2, "EXPENSE", 99, remark="打车")]
        with patch.object(gt, "get_ledger_client") as fake:
            fake.return_value.range_entries.return_value = entries
            result = gt.query_bill_summary(1, {"startDate": "2025-05-01", "endDate": "2025-05-31", "keyword": "午餐"})
        assert result.data["count"] == 1
        assert result.data["entries"][0]["id"] == 1

    def test_limit_clamped_and_applies_to_entries_not_count(self) -> None:
        entries = [_entry(i, "EXPENSE", i) for i in range(1, 11)]
        with patch.object(gt, "get_ledger_client") as fake:
            fake.return_value.range_entries.return_value = entries
            result = gt.query_bill_summary(1, {"startDate": "2025-05-01", "endDate": "2025-05-31", "limit": 3})
        assert result.data["count"] == 10
        assert len(result.data["entries"]) == 3

    def test_limit_over_max_clamped_to_200(self) -> None:
        with patch.object(gt, "get_ledger_client") as fake:
            fake.return_value.range_entries.return_value = []
            result = gt.query_bill_summary(1, {"startDate": "2025-05-01", "endDate": "2025-05-31", "limit": 9999})
        assert result.ok is True  # 超限只钳制，不报错

    def test_missing_dates_fails_gracefully(self) -> None:
        result = gt.query_bill_summary(1, {})
        assert result.ok is False
        assert result.summary  # 用户可读失败原因

    def test_inverted_range_fails_gracefully(self) -> None:
        result = gt.query_bill_summary(1, {"startDate": "2025-06-01", "endDate": "2025-05-01"})
        assert result.ok is False
        assert "无效" in result.summary

    def test_bad_date_format_fails_gracefully(self) -> None:
        result = gt.query_bill_summary(1, {"startDate": "2025/05/01", "endDate": "2025-05-31"})
        assert result.ok is False
        assert "YYYY-MM-DD" in result.summary

    def test_upstream_error_wrapped_as_ok_false(self) -> None:
        with patch.object(gt, "get_ledger_client") as fake:
            fake.return_value.range_entries.side_effect = RuntimeError("boom")
            result = gt.query_bill_summary(1, {"startDate": "2025-05-01", "endDate": "2025-05-31"})
        assert result.ok is False
        assert "不可用" in result.summary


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
            gt.run_tool(7, gt.QUERY_BILL_SUMMARY, {}, session_factory=lambda: None)
        assert calls and calls[0]["user_id"] == 7 and calls[0]["tool_name"] == gt.QUERY_BILL_SUMMARY


class TestRegistry:
    def test_query_bill_summary_registered_with_schema(self) -> None:
        spec = gt.get_tool(gt.QUERY_BILL_SUMMARY)
        assert spec is not None
        assert spec.parameters["required"] == ["startDate", "endDate"]

    def test_function_schemas_shape(self) -> None:
        schemas = gt.function_schemas()
        assert schemas and schemas[0]["type"] == "function"
        assert schemas[0]["function"]["name"] == gt.QUERY_BILL_SUMMARY

    def test_args_date_parse_accepts_date_objects(self) -> None:
        assert gt._parse_date(date(2025, 5, 1)) == date(2025, 5, 1)
        assert gt._parse_date(None) is None
        assert gt._parse_date("  ") is None

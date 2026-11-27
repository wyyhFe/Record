"""LangGraph 工具层 —— 工具注册表 + 只读查账工具（Batch 2，契约 6.1.2）。

职责边界（对齐 docs/agent-integration-plan.md §6.1）：
- 工具即 LangGraph ToolNode 可调用的 Python 函数，统一返回 ToolResult，节点层负责转 SSE 帧。
- userId 由后端会话上下文注入（run_tool/execute_tool 的 user_id 参数），不由 LLM 生成。
- 工具失败不抛异常穿透：统一收口为 ok=False 的 ToolResult，summary 写用户可读原因。
- 查账数据走 Java 内部只读接口（LedgerClient → GET /internal/ledger/range-entries），
  分类聚合（totalIncome/totalExpense/categoryName）由 Python 侧对 entries 归并，Java 不新增端点。

SSE 帧契约（6.1.1）：本模块同时提供帧格式化器（图侧帧输出），供 nodes.py / service.py
桥接层直接调用——tool_call 在执行前发、tool_result 在执行后发，一一对应（同名配对），
data 必须是单行合法 JSON，summary ≤ 60 字符。
"""

from __future__ import annotations

import json
import logging
from collections.abc import Callable
from dataclasses import dataclass
from datetime import date
from typing import Any

from app.ai.call_log import save_agent_tool_call_log
from app.ai.ledger_client import LedgerClient, LedgerEntry, get_ledger_client

logger = logging.getLogger("record.ai.graph.tools")

# 工具契约常量（6.1.1 / 6.1.2）
TOOL_SUMMARY_MAX_LEN = 60
QUERY_BILL_SUMMARY_DEFAULT_LIMIT = 50
QUERY_BILL_SUMMARY_MAX_LIMIT = 200
QUERY_BILL_SUMMARY_SUMMARY_LIMIT = 200  # 折叠条之外透传给 LLM 的明细条数上限

DIRECTION_EXPENSE = "expense"
DIRECTION_INCOME = "income"

# ── ToolResult（契约 6.1.2 统一返回结构）──


@dataclass
class ToolResult:
    """工具统一返回结构；节点层据此转 SSE tool_result 帧并组织 LLM 上下文。"""

    name: str
    ok: bool
    summary: str  # 对应 SSE tool_result.summary（≤60 字符）
    data: dict  # 结构化结果，供 LLM 组织最终回答
    duration_ms: int | None = None


# ── SSE 帧格式化器（契约 6.1.1，图侧帧输出）──


def sse_tool_call(name: str, args: dict) -> str:
    """tool_call 帧：工具执行前发。data 为单行合法 JSON。"""
    return _sse_frame("tool_call", {"name": name, "args": args})


def sse_tool_result(result: ToolResult) -> str:
    """tool_result 帧：工具执行后发，与 tool_call 同名一一对应。"""
    return _sse_frame(
        "tool_result",
        {"name": result.name, "summary": _clip_summary(result.summary), "ok": result.ok},
    )


def _sse_frame(event: str, payload: dict) -> str:
    """组装完整 SSE 事件块；data 必须单行（前端 parseSseBuffer 按 \\n\\n 分块）。"""
    line = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"event: {event}\ndata: {line}\n\n"


def _clip_summary(summary: str) -> str:
    return summary if len(summary) <= TOOL_SUMMARY_MAX_LEN else summary[: TOOL_SUMMARY_MAX_LEN - 1] + "…"


# ── 工具注册表 ──

# 工具元数据：LLM function-calling schema + 执行函数签名统一登记，nodes.py 据此拼 tools 数组。
# exec 签名固定为 (user_id: int, args: dict) -> ToolResult，userId 注入不经过 LLM。
@dataclass(frozen=True)
class ToolSpec:
    name: str
    description: str
    parameters: dict  # JSON Schema（function-calling 用）
    exec: Callable[[int, dict], ToolResult]


def query_bill_summary(user_id: int, args: dict) -> ToolResult:
    """查账工具（场景 #1）：区间流水 + Python 侧分类聚合，返回结构化摘要。"""
    import time

    start = time.monotonic()

    # 入参钳制与兜底：日期缺失/颠倒不抛错，收口为 ok=False 的友好失败
    try:
        start_date = _parse_date(args.get("startDate"))
        end_date = _parse_date(args.get("endDate"))
    except ValueError as exc:
        return ToolResult(
            name=QUERY_BILL_SUMMARY,
            ok=False,
            summary=str(exc),
            data={"entries": [], "count": 0, "totalIncome": 0, "totalExpense": 0},
        )
    if start_date is None or end_date is None:
        return ToolResult(
            name=QUERY_BILL_SUMMARY,
            ok=False,
            summary="缺少查询区间（startDate/endDate），请先向用户确认时间范围",
            data={"entries": [], "count": 0, "totalIncome": 0, "totalExpense": 0},
        )
    if start_date > end_date:
        return ToolResult(
            name=QUERY_BILL_SUMMARY,
            ok=False,
            summary="查询区间无效：开始日期晚于结束日期",
            data={"entries": [], "count": 0, "totalIncome": 0, "totalExpense": 0},
        )

    limit = _resolve_limit(args.get("limit"))
    category_id = args.get("categoryId")
    keyword = str(args["keyword"]).strip() if isinstance(args.get("keyword"), str) else None

    client = get_ledger_client()
    try:
        entries = client.range_entries(
            user_id=user_id,
            book_id=_optional_int(args.get("bookId")),
            start_date=start_date,
            end_date=end_date,
            limit=QUERY_BILL_SUMMARY_SUMMARY_LIMIT,  # 聚合窗口取满，limit 只影响回传明细
        )
    except Exception as exc:  # noqa: BLE001 - 工具失败收口为 ok=False
        logger.warning("query_bill_summary 调用失败: user_id=%s err=%s", user_id, exc)
        return ToolResult(
            name=QUERY_BILL_SUMMARY,
            ok=False,
            summary="账单服务暂时不可用，请稍后重试",
            data={"entries": [], "count": 0, "totalIncome": 0, "totalExpense": 0},
        )

    matched = [
        e
        for e in entries
        if _matches_category(e, category_id) and _matches_keyword(e, keyword)
    ]

    total_income = round(sum(e.amount for e in matched if e.type == "INCOME"), 2)
    total_expense = round(sum(e.amount for e in matched if e.type == "EXPENSE"), 2)
    entry_dicts = [_entry_to_dict(e) for e in matched[:limit]]

    summary = _build_summary(start_date, end_date, total_income, total_expense, len(matched))
    duration_ms = int((time.monotonic() - start) * 1000)
    return ToolResult(
        name=QUERY_BILL_SUMMARY,
        ok=True,
        summary=summary,
        duration_ms=duration_ms,
        data={
            "totalIncome": total_income,
            "totalExpense": total_expense,
            "entries": entry_dicts,
            "count": len(matched),
        },
    )


QUERY_BILL_SUMMARY = "query_bill_summary"

QUERY_BILL_SUMMARY_SPEC = ToolSpec(
    name=QUERY_BILL_SUMMARY,
    description=(
        "查询用户账单流水并聚合收支汇总。适用于“这个月吃饭花了多少”“上周收入多少”等查账问题。"
        "入参为日期区间（YYYY-MM-DD）与可选的分类/关键词筛选；userId 由系统注入，不要编造。"
    ),
    parameters={
        "type": "object",
        "properties": {
            "startDate": {"type": "string", "description": "开始日期 YYYY-MM-DD"},
            "endDate": {"type": "string", "description": "结束日期 YYYY-MM-DD"},
            "categoryId": {"type": "integer", "description": "可选，按分类 ID 过滤"},
            "keyword": {"type": "string", "description": "可选，按备注关键词过滤"},
            "limit": {
                "type": "integer",
                "description": (
                    f"可选，返回明细条数上限（默认 {QUERY_BILL_SUMMARY_DEFAULT_LIMIT}，"
                    f"最大 {QUERY_BILL_SUMMARY_MAX_LIMIT}）"
                ),
            },
        },
        "required": ["startDate", "endDate"],
    },
    exec=query_bill_summary,
)

# 工具注册表：B3 起新工具（parse_bill_intent / draft_diary）在此追加，不改结构。
_TOOLS: dict[str, ToolSpec] = {spec.name: spec for spec in (QUERY_BILL_SUMMARY_SPEC,)}


def get_tool(name: str) -> ToolSpec | None:
    return _TOOLS.get(name)


def all_tools() -> list[ToolSpec]:
    return list(_TOOLS.values())


def function_schemas() -> list[dict]:
    """OpenAI function-calling tools 数组（nodes.py 拼 payload 用）。"""
    return [
        {
            "type": "function",
            "function": {
                "name": spec.name,
                "description": spec.description,
                "parameters": spec.parameters,
            },
        }
        for spec in _TOOLS.values()
    ]


def run_tool(
    user_id: int,
    name: str,
    args: dict,
    *,
    conversation_id: str | None = None,
    session_factory: Callable[[], Any] | None = None,
) -> ToolResult:
    """执行单个工具：登记表分发 → 收口异常 → 写工具调用日志（scene=AGENT_TOOL）。

    节点层调用入口：工具不存在与执行失败统一收口为 ok=False，不向图循环抛异常。
    """
    spec = _TOOLS.get(name)
    if spec is None:
        result = ToolResult(name=name, ok=False, summary=f"未知工具：{name}", data={})
    else:
        safe_args = args if isinstance(args, dict) else {}
        try:
            result = spec.exec(user_id, safe_args)
        except Exception:  # noqa: BLE001 - 工具失败不穿透到图循环
            logger.exception("工具执行异常: %s", name)
            result = ToolResult(name=name, ok=False, summary="工具执行失败，请稍后重试", data={})

    _log_tool_call(
        session_factory,
        user_id=user_id,
        tool_name=name,
        ok=result.ok,
        summary=result.summary,
        duration_ms=result.duration_ms,
        conversation_id=conversation_id,
    )
    return result


def _log_tool_call(
    session_factory: Callable[[], Any] | None,
    *,
    user_id: int,
    tool_name: str,
    ok: bool,
    summary: str,
    duration_ms: int | None,
    conversation_id: str | None,
) -> None:
    if session_factory is None:
        return
    try:
        save_agent_tool_call_log(
            session_factory,
            user_id=user_id,
            tool_name=tool_name,
            success=ok,
            duration_ms=duration_ms,
            error_message=None if ok else summary,
            conversation_id=conversation_id,
        )
    except Exception:  # noqa: BLE001 - 日志失败不阻断（save_agent_tool_call_log 内部已兜底，此处防签名漂移）
        logger.exception("写工具调用日志失败: %s", tool_name)


# ── 入参解析 / 匹配 / 聚合（纯函数，单测覆盖）──


def _parse_date(raw: object) -> date | None:
    if raw is None or (isinstance(raw, str) and not raw.strip()):
        return None
    if isinstance(raw, date):
        return raw
    text = str(raw).strip()
    try:
        return date.fromisoformat(text)
    except ValueError as exc:
        raise ValueError(f"日期格式无效：{text}，需要 YYYY-MM-DD") from exc


def _optional_int(raw: object) -> int | None:
    if raw is None or raw == "":
        return None
    try:
        return int(raw)  # type: ignore[arg-type]
    except (TypeError, ValueError):
        return None


def _resolve_limit(raw: object) -> int:
    limit = _optional_int(raw)
    if limit is None or limit <= 0:
        return QUERY_BILL_SUMMARY_DEFAULT_LIMIT
    return min(limit, QUERY_BILL_SUMMARY_MAX_LIMIT)


def _matches_category(entry: LedgerEntry, category_id: object) -> bool:
    """按分类 ID 匹配：LedgerEntry 只带分类名（tags.name），ID 需从 tagIds 对齐——
    当前 Java VO 未透出 tagIds 到 Python 侧，故仅当未指定 categoryId 时恒过、
    指定时退化为名称匹配由调用方（LLM）给出 categoryName 更稳。"""
    if category_id is None:
        return True
    # 兼容：LLM 可能直接给分类名
    name = str(category_id).strip()
    return any(name in (t or "") for t in entry.tags)


def _matches_keyword(entry: LedgerEntry, keyword: str | None) -> bool:
    if not keyword:
        return True
    return keyword.lower() in (entry.remark or "").lower()


def _entry_to_dict(entry: LedgerEntry) -> dict:
    return {
        "id": entry.id,
        "entryDate": entry.entry_date,
        "amount": entry.amount,
        "direction": DIRECTION_EXPENSE if entry.type == "EXPENSE" else DIRECTION_INCOME,
        "categoryId": None,  # Java VO 未透出分类 ID，B2 先置空；后续如需精确分类过滤再补 Java 字段
        "categoryName": (entry.tags[0] if entry.tags else None) or "未分类",
        "remark": entry.remark,
    }


def _build_summary(
    start: date, end: date, total_income: float, total_expense: float, count: int
) -> str:
    period = f"{start.isoformat()}~{end.isoformat()}"
    return f"{period} 共{count}笔，收入{total_income:.2f}，支出{total_expense:.2f}"


# ── 初始化兜底：graph 独立调用时若 client 未初始化，懒初始化一次 ──
def ensure_ledger_client() -> LedgerClient:
    try:
        return get_ledger_client()
    except Exception:  # noqa: BLE001
        from app.ai.ledger_client import init_ledger_client

        return init_ledger_client()

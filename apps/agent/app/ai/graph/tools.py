"""LangGraph 工具层 —— 工具注册表 + 解析型工具（B3）。

职责边界（见 todos/agent/agent-integration-plan.md）：
- 工具即 LangGraph ToolNode 可调用的 Python 函数，统一返回 ToolResult，节点层负责转 SSE 帧。
- userId 由后端会话上下文注入（run_tool/execute_tool 的 user_id 参数），不由 LLM 生成。
- 工具失败不抛异常穿透：统一收口为 ok=False 的 ToolResult，summary 写用户可读原因。

SSE 帧契约（6.1.1）：本模块同时提供帧格式化器（图侧帧输出），供 nodes.py / service.py
桥接层直接调用——tool_call 在执行前发、tool_result 在执行后发，一一对应（同名配对），
data 必须是单行合法 JSON，summary ≤ 60 字符。

B3 增量：追加 draft_diary 解析型工具（契约 6.1.2）——不写库、不调 Java，只做意图/草稿解析，
前端拿结构化结果渲染确认卡（两段式写操作的安全边界：agent 永不直接落库）。
"""

from __future__ import annotations

import json
import logging
import re
from collections.abc import Callable
from dataclasses import dataclass
from datetime import date, timedelta
from typing import Any

from app.ai.chat.call_log import save_agent_tool_call_log
from app.ai.life_report.report_client import get_report_client
from app.core.common.response import BusinessException

logger = logging.getLogger("record.ai.graph.tools")

# 工具契约常量（6.1.1 / 6.1.2）
TOOL_SUMMARY_MAX_LEN = 60

# ── ToolResult（契约 6.1.2 统一返回结构）──


@dataclass
class ToolResult:
    """工具统一返回结构；节点层据此转 SSE tool_result 帧并组织 LLM 上下文。"""

    name: str
    ok: bool
    summary: str  # 对应 SSE tool_result.summary（≤60 字符）
    data: dict[str, Any]  # 结构化结果，供 LLM 组织最终回答
    duration_ms: int | None = None


# ── SSE 帧格式化器（契约 6.1.1，图侧帧输出）──


def sse_tool_call(name: str, args: dict[str, Any]) -> str:
    """tool_call 帧：工具执行前发。data 为单行合法 JSON。"""
    return _sse_frame("tool_call", {"name": name, "args": args})


def sse_tool_result(result: ToolResult) -> str:
    """tool_result 帧：工具执行后发，与 tool_call 同名一一对应。"""
    return _sse_frame(
        "tool_result",
        {"name": result.name, "summary": _clip_summary(result.summary), "ok": result.ok},
    )


# 解析型工具集合（契约 6.1.2 两段式）：执行成功后追加 ai_card 帧下发结构化结果，
# 前端据此渲染确认卡（diary=日记草稿），用户确认后走普通 REST 落库。
# 注意：常量名在下方工具定义处才赋值，集合与映射须在其后初始化（模块级求值顺序）。
PARSE_TOOL_NAMES: frozenset[str] = frozenset()
CARD_KIND_BY_TOOL: dict[str, str] = {}


def sse_ai_card(tool_name: str, data: dict[str, Any]) -> str:
    """ai_card 帧：解析型工具成功后发（紧随同名 tool_result），携带确认卡结构化载荷。

    data 格式 {kind: "diary", payload: {...}}；payload 即契约 6.1.2 工具出参。
    """
    return _sse_frame(
        "ai_card",
        {"kind": CARD_KIND_BY_TOOL.get(tool_name, "diary"), "payload": data},
    )


def _sse_frame(event: str, payload: dict[str, Any]) -> str:
    """组装完整 SSE 事件块；data 必须单行（前端 parseSseBuffer 按 \\n\\n 分块）。"""
    line = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"event: {event}\ndata: {line}\n\n"


def _clip_summary(summary: str) -> str:
    return summary if len(summary) <= TOOL_SUMMARY_MAX_LEN else summary[: TOOL_SUMMARY_MAX_LEN - 1] + "…"


# ── 工具注册表 ──


# 工具元数据：LLM function-calling schema + 执行函数签名统一登记，nodes.py 据此拼 tools 数组。
# exec 签名固定为 (user_id: int, args: dict[str, Any]) -> ToolResult，userId 注入不经过 LLM。
@dataclass(frozen=True)
class ToolSpec:
    name: str
    description: str
    parameters: dict[str, Any]  # JSON Schema（function-calling 用）
    exec: Callable[[int, dict[str, Any]], ToolResult]


# ── 解析型工具：口语日记草稿（B3，场景 #7）──

_POSITIVE_WORDS = ("开心", "高兴", "快乐", "满足", "放松", "爽", "愉快", "兴奋")
_NEGATIVE_WORDS = ("累", "烦", "难过", "生气", "焦虑", "委屈", "压力")

# moodHint 与前端 MOOD_OPTIONS（apps/web/src/constants/enums.ts:104）的 label 对齐，
# 保证卡片能映射出 emoji 图标（😊 开心 / 😴 困倦 等）
_TIRED_WORDS = ("累", "疲惫", "困", "乏", "熬夜")

# 取标题时跳过的开头口头词：「今天，项目名字就是 liferecord」不能切成标题「今天」
_TITLE_SKIP = frozenset({"今天", "今日", "昨天", "昨日", "刚才", "现在", "然后", "其实", "就是"})


def _pick_diary_title(text: str) -> str:
    """从正文取短标题：跳过时间口头词；句子很长时优先用其中的英文项目名（如 liferecord）。"""
    clauses = [part.strip() for part in re.split(r"[，。,.;；！!？?\n]", text) if part.strip()]
    for clause in clauses:
        if clause in _TITLE_SKIP or len(clause) <= 1:
            continue
        named = re.search(r"[A-Za-z][A-Za-z0-9_-]{2,}", clause)
        if named and len(clause) > 8:
            return named.group(0)[:16]
        return clause[:16]
    return "今日随笔"


def _mood_hint(text: str) -> str | None:
    if any(word in text for word in _NEGATIVE_WORDS) or any(w in text for w in _TIRED_WORDS):
        return "困倦"
    if any(word in text for word in _POSITIVE_WORDS):
        return "开心"
    return None


# moodHint → emoji：与前端 MOOD_OPTIONS（apps/web/src/constants/enums.ts:104）同步
MOOD_EMOJI = {
    "开心": "😊",
    "大笑": "😄",
    "心动": "🥰",
    "平静": "😌",
    "难过": "😢",
    "生气": "😤",
    "困倦": "😴",
    "思考": "🤔",
    "感恩": "😇",
    "兴奋": "🎉",
}


def diary_content_markdown(data: dict[str, Any]) -> str:
    """把 draft_diary 出参组装成带层级的 markdown 正文（content 帧载荷）。

    结构：`## {心情emoji} {标题}` + 空行 + 正文；标题剥掉模型夹带的 markdown
    前缀符号，心情 emoji 按 moodHint 映射，映射不到用 📝。
    """
    title = _MARKDOWN_LEADING.sub("", str(data.get("title") or "")).strip() or "日记草稿"
    body = str(data.get("body") or "").strip()
    emoji = MOOD_EMOJI.get(str(data.get("moodHint") or "").strip(), "📝")
    lines = [f"## {emoji} {title}"]
    if body:
        lines.append("")
        lines.append(body)
    return "\n".join(lines)


_MARKDOWN_LEADING = re.compile(r"^\s*(?:#{1,6}\s*|[*\->+\s]+)")


def _clean_diary_text(text: str) -> str:
    """剥掉模型夹带的 markdown 标记（标题#/加粗**/列表-等），只留纯文本。

    否则首子句切分会把 "# 周末爬山" 切成 title="#"（首段是裸 # 符号）。
    """
    cleaned = text
    # 逐行剥前缀标记：#、**、-、> 等
    lines = []
    for line in cleaned.split("\n"):
        line = _MARKDOWN_LEADING.sub("", line)
        line = line.replace("**", "").replace("*", "").replace("`", "").strip()
        if line:
            lines.append(line)
    return "\n".join(lines)


def draft_diary(user_id: int, args: dict[str, Any]) -> ToolResult:
    """把用户口语整理成日记草稿（B3，契约 6.1.2，场景 #7）。

    入参：{"text": "和朋友爬山，累但开心"}
    出参 data：{title, body, suggestedTags?, moodHint?}
    规则式兜底（标题截断/正文保留原话/关键词标签）；前端拿草稿跳编辑页预填，
    用户确认后才落库；本工具永不写库、不调 Java。
    """
    raw = (args.get("text") or "").strip() if isinstance(args, dict) else ""
    if not raw:
        return ToolResult(
            name=DRAFT_DIARY,
            ok=False,
            summary="未收到可整理的日记内容",
            data={},
        )
    raw = _clean_diary_text(raw)
    if not raw:
        return ToolResult(
            name=DRAFT_DIARY,
            ok=False,
            summary="日记内容里只有格式符号，没有可用文字",
            data={},
        )

    # 模型常把 text 写成「标题：xxx\n正文/内容：yyy」字段结构——
    # 「标题：」标签不能混进真标题，冒号后面的内容才是标题；
    # 心情/标签/天气/日期字段行整行丢弃（mood/tags 已按全文关键词另行提取）
    _FIELD_TITLE = re.compile(r"^(?:标题|题目|主题)\s*[:：]\s*")
    _FIELD_META = re.compile(r"^(?:心情|标签|天气|日期)\s*[:：]")
    _FIELD_BODY = re.compile(r"^(?:正文|内容)\s*[:：]\s*")
    title_src: str | None = None
    body_lines: list[str] = []
    for line in raw.split("\n"):
        stripped = line.strip()
        if title_src is None and _FIELD_TITLE.match(stripped):
            title_src = _FIELD_TITLE.sub("", stripped).strip()
            continue
        if _FIELD_META.match(stripped):
            continue
        body_lines.append(_FIELD_BODY.sub("", stripped))
    body_text = "\n".join(text for text in body_lines if text).strip() or raw

    # 标题：字段行优先；否则跳过「今天/昨日」这类时间词，取下一句有内容的子句。
    # 「今天，项目名字就是 liferecord」不能把标题切成「今天」。
    title = title_src or _pick_diary_title(body_text)
    mood = _mood_hint(raw)

    tags: list[str] = []
    if any(w in raw for w in ("爬山", "徒步", "运动", "跑步", "健身", "骑车")):
        tags.append("运动")
    if any(w in raw for w in ("朋友", "同事", "家人", "聚会", "聚餐")):
        tags.append("社交")
    if any(w in raw for w in ("美食", "好吃", "餐厅", "火锅", "烧烤")):
        tags.append("美食")
    if any(w in raw for w in ("旅行", "出游", "打卡", "景点")):
        tags.append("旅行")

    core_text = body_text.rstrip("。.")
    body_parts = [core_text if core_text.startswith("今天") else f"今天，{core_text}。"]
    if mood:
        body_parts.append(f"整体感觉：{mood}。")
    # markdown 段落间空行分隔，避免句子直接粘在一起
    body = "\n\n".join(body_parts)

    data: dict[str, Any] = {"title": title, "body": body}
    if tags:
        data["suggestedTags"] = tags
    if mood:
        data["moodHint"] = mood

    return ToolResult(
        name=DRAFT_DIARY,
        ok=True,
        summary=f"已生成草稿《{title}》",
        data=data,
    )


DRAFT_DIARY = "draft_diary"

DRAFT_DIARY_SPEC = ToolSpec(
    name=DRAFT_DIARY,
    description=(
        "把用户口语整理成日记草稿（标题/正文/建议标签/心情提示），只整理不落库。"
        "适用于“帮我记日记：和朋友爬山，累但开心”等请求；草稿会先经前端确认卡/"
        "编辑页由用户确认后才保存。userId 由系统注入，不要编造。"
    ),
    parameters={
        "type": "object",
        "properties": {
            "text": {"type": "string", "description": "用户口语，如“和朋友爬山，累但开心”"},
        },
        "required": ["text"],
    },
    exec=draft_diary,
)



# ── 只读业务查询工具（Batch 2 重做）：经 report_client → Java internal 只读接口，不直连业务表 ──

QUERY_DIARIES = "query_diaries"
QUERY_CHECKINS = "query_checkins"
QUERY_MEMORIALS = "query_memorials"

_DEFAULT_DIARY_DAYS = 180
_DEFAULT_CHECKIN_DAYS = 7
_DEFAULT_MEMORIAL_DAYS = 30


def _parse_iso_date(value: object) -> date | None:
    if value is None or str(value).strip() == "":
        return None
    try:
        return date.fromisoformat(str(value).strip())
    except ValueError:
        return None


def _int_arg(args: dict[str, Any], key: str, default: int, low: int, high: int) -> int:
    raw = args.get(key)
    if raw is None:
        return default
    try:
        value = int(raw)
    except (TypeError, ValueError):
        return default
    return max(low, min(high, value))


def query_diaries(user_id: int, args: dict[str, Any]) -> ToolResult:
    """按日期区间/关键字查日记摘要（只读，走 Java internal）。"""
    today = date.today()
    end = _parse_iso_date(args.get("endDate")) or today
    start = _parse_iso_date(args.get("startDate")) or (end - timedelta(days=_DEFAULT_DIARY_DAYS))
    if args.get("startDate") and _parse_iso_date(args.get("startDate")) is None:
        return ToolResult(QUERY_DIARIES, False, "startDate 格式应为 YYYY-MM-DD", {})
    if args.get("endDate") and _parse_iso_date(args.get("endDate")) is None:
        return ToolResult(QUERY_DIARIES, False, "endDate 格式应为 YYYY-MM-DD", {})
    if start > end:
        return ToolResult(QUERY_DIARIES, False, "开始日期不能晚于结束日期", {})
    limit = _int_arg(args, "limit", 20, 1, 50)
    keyword = str(args.get("keyword") or "").strip()

    rows = get_report_client().fetch_diaries(user_id, start, end, limit=300)
    if keyword:
        kw = keyword.lower()
        rows = [
            r
            for r in rows
            if kw
            in " ".join(
                part for part in (r.title, r.summary, r.mood, r.weather) if part
            ).lower()
        ]
    items = [
        {"title": r.title, "summary": r.summary, "date": r.record_date, "mood": r.mood}
        for r in rows[:limit]
    ]
    summary = f"找到 {len(items)} 条日记" if items else "未找到匹配的日记"
    return ToolResult(
        QUERY_DIARIES,
        True,
        summary,
        {
            "keyword": keyword or None,
            "startDate": start.isoformat(),
            "endDate": end.isoformat(),
            "count": len(items),
            "items": items,
        },
    )


def query_checkins(user_id: int, args: dict[str, Any]) -> ToolResult:
    """按日期区间查打卡任务完成统计（只读，走 Java internal）。"""
    today = date.today()
    end = _parse_iso_date(args.get("endDate")) or today
    start = _parse_iso_date(args.get("startDate")) or (end - timedelta(days=_DEFAULT_CHECKIN_DAYS))
    if args.get("startDate") and _parse_iso_date(args.get("startDate")) is None:
        return ToolResult(QUERY_CHECKINS, False, "startDate 格式应为 YYYY-MM-DD", {})
    if args.get("endDate") and _parse_iso_date(args.get("endDate")) is None:
        return ToolResult(QUERY_CHECKINS, False, "endDate 格式应为 YYYY-MM-DD", {})
    if start > end:
        return ToolResult(QUERY_CHECKINS, False, "开始日期不能晚于结束日期", {})

    rows = get_report_client().fetch_checkins(user_id, start, end)
    items = [
        {
            "taskName": r.task_name,
            "completedDays": r.completed_days,
            "totalDays": r.total_days,
            "completionRate": r.completion_rate,
        }
        for r in rows
    ]
    summary = f"查询到 {len(items)} 个打卡任务"
    return ToolResult(
        QUERY_CHECKINS,
        True,
        summary,
        {"startDate": start.isoformat(), "endDate": end.isoformat(), "count": len(items), "items": items},
    )


def query_memorials(user_id: int, args: dict[str, Any]) -> ToolResult:
    """查未来 N 天内的纪念日（只读，走 Java internal）。"""
    days = _int_arg(args, "days", _DEFAULT_MEMORIAL_DAYS, 1, 365)
    rows = get_report_client().fetch_memorials(user_id, days)
    items = [
        {"title": r.title, "memorialDate": r.memorial_date, "daysUntil": r.days_until}
        for r in rows
    ]
    summary = f"未来 {days} 天内有 {len(items)} 个纪念日"
    return ToolResult(QUERY_MEMORIALS, True, summary, {"days": days, "count": len(items), "items": items})


QUERY_DIARIES_SPEC = ToolSpec(
    name=QUERY_DIARIES,
    description=(
        "按日期区间或关键字查询用户的日记摘要（只读）。适用于“我上次去武汉写了什么”"
        "“最近写了哪些日记”等查询；返回标题、摘要、日期、心情，不返回全文。"
    ),
    parameters={
        "type": "object",
        "properties": {
            "keyword": {"type": "string", "description": "可选关键字，匹配标题/摘要/心情/天气"},
            "startDate": {"type": "string", "description": "开始日期 YYYY-MM-DD，可选"},
            "endDate": {"type": "string", "description": "结束日期 YYYY-MM-DD，可选"},
            "limit": {"type": "integer", "description": "最多返回条数，默认 20"},
        },
    },
    exec=query_diaries,
)

QUERY_CHECKINS_SPEC = ToolSpec(
    name=QUERY_CHECKINS,
    description=(
        "按日期区间查询用户各打卡任务的完成天数与完成率（只读）。"
        "适用于“这周背单词坚持几天”“最近打卡情况怎么样”等查询。"
    ),
    parameters={
        "type": "object",
        "properties": {
            "startDate": {"type": "string", "description": "开始日期 YYYY-MM-DD，默认 7 天前"},
            "endDate": {"type": "string", "description": "结束日期 YYYY-MM-DD，默认今天"},
        },
    },
    exec=query_checkins,
)

QUERY_MEMORIALS_SPEC = ToolSpec(
    name=QUERY_MEMORIALS,
    description=(
        "查询未来 N 天内的纪念日及倒计时天数（只读）。适用于“爸妈生日还有多久”"
        "“最近有什么纪念日”等查询。"
    ),
    parameters={
        "type": "object",
        "properties": {
            "days": {"type": "integer", "description": "未来天数范围 1~365，默认 30"},
        },
    },
    exec=query_memorials,
)

# 工具注册表
_TOOLS: dict[str, ToolSpec] = {
    spec.name: spec
    for spec in (DRAFT_DIARY_SPEC, QUERY_DIARIES_SPEC, QUERY_CHECKINS_SPEC, QUERY_MEMORIALS_SPEC)
}

# 此处工具名常量均已定义，回填解析型工具集合与卡种类映射（供 sse_ai_card / nodes.py 使用）
PARSE_TOOL_NAMES = frozenset({DRAFT_DIARY})
CARD_KIND_BY_TOOL = {
    DRAFT_DIARY: "diary",
}

# 解析型工具的 ToolMessage 回复纪律：卡片数据确定性来自工具出参，正文复述靠模型
# 容易走样，随 ToolMessage 附带此段强制正文以卡片为准
CARD_REPLY_HINTS = {
    DRAFT_DIARY: (
        "按这个结构回复，三段分开，不要粘在一行："
        "1) 一两句说明已生成草稿（不要写日记正文）；"
        "2) 空一行后，日记正文从新行以 markdown 标题开始，标题必须单独占一行"
        "（例如 \\n\\n## 📝 短标题\\n\\n），下一行才是正文。禁止写成「## 标题 正文」同一行。"
        "正文要经过整理润色——把用户口语重写成一篇像样的日记：用自然流畅的中文叙述、"
        "合理分 2-3 个小节（## 加 emoji 单独成行）、需要强调用 **加粗**/*斜体*。"
        "保持用户原意和事实，不要编造用户没说的事件，但语气和结构要像认真写的日记，"
        "不要把用户原话原样复读一遍。"
        "只有用户说「帮我扩写」「展开写」时才明显加长。"
        "3) 日记正文结束后再空一行，才写「请在预览卡片上点一键写入日记确认保存」。"
        "这句引导和「如果想调整…」都不是正文，禁止写进标题下面的日记里。"
    ),
}


def get_tool(name: str) -> ToolSpec | None:
    return _TOOLS.get(name)


def all_tools() -> list[ToolSpec]:
    return list(_TOOLS.values())


def function_schemas() -> list[dict[str, Any]]:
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
    args: dict[str, Any],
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
        except BusinessException as exc:
            result = ToolResult(name=name, ok=False, summary=exc.message, data={})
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

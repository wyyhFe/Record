"""LangGraph 工具层 —— 工具注册表 + 只读查账工具（Batch 2）+ 解析型工具（B3）。

职责边界（对齐 docs/specs/agent-integration-plan.md §6.1）：
- 工具即 LangGraph ToolNode 可调用的 Python 函数，统一返回 ToolResult，节点层负责转 SSE 帧。
- userId 由后端会话上下文注入（run_tool/execute_tool 的 user_id 参数），不由 LLM 生成。
- 工具失败不抛异常穿透：统一收口为 ok=False 的 ToolResult，summary 写用户可读原因。
- 查账数据走 Java 内部只读接口（LedgerClient → GET /internal/ledger/range-entries），
  分类聚合（totalIncome/totalExpense/categoryName）由 Python 侧对 entries 归并，Java 不新增端点。

SSE 帧契约（6.1.1）：本模块同时提供帧格式化器（图侧帧输出），供 nodes.py / service.py
桥接层直接调用——tool_call 在执行前发、tool_result 在执行后发，一一对应（同名配对），
data 必须是单行合法 JSON，summary ≤ 60 字符。

B3 增量（本文件唯一改动）：追加 parse_bill_intent / draft_diary 两个解析型工具
（契约 6.1.2）——不写库、不调 Java，只做意图/草稿解析，前端拿结构化结果渲染确认卡
（两段式写操作的安全边界：agent 永不直接落库）。B3 不改 B2 既有结构。
"""

from __future__ import annotations

import json
import logging
import re
from collections.abc import Callable
from dataclasses import dataclass
from datetime import date, timedelta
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


# 解析型工具集合（契约 6.1.2 两段式）：执行成功后追加 ai_card 帧下发结构化结果，
# 前端据此渲染确认卡（bill=记账意图 / diary=日记草稿），用户确认后走普通 REST 落库。
# 注意：常量名在下方工具定义处才赋值，集合与映射须在其后初始化（模块级求值顺序）。
PARSE_TOOL_NAMES: frozenset[str] = frozenset()
CARD_KIND_BY_TOOL: dict[str, str] = {}


def sse_ai_card(tool_name: str, data: dict) -> str:
    """ai_card 帧：解析型工具成功后发（紧随同名 tool_result），携带确认卡结构化载荷。

    data 格式 {kind: "bill"|"diary", payload: {...}}；payload 即契约 6.1.2 工具出参。
    """
    return _sse_frame(
        "ai_card",
        {"kind": CARD_KIND_BY_TOOL.get(tool_name, "bill"), "payload": data},
    )


def sse_content_frame(text: str) -> str:
    """content 帧（纯文本 data，不经 JSON 编码）：draft_diary 的日记正文由系统确定性
    写入回复正文（多行 markdown，data 每行一个 data: 前缀），不再依赖模型复述。"""
    data_part = "\n".join(f"data: {line}" for line in text.split("\n"))
    return f"event: content\n{data_part}\n\n"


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

    matched = [e for e in entries if _matches_category(e, category_id) and _matches_keyword(e, keyword)]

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


# ── 解析型工具 1：自然语言记账意图（B3，场景 #6）──

# 中文数字映射（覆盖常见口语：十二、两块、十八）
_CN_NUM = {
    "零": 0,
    "一": 1,
    "二": 2,
    "两": 2,
    "三": 3,
    "四": 4,
    "五": 5,
    "六": 6,
    "七": 7,
    "八": 8,
    "九": 9,
    "十": 10,
}

# 方向词表（income 显式命中才算收入，默认支出）
_INCOME_WORDS = ("收入", "进账", "发了工资", "工资到账", "收到红包", "报销")
_EXPENSE_WORDS = ("花", "买", "付", "消费", "缴", "充")

# 常见中文类目关键词 → 展示名（仅提示，前端确认卡允许用户改）
_CATEGORY_HINTS = [
    ("打车", "交通"),
    ("地铁", "交通"),
    ("公交", "交通"),
    ("加油", "交通"),
    ("午饭", "餐饮"),
    ("晚饭", "餐饮"),
    ("早饭", "餐饮"),
    ("早茶", "餐饮"),
    ("外卖", "餐饮"),
    ("奶茶", "餐饮"),
    ("咖啡", "餐饮"),
    ("吃饭", "餐饮"),
    ("晚餐", "餐饮"),
    ("午餐", "餐饮"),
    ("早餐", "餐饮"),
    ("宵夜", "餐饮"),
    ("超市", "购物"),
    ("淘宝", "购物"),
    ("京东", "购物"),
    ("买衣", "购物"),
    ("房租", "居住"),
    ("水电", "居住"),
    ("话费", "居住"),
    ("电影", "娱乐"),
    ("游戏", "娱乐"),
    ("旅游", "娱乐"),
    ("书", "学习"),
    ("课程", "学习"),
    ("红包", "人情"),
    ("礼物", "人情"),
]

_DATE_RE = re.compile(r"(\d{4})[-/年](\d{1,2})[-/月](\d{1,2})[日]?")
_AMOUNT_RE = re.compile(r"(\d+(?:\.\d+)?)\s*(?:块|元|圆|¥)?")
_CN_AMOUNT_RE = re.compile(r"([零一二两三四五六七八九十]{1,3})\s*(?:块|元|圆)")


def _parse_cn_number(text: str) -> float | None:
    """解析一~九十九的中文数字，失败返回 None。"""
    if not text:
        return None
    if "十" in text:
        parts = text.split("十")
        tens = _CN_NUM.get(parts[0], 1) if parts[0] else 1
        ones = _CN_NUM.get(parts[1], 0) if len(parts) > 1 and parts[1] else 0
        return float(tens * 10 + ones)
    if all(ch in _CN_NUM for ch in text):
        return float(sum(_CN_NUM[ch] for ch in text) if len(text) > 1 else _CN_NUM[text])
    return None


def _detect_amount(text: str) -> float | None:
    m = _AMOUNT_RE.search(text)
    if m:
        value = float(m.group(1))
        return value if value > 0 else None
    m = _CN_AMOUNT_RE.search(text)
    if m:
        return _parse_cn_number(m.group(1))
    return None


def _detect_direction(text: str) -> str:
    if any(word in text for word in _INCOME_WORDS):
        return DIRECTION_INCOME
    return DIRECTION_EXPENSE  # 默认支出：说"花了/买了"以及兜底


def _detect_category(text: str) -> str | None:
    for keyword, category in _CATEGORY_HINTS:
        if keyword in text:
            return category
    return None


def _detect_date_hint(text: str) -> str | None:
    m = _DATE_RE.search(text)
    if m:
        return f"{int(m.group(1)):04d}-{int(m.group(2)):02d}-{int(m.group(3)):02d}"
    if "昨天" in text:
        return (date.today() - timedelta(days=1)).isoformat()
    if "前天" in text:
        return (date.today() - timedelta(days=2)).isoformat()
    if "今天" in text or "刚才" in text:
        return date.today().isoformat()
    # 其余原样透传（"上周末"等），前端确认卡回落今天并允许修改
    for word in ("上周", "这周", "这周初", "月底", "月初"):
        if word in text:
            return text
    return None


def parse_bill_intent(user_id: int, args: dict) -> ToolResult:
    """解析用户口语中的记账意图（B3，契约 6.1.2，场景 #6）。

    入参：{"text": "午饭花了 32"}
    出参 data：{ok, amount?, direction?, categoryName?, entryDateHint?,
               remark?, ambiguities?: [str]}
    缺金额时 ok=False（data.ok 同步为 False），ambiguities 说明缺口，
    由前端确认卡兜底交互；本工具永不写库、不调 Java。
    """
    raw = (args.get("text") or "").strip() if isinstance(args, dict) else ""
    if not raw:
        return ToolResult(
            name=PARSE_BILL_INTENT,
            ok=False,
            summary="未收到可解析的记账内容",
            data={"ok": False, "ambiguities": ["输入为空"]},
        )

    amount = _detect_amount(raw)
    direction = _detect_direction(raw)
    category = _detect_category(raw)
    date_hint = _detect_date_hint(raw)

    ambiguities: list[str] = []
    if amount is None:
        ambiguities.append("未识别到金额")
    if category is None and direction == DIRECTION_EXPENSE:
        ambiguities.append("未识别到分类，默认支出")

    data: dict[str, Any] = {"ok": amount is not None, "direction": direction}
    if amount is not None:
        data["amount"] = amount
    if category:
        data["categoryName"] = category
    if date_hint:
        data["entryDateHint"] = date_hint
    data["remark"] = raw[:30]
    if ambiguities:
        data["ambiguities"] = ambiguities

    summary = (
        f"识别到{'收入' if direction == DIRECTION_INCOME else '支出'} {amount} 元"
        if amount is not None
        else "未识别到金额，需人工补充"
    )
    return ToolResult(name=PARSE_BILL_INTENT, ok=True, summary=summary, data=data)


PARSE_BILL_INTENT = "parse_bill_intent"

PARSE_BILL_INTENT_SPEC = ToolSpec(
    name=PARSE_BILL_INTENT,
    description=(
        "把用户口语解析为记账意图（金额/收支方向/分类/日期/备注），只解析不落库。"
        "适用于“记一笔：午饭花了32”“昨天打车15.5”等记账请求；解析结果会先经前端"
        "确认卡由用户确认后才写入。userId 由系统注入，不要编造。"
    ),
    parameters={
        "type": "object",
        "properties": {
            "text": {"type": "string", "description": "用户原话，如“午饭花了 32”"},
        },
        "required": ["text"],
    },
    exec=parse_bill_intent,
)


# ── 解析型工具 2：口语日记草稿（B3，场景 #7）──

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


def diary_content_markdown(data: dict) -> str:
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


def draft_diary(user_id: int, args: dict) -> ToolResult:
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

# 工具注册表：B3 追加 parse_bill_intent / draft_diary 两个解析型工具，不改结构。
_TOOLS: dict[str, ToolSpec] = {
    spec.name: spec for spec in (QUERY_BILL_SUMMARY_SPEC, PARSE_BILL_INTENT_SPEC, DRAFT_DIARY_SPEC)
}

# 此处工具名常量均已定义，回填解析型工具集合与卡种类映射（供 sse_ai_card / nodes.py 使用）
PARSE_TOOL_NAMES = frozenset({PARSE_BILL_INTENT, DRAFT_DIARY})
CARD_KIND_BY_TOOL = {
    PARSE_BILL_INTENT: "bill",
    DRAFT_DIARY: "diary",
}

# 解析型工具的 ToolMessage 回复纪律：卡片数据确定性来自工具出参，正文复述靠模型
# 容易走样（金额/日期写错、与卡对不上），随 ToolMessage 附带此段强制正文以卡片为准
CARD_REPLY_HINTS = {
    PARSE_BILL_INTENT: (
        "已生成记账确认单，金额/日期/备注等以确认单卡片展示为准。"
        "正文中不要复述这些数值细节，只简要说明已生成确认单，请用户在卡片中核对后确认保存。"
    ),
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


def _build_summary(start: date, end: date, total_income: float, total_expense: float, count: int) -> str:
    period = f"{start.isoformat()}~{end.isoformat()}"
    return f"{period} 共{count}笔，收入{total_income:.2f}，支出{total_expense:.2f}"


# ── 初始化兜底：graph 独立调用时若 client 未初始化，懒初始化一次 ──
def ensure_ledger_client() -> LedgerClient:
    try:
        return get_ledger_client()
    except Exception:  # noqa: BLE001
        from app.ai.ledger_client import init_ledger_client

        return init_ledger_client()

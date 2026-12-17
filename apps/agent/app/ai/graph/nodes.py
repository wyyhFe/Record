"""聊天图节点 —— chatbot + tool（Batch 1 骨架，Batch 2 按接缝说明接入工具层）。

模型层：ChatOpenAI 直连供应商 OpenAI 兼容端点（base_url/api_key 来自 ResolvedAiProvider）。
gateway.py 保留不动；图内模型不经过它。

流式：节点返回的 AIMessage 由 builder 层以 stream_mode="messages" 订阅，
service.stream_chat 负责把增量桥接成 SSE message/reasoning 帧。

工具循环（Batch 2 接缝变更，契约 6.1.1/6.1.2）：
- chatbot 节点拼 tools 数组用 graph.tools.function_schemas()（LLM 自主决定是否调工具）；
- 模型返回 tool_calls 时条件边进 tool 节点：调 graph.tools.run_tool 执行并写 AGENT_TOOL 日志，
  执行前后帧（sse_tool_call/sse_tool_result）通过 LangGraph custom stream 实时下发，
  由 service 桥接层按顺序透传给前端（帧已按契约单行 JSON 组装好）；
- 工具结果以 ToolMessage 回灌消息流，下一轮 chatbot 拿到结果继续组织回答；
- MAX_TOOL_ROUNDS 防死循环：超限时强制结束循环（不再绑定 tools），并记录 warning。
"""

from __future__ import annotations

import logging
from typing import Any

from langchain_core.messages import AIMessage, ToolMessage
from langchain_core.runnables import RunnableConfig
from langchain_openai import ChatOpenAI
from langgraph.config import get_stream_writer

from app.ai.graph.state import GraphState
from app.config import settings

logger = logging.getLogger("record.ai.graph.nodes")

# 工具循环最大轮数（防死循环；契约 6.1.2 / 规划文档 §7 风险表）
MAX_TOOL_ROUNDS = 6


class ReasoningAwareChatOpenAI(ChatOpenAI):
    """把上游 reasoning 增量补回 additional_kwargs 的 ChatOpenAI。

    langchain-openai 的 _convert_delta_to_message_chunk 不提取 delta.reasoning_content
    （DeepSeek-R1 / sensenova 等思考型模型的 OpenAI 兼容字段），导致图路径 reasoning
    帧丢失（gateway 直连路径自己解析 SSE 不受影响）。这里在流式 chunk 转换后把该字段
    塞回 additional_kwargs.reasoning_content，service._extract_graph_frame_kind 已支持读取。
    """

    def _convert_chunk_to_generation_chunk(  # noqa: D102 - 覆写内部钩子
        self,
        chunk: dict[str, Any],
        default_chunk_class: type,
        base_generation_info: dict[str, Any] | None,
    ) -> Any:
        generation = super()._convert_chunk_to_generation_chunk(chunk, default_chunk_class, base_generation_info)
        if generation is None:
            return None
        choices = chunk.get("choices") or []
        delta = choices[0].get("delta") or {} if choices else {}
        reasoning = delta.get("reasoning_content") or delta.get("reasoning")
        if isinstance(reasoning, str) and reasoning:
            generation.message.additional_kwargs["reasoning_content"] = reasoning
        return generation


def build_chat_model(provider: Any, tools: list[dict[str, Any]] | None = None) -> ReasoningAwareChatOpenAI:
    """由解析后的供应商对象构造 ChatOpenAI（OpenAI 兼容端点直连）。

    - Anthropic 协议供应商当前不进图路径（service 层分流），此处只处理 openai-compatible。
    - temperature/max_tokens 对齐 settings.chat_*，与 gateway 直连行为一致。
    - tools 非 None 且非空时绑定 function-calling 工具（OpenAI tools 参数）。
    """
    base_url = provider.base_url.rstrip("/")
    kwargs: dict[str, Any] = {
        "model": provider.effective_chat_model(None) or "",
        "api_key": provider.api_key or "",
        "base_url": base_url if base_url.endswith("/v1") else base_url,
        "temperature": settings.chat_temperature,
        "max_tokens": settings.chat_max_tokens,
        "timeout": settings.chat_timeout_seconds,
        "streaming": True,
    }
    if tools:
        kwargs["tools"] = tools
    return ReasoningAwareChatOpenAI(**kwargs)


def _tool_round(state: GraphState) -> int:
    """已发生的工具轮数 = 消息流中 ToolMessage 数量（每次工具执行恰产生一个）。"""
    return sum(1 for m in state["messages"] if isinstance(m, ToolMessage))


def chatbot(state: GraphState, config: RunnableConfig) -> dict[str, Any]:
    """聊天节点：调模型并把 AIMessage 追加进状态。

    工具循环逻辑：未超最大轮数时绑定工具表；模型返回 tool_calls 则由条件边进 tool 节点，
    否则（无 tool_calls 或超限）本轮即最终回答。
    """
    provider = (config.get("configurable") or {}).get("graph_provider")
    if provider is None:
        raise ValueError("graph_provider 未注入 configurable（应由 stream_chat 桥接时传入）")

    tools: list[dict[str, Any]] | None = None
    if _tool_round(state) < MAX_TOOL_ROUNDS:
        from app.ai.graph.tools import function_schemas

        tools = function_schemas()
    model = build_chat_model(provider, tools)
    reply = model.invoke(state["messages"])
    return {"messages": [reply]}


def should_continue(state: GraphState) -> str:
    """条件边：模型要求调工具 → tool；否则结束。"""
    last = state["messages"][-1]
    if isinstance(last, AIMessage) and getattr(last, "tool_calls", None):
        return "tools"
    return "end"


def tool(state: GraphState, config: RunnableConfig) -> dict[str, Any]:
    """工具执行节点（Batch 2 接缝新增）：执行 LLM 请求的每个 tool_call 并回灌 ToolMessage。

    - 每个调用先通过 LangGraph custom stream 写 tool_call 帧、执行后写 tool_result 帧
      （契约 6.1.1 一一配对）；custom 通道实时下发，不依赖节点返回后的状态更新，帧不进 state；
    - 执行走 graph.tools.run_tool 收口（未知工具/异常统一 ok=False），userId 取 state.account_id，
      conversation_id/session_factory 传日志上下文（AGENT_TOOL scene）。
    """
    from app.ai.graph.tools import (
        CARD_REPLY_HINTS,
        PARSE_TOOL_NAMES,
        run_tool,
        sse_ai_card,
        sse_tool_call,
        sse_tool_result,
    )

    user_id = int(state.get("account_id") or 0)
    conversation_id = str(state.get("conversation_id") or "")
    session_factory = (config.get("configurable") or {}).get("graph_session_factory")

    last = state["messages"][-1]
    if not (isinstance(last, AIMessage) and getattr(last, "tool_calls", None)):
        return {}

    writer = get_stream_writer()
    replies: list[ToolMessage] = []
    for call in last.tool_calls:
        name = call.get("name") or ""
        args = call.get("args") or {}
        # 执行前立即下发 tool_call（custom 通道边执行边透传，前端才能显示「执行中」）
        writer({"sse_frame": sse_tool_call(name, args)})
        result = run_tool(
            user_id,
            name,
            args,
            conversation_id=conversation_id,
            session_factory=session_factory,
        )
        writer({"sse_frame": sse_tool_result(result)})
        if name in PARSE_TOOL_NAMES and result.ok:
            # 解析型工具（B3 两段式）：结构化意图经 ai_card 帧下发，
            # 前端渲染确认卡，用户确认后走普通 REST 落库（agent 永不写库）
            writer({"sse_frame": sse_ai_card(name, result.data)})
            # 日记正文不在这里注入 message：否则短正文会和模型说明粘成一条。
            # 模型按「空行 + ## 标题」输出，前端从第一个标题起拆成带左侧竖线的正文块。
            # 卡片数据确定性来自工具出参；正文复述靠模型容易走样（金额/日期写错、
            # 与卡对不上），在 ToolMessage 里附带回复纪律，强制正文以卡片为准
            replies_hint = CARD_REPLY_HINTS.get(name, "")
        else:
            replies_hint = ""
        replies.append(
            ToolMessage(
                content=(
                    f"{json_dumps(result.data)}\n[回复要求] {replies_hint}" if replies_hint else json_dumps(result.data)
                ),
                tool_call_id=call.get("id") or "",
                name=name,
            )
        )
    return {"messages": replies}


def json_dumps(data: dict[str, Any]) -> str:
    """ToolMessage content：单行 JSON（与 SSE 帧同一序列化约定）。"""
    import json

    return json.dumps(data, ensure_ascii=False, separators=(",", ":"))

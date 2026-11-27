"""聊天图节点 —— chatbot 节点（Batch 1：纯聊天，无工具）。

模型层：ChatOpenAI 直连供应商 OpenAI 兼容端点（base_url/api_key 来自 ResolvedAiProvider）。
gateway.py 保留不动；图内模型不经过它。

流式：节点返回的 AIMessage 由 builder 层以 stream_mode="messages" 订阅，
service.stream_chat 负责把增量桥接成 SSE message/reasoning 帧。
"""

from __future__ import annotations

import logging
from typing import Any

from langchain_core.runnables import RunnableConfig
from langchain_openai import ChatOpenAI

from app.ai.graph.state import GraphState
from app.config import settings

logger = logging.getLogger("record.ai.graph.nodes")


def build_chat_model(provider: Any) -> ChatOpenAI:
    """由解析后的供应商对象构造 ChatOpenAI（OpenAI 兼容端点直连）。

    - Anthropic 协议供应商当前不进图路径（service 层分流），此处只处理 openai-compatible。
    - temperature/max_tokens 对齐 settings.chat_*，与 gateway 直连行为一致。
    """
    base_url = provider.base_url.rstrip("/")
    return ChatOpenAI(
        model=provider.effective_chat_model(None) or "",
        api_key=provider.api_key or "",
        base_url=base_url if base_url.endswith("/v1") else base_url,
        temperature=settings.chat_temperature,
        max_tokens=settings.chat_max_tokens,
        timeout=settings.chat_timeout_seconds,
        streaming=True,
    )


def chatbot(state: GraphState, config: RunnableConfig) -> dict[str, Any]:
    """聊天节点：调模型并把 AIMessage 追加进状态。"""
    provider = (config.get("configurable") or {}).get("graph_provider")
    if provider is None:
        raise ValueError("graph_provider 未注入 configurable（应由 stream_chat 桥接时传入）")
    model = build_chat_model(provider)
    reply = model.invoke(state["messages"])
    return {"messages": [reply]}

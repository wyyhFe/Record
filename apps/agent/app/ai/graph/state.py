"""GraphState —— LangGraph 聊天图的状态定义（Batch 1）。

设计要点：
- messages 用 add_messages reducer：LangGraph 自动按 id 合并/追加 AI 消息，
  checkpointer 阶段（Batch 4）可直接持久化整份对话状态。
- 非图内上下文（account_id / conversation_id / 请求指定模型）放 context 侧字段，
  不进对话消息流，避免被 add_messages 序列化进历史。
"""

from __future__ import annotations

import operator
from typing import Annotated, TypedDict

from langchain_core.messages import AnyMessage
from langgraph.graph.message import add_messages


class GraphState(TypedDict):
    """聊天图状态。字段全部有默认值，支持 partial update。"""

    # 对话消息流（reducer 合并追加）
    messages: Annotated[list[AnyMessage], add_messages]

    # 工具 SSE 帧暂存（契约 6.1.1）：tool 节点产出的 tool_call/tool_result 帧字符串，
    # service 桥接层消费后清空。不走 add_messages —— 帧不是对话消息，不进历史。
    pending_tool_frames: Annotated[list[str], operator.add]

    # ── 请求上下文（不参与消息合并）──
    account_id: int
    conversation_id: str
    # 用户在请求里显式指定的模型名（None = 用供应商默认模型）
    request_model: str | None


def initial_state(
    account_id: int,
    conversation_id: str,
    user_message: str,
    request_model: str | None = None,
) -> GraphState:
    """从一次聊天请求构造图的初始状态。"""
    from langchain_core.messages import HumanMessage

    return GraphState(
        messages=[HumanMessage(content=user_message)],
        account_id=account_id,
        conversation_id=conversation_id,
        request_model=request_model,
        pending_tool_frames=[],
    )

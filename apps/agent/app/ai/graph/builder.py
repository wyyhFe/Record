"""StateGraph 组装 + 编译单例（Batch 1 骨架，Batch 2 按接缝说明加工具循环）。

图结构（B2 起）：START → chatbot →(有 tool_calls)→ tool → chatbot → … →(无)→ END。
编译单例的 rebuild 机制：图结构变化时调 invalidate_graph() 重建。

provider 是每请求解析出来的（configurable.graph_provider），不能烧进编译产物，
因此编译时模型节点全部通过 config 取 provider —— 编译单例可安全复用。
"""

from __future__ import annotations

import threading

from langgraph.graph import END, START, StateGraph
from langgraph.graph.state import CompiledStateGraph

from app.ai.graph.nodes import chatbot, should_continue, tool
from app.ai.graph.state import GraphState

# langgraph 1.x 的 CompiledStateGraph 是四参泛型；聊天图不区分 input/output/context 模式，
# 后三个参数用同一状态类型占位，避免每次注解都写全。
Graph = CompiledStateGraph[GraphState, None, GraphState, GraphState]

_graph: Graph | None = None
_lock = threading.Lock()


def build_graph() -> Graph:
    """组装并编译聊天图（每次调用新建；常规使用走 get_graph() 单例）。"""
    builder = StateGraph(GraphState)
    builder.add_node("chatbot", chatbot)
    builder.add_node("tools", tool)
    builder.add_edge(START, "chatbot")
    builder.add_conditional_edges("chatbot", should_continue, {"tools": "tools", "end": END})
    builder.add_edge("tools", "chatbot")
    return builder.compile()


def get_graph() -> Graph:
    """编译单例（线程安全）。"""
    global _graph
    if _graph is None:
        with _lock:
            if _graph is None:
                _graph = build_graph()
    return _graph


def invalidate_graph() -> None:
    """图结构变化后重建编译单例（B2 工具循环接线后生效）。"""
    global _graph
    with _lock:
        _graph = None

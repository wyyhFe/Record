"""StateGraph 组装 + 编译单例（Batch 1）。

图结构（B1）：START → chatbot → END。
B2 起加 tools 条件边（chatbot 决定是否调用工具 → tool 节点循环），
编译单例的 rebuild 机制已为此预留（invalidate_graph()）。

provider 是每请求解析出来的（configurable.graph_provider），不能烧进编译产物，
因此编译时模型节点全部通过 config 取 provider —— 编译单例可安全复用。
"""

from __future__ import annotations

import threading

from langgraph.graph import END, START, StateGraph
from langgraph.graph.state import CompiledStateGraph

from app.ai.graph.nodes import chatbot
from app.ai.graph.state import GraphState

_graph: CompiledStateGraph | None = None
_lock = threading.Lock()


def build_graph() -> CompiledStateGraph:
    """组装并编译聊天图（每次调用新建；常规使用走 get_graph() 单例）。"""
    builder = StateGraph(GraphState)
    builder.add_node("chatbot", chatbot)
    builder.add_edge(START, "chatbot")
    builder.add_edge("chatbot", END)
    return builder.compile()


def get_graph() -> CompiledStateGraph:
    """编译单例（线程安全）。"""
    global _graph
    if _graph is None:
        with _lock:
            if _graph is None:
                _graph = build_graph()
    return _graph


def invalidate_graph() -> None:
    """B2+ 加节点后重建编译单例用（当前批次无调用方，预留）。"""
    global _graph
    with _lock:
        _graph = None

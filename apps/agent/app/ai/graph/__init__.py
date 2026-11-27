"""LangGraph 聊天图（Batch 1 骨架）。

- state.py: GraphState（TypedDict + add_messages reducer）
- nodes.py: chatbot 节点 + ChatOpenAI 模型构造
- builder.py: StateGraph 组装 + 编译单例

B2 起：tools.py（工具注册表）、tool 节点、tool_call/tool_result SSE 帧。
"""

from app.ai.graph.builder import build_graph, get_graph, invalidate_graph
from app.ai.graph.state import GraphState, initial_state

__all__ = ["GraphState", "build_graph", "get_graph", "invalidate_graph", "initial_state"]

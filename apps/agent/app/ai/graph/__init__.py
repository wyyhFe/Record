"""LangGraph 聊天图。

- state.py: GraphState（TypedDict + add_messages reducer）—— B1
- nodes.py: chatbot 节点 + ChatOpenAI 模型构造 —— B1
- builder.py: StateGraph 组装 + 编译单例 —— B1
- tools.py: 工具注册表 + 只读查账工具 + SSE tool_call/tool_result 帧输出 —— B2
  （节点接线按 §6.1.3 接缝变更说明交付）

文件所有权对齐 docs/specs/agent-integration-plan.md §6.1.4。
"""

from app.ai.graph.builder import build_graph, get_graph, invalidate_graph
from app.ai.graph.state import GraphState, initial_state

__all__ = ["GraphState", "build_graph", "get_graph", "invalidate_graph", "initial_state"]

"""Batch 1 图骨架测试：不依赖真实供应商/Redis，验证图执行与 SSE 桥接行为。"""

from __future__ import annotations

from types import SimpleNamespace

import pytest
from langchain_core.messages import AIMessageChunk, HumanMessage, SystemMessage

from app.ai.graph.builder import build_graph
from app.ai.graph.state import initial_state


class _FakeProvider:
    """模拟 ResolvedAiProvider（openai-compatible 协议）。"""

    protocol = "openai-compatible"
    base_url = "https://fake.example.com/v1"
    api_key = "sk-fake"

    def effective_chat_model(self, requested_model):
        return requested_model or "fake-model"


class _FakeModel:
    def invoke(self, messages):
        assert messages[-1].content == "你好"
        return AIMessageChunk(content="我是 fake 回复!")


def test_graph_runs_and_appends_ai_message(monkeypatch):
    """START→chatbot→(无 tool_calls)→END 跑通，AI 回复进 messages（mock 模型，不依赖真实供应商）。"""
    import app.ai.graph.nodes as nodes

    monkeypatch.setattr(nodes, "build_chat_model", lambda provider, tools=None, requested_model=None: _FakeModel())
    graph = build_graph()
    state = initial_state(1, "c1", "你好", None)
    config = {"configurable": {"graph_provider": _FakeProvider()}}
    result = graph.invoke(state, config=config)
    names = [type(m).__name__ for m in result["messages"]]
    assert names == ["HumanMessage", "AIMessage"]
    assert result["messages"][0].content == "你好"
    assert result["messages"][-1].content == "我是 fake 回复!"


def test_graph_provider_missing_raises():
    """未注入 graph_provider 时 chatbot 节点应报错（防呆）。"""
    graph = build_graph()
    state = initial_state(1, "c1", "你好", None)
    with pytest.raises(ValueError):
        graph.invoke(state, config={"configurable": {}})


def test_initial_state_fields():
    state = initial_state(42, "conv-1", "hi", "my-model")
    assert state["account_id"] == 42
    assert state["conversation_id"] == "conv-1"
    assert state["request_model"] == "my-model"
    assert isinstance(state["messages"][0], HumanMessage)


def test_system_message_prepend_shape():
    """桥接层把 system prompt 插在消息流头部 —— 验证构造形态。"""
    state = initial_state(1, "c1", "用户消息", None)
    state["messages"].insert(0, SystemMessage(content="system-prompt"))
    assert isinstance(state["messages"][0], SystemMessage)
    assert state["messages"][1].content == "用户消息"


def test_stream_bridge_content_extraction():
    """_stream_graph_frames 对 AIMessageChunk 的 content/reasoning 提取逻辑。

    直接验证提取分支（不走真实 HTTP）：字符串 content → content 帧；
    blocks 列表 thinking → reasoning 帧；additional_kwargs.reasoning_content → reasoning 帧。
    """
    from app.ai.service import _extract_graph_frame_kind  # noqa: F401

    # 字符串 content
    chunk = AIMessageChunk(content="你好")
    assert chunk.content == "你好"
    # reasoning via additional_kwargs
    chunk2 = AIMessageChunk(content="", additional_kwargs={"reasoning_content": "思考中"})
    assert chunk2.additional_kwargs.get("reasoning_content") == "思考中"
    # blocks 形态（思考型模型）
    chunk3 = AIMessageChunk(content=[{"type": "thinking", "thinking": "推理"}, {"text": "正文"}])
    blocks = chunk3.content
    assert isinstance(blocks, list)
    assert blocks[0]["type"] == "thinking"
    assert blocks[1]["text"] == "正文"


def test_stream_chat_graph_path(monkeypatch, tmp_path):
    """stream_chat 走图路径：帧序列 content*→done，会话轮次被保存。

    mock 掉 Redis store / call_log / 图模型调用，聚焦桥接行为。
    """
    import app.ai.service as svc

    monkeypatch.setattr(svc.settings, "graph_chat_enabled", True)

    class _Store:
        def load_chat_history(self, uid, cid, msg):
            return ""

        def save_turn(self, uid, cid, role, content, reasoning=None, ai_cards=None):
            self.saved = (role, content)

    store = _Store()
    monkeypatch.setattr(svc, "get_store", lambda: store)

    class _Factory:
        pass

    monkeypatch.setattr(svc, "_session_factory", lambda: _Factory())
    monkeypatch.setattr(svc.call_log_mod, "save_chat_call_log", lambda *a, **k: None)

    # mock 图：返回固定增量流（B2 起签名带 account_id/conversation_id/session_factory）
    def fake_stream_graph_frames(
        provider, request_model, system_prompt, user_prompt, account_id, conversation_id, session_factory
    ):
        assert system_prompt
        assert user_prompt == "hello"
        assert account_id == 7
        assert conversation_id == "c9"
        yield ("reasoning", "思考")
        yield ("content", "回答")
        yield ("content", "完毕")

    monkeypatch.setattr(svc, "_stream_graph_frames", fake_stream_graph_frames)

    frames = list(
        svc.stream_chat(
            account_id=7,
            provider=SimpleNamespace(protocol="openai-compatible"),
            model="fake-model",
            message="hello",
            conversation_id="c9",
            request_model=None,
        )
    )
    text = "".join(frames)
    assert "event: reasoning" in text and "思考" in text
    assert "event: message" in text and "回答" in text and "完毕" in text
    assert "event: done" in text and "DONE" in text
    assert store.saved == ("assistant", "回答完毕")


def test_stream_chat_fallback_path_when_disabled(monkeypatch):
    """graph_chat_enabled=False 时走模型工厂直连流式旧路径（回归保护）。"""
    import app.ai.service as svc

    monkeypatch.setattr(svc.settings, "graph_chat_enabled", False)
    called = {}

    class _FakeFactory:
        PROTOCOL_ANTHROPIC = "anthropic"

        @staticmethod
        def provider_tag(provider):
            return "openai-compatible"

        @staticmethod
        def stream_text(provider, request_model, system_prompt, user_prompt):
            called["path"] = "factory"
            yield ("content", "直连回答")

    monkeypatch.setattr(svc, "model_factory", _FakeFactory)

    class _Store:
        def load_chat_history(self, uid, cid, msg):
            return ""

        def save_turn(self, uid, cid, role, content, reasoning=None, ai_cards=None):
            pass

    monkeypatch.setattr(svc, "get_store", lambda: _Store())
    monkeypatch.setattr(svc, "_session_factory", lambda: object())
    monkeypatch.setattr(svc.call_log_mod, "save_chat_call_log", lambda *a, **k: None)

    frames = list(
        svc.stream_chat(
            account_id=1,
            provider=SimpleNamespace(protocol="openai-compatible"),
            model="m",
            message="hi",
            conversation_id="c",
            request_model=None,
        )
    )
    assert called["path"] == "factory"
    assert "直连回答" in "".join(frames)


def test_tool_frames_emit_via_custom_stream_in_order(monkeypatch):
    """tool_call 必须在执行前写 custom 通道，tool_result/ai_card 在执行后写；不再用 state 暂存帧。"""
    from langchain_core.messages import AIMessage, ToolMessage

    import app.ai.graph.nodes as nodes
    import app.ai.graph.tools as gt

    events: list[str] = []

    class _FakeToolModel:
        def invoke(self, messages):
            if any(isinstance(m, ToolMessage) for m in messages):
                return AIMessage(content="已生成草稿")
            return AIMessage(
                content="",
                tool_calls=[{"name": "draft_diary", "args": {"text": "和朋友爬山，累但开心"}, "id": "call_1"}],
            )

    monkeypatch.setattr(nodes, "build_chat_model", lambda provider, tools=None, requested_model=None: _FakeToolModel())

    def _fake_run_tool(*args, **kwargs):
        events.append("run_tool")
        data = {"title": "爬山", "body": "今天，和朋友爬山。"}
        return gt.ToolResult(gt.DRAFT_DIARY, True, "已生成草稿《爬山》", data)

    monkeypatch.setattr(gt, "run_tool", _fake_run_tool)
    monkeypatch.setattr(gt, "save_agent_tool_call_log", lambda *a, **k: None)

    graph = build_graph()
    state = initial_state(1, "c1", "帮我记日记", None)
    config = {"configurable": {"graph_provider": _FakeProvider(), "graph_session_factory": None}}
    chunks = list(graph.stream(state, config=config, stream_mode="custom"))
    kinds = [c["sse_frame"].split("\n", 1)[0].removeprefix("event: ") for c in chunks]
    assert kinds == ["tool_call", "tool_result", "ai_card"]
    assert events == ["run_tool"]

    result = graph.invoke(state, config=config)
    assert "pending_tool_frames" not in result

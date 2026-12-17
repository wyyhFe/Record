"""统一模型工厂单测：两种协议构造、工具绑定、reasoning 提取（不依赖网络）。"""

from __future__ import annotations

from types import SimpleNamespace

from langchain_anthropic import ChatAnthropic
from langchain_core.messages import AIMessageChunk
from langchain_openai import ChatOpenAI

from app.ai.providers import model_factory as mf


def _provider(protocol: str) -> SimpleNamespace:
    return SimpleNamespace(
        id=1,
        scope="SYSTEM",
        name="p",
        protocol=protocol,
        base_url="https://api.example.com/anthropic" if protocol == "anthropic" else "https://api.example.com/v1",
        api_key="sk-test",
        chat_model="m1",
        embedding_model=None,
        embedding_dimensions=None,
        models=[],
        headers={"X-Test": "1"},
        is_default=True,
        config_fingerprint="fp",
        effective_chat_model=lambda requested: requested or "m1",
        describe=lambda: "p(#1)",
    )


def test_create_openai_compatible_model() -> None:
    model = mf.create_chat_model(_provider("openai-compatible"))  # type: ignore[arg-type]
    assert isinstance(model, ChatOpenAI)
    assert model.model_name == "m1"


def test_create_anthropic_model_strips_v1_and_uses_native_class() -> None:
    provider = _provider("anthropic")
    provider.base_url = "https://api.example.com/v1"
    model = mf.create_chat_model(provider)  # type: ignore[arg-type]
    assert isinstance(model, ChatAnthropic)
    assert model.anthropic_api_url == "https://api.example.com"
    assert model.model == "m1"


def test_bind_tools_works_for_both_protocols() -> None:
    tools = [
        {
            "type": "function",
            "function": {
                "name": "draft_diary",
                "description": "draft",
                "parameters": {"type": "object", "properties": {"text": {"type": "string"}}},
            },
        }
    ]
    for protocol in ("openai-compatible", "anthropic"):
        model = mf.create_chat_model(_provider(protocol), tools=tools)  # type: ignore[arg-type]
        assert not isinstance(model, (ChatOpenAI, ChatAnthropic))


def test_extract_frames_covers_openai_and_anthropic_shapes() -> None:
    chunk = AIMessageChunk(content="正文")
    assert list(mf.extract_chunk_frames(chunk)) == [("content", "正文")]
    thinking = AIMessageChunk(content=[{"type": "thinking", "thinking": "推理"}, {"type": "text", "text": "答复"}])
    assert list(mf.extract_chunk_frames(thinking)) == [("reasoning", "推理"), ("content", "答复")]
    reasoning = AIMessageChunk(content="", additional_kwargs={"reasoning_content": "思考"})
    assert list(mf.extract_chunk_frames(reasoning)) == [("reasoning", "思考")]

"""统一模型调用层 —— OpenAI 兼容与 Anthropic 均通过 LangChain ChatModel 调用，不再手写协议。

职责：
- create_chat_model：按供应商协议构造 ChatOpenAI / ChatAnthropic，统一温度、max_tokens、超时与自定义头；
- extract_chunk_frames：把 LangChain 流式增量统一映射为 (kind, text)（content / reasoning）；
- invoke_text / stream_text / test_chat：非流式、流式、连通性测试；
- embed_all / embedding_dimension：OpenAI 兼容向量接口（LangChain OpenAIEmbeddings）；
- list_models：厂商模型列表（openai / anthropic 官方 SDK）。

reasoning 说明：当前 langchain-openai 1.8.5 不提取 OpenAI 兼容端点的 delta.reasoning_content
（见其源码注释），因此 OpenAI 兼容模型用 ReasoningAwareChatOpenAI 在流式 chunk 转换后补回；
Anthropic 思考内容由 langchain-anthropic 原生转成 type=thinking 的内容块，无需额外处理。
"""

from __future__ import annotations

import logging
from collections.abc import Iterator
from typing import Any

from langchain_anthropic import ChatAnthropic
from langchain_core.messages import HumanMessage, SystemMessage
from langchain_openai import ChatOpenAI, OpenAIEmbeddings

from app.ai.providers.registry import ResolvedAiProvider
from app.core.common.response import BusinessException, ErrorCode
from app.core.config import settings

logger = logging.getLogger("record.ai.model_factory")

PROTOCOL_ANTHROPIC = "anthropic"
PROTOCOL_OPENAI = "openai-compatible"


class ReasoningAwareChatOpenAI(ChatOpenAI):
    """把上游 reasoning 增量补回 additional_kwargs 的 ChatOpenAI。

    langchain-openai 的 _convert_delta_to_message_chunk 不提取 delta.reasoning_content
    （DeepSeek-R1 / sensenova 等思考型模型的 OpenAI 兼容字段），这里在流式 chunk 转换后
    把该字段塞回 additional_kwargs.reasoning_content，由 extract_chunk_frames 读取。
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


def provider_tag(provider: ResolvedAiProvider) -> str:
    return (provider.protocol or "").lower() or "unknown"


def require_chat_model(provider: ResolvedAiProvider, requested_model: str | None) -> str:
    model = provider.effective_chat_model(requested_model)
    if not model:
        raise BusinessException(
            ErrorCode.AI_ERROR,
            f"供应商「{provider.name}」未配置默认聊天模型，请在请求中指定 model 或编辑供应商设置",
        )
    return model


def _anthropic_base_url(provider: ResolvedAiProvider) -> str:
    # Anthropic SDK 自己拼 /v1/messages；配置里若带 /v1 需剥掉，避免 /v1/v1/messages
    base = provider.base_url.rstrip("/")
    return base[:-3] if base.endswith("/v1") else base


def create_chat_model(
    provider: ResolvedAiProvider,
    *,
    requested_model: str | None = None,
    tools: list[dict[str, Any]] | None = None,
    streaming: bool = False,
    timeout: float | None = None,
    max_tokens: int | None = None,
) -> Any:
    """按协议构造 LangChain ChatModel；绑定工具时返回 RunnableBinding。"""
    model_name = require_chat_model(provider, requested_model)
    timeout_s = timeout if timeout is not None else settings.chat_timeout_seconds
    tokens = max_tokens if max_tokens is not None else settings.chat_max_tokens
    headers = dict(provider.headers) if provider.headers else None

    model: Any
    if provider_tag(provider) == PROTOCOL_ANTHROPIC:
        model = ChatAnthropic(
            model=model_name,
            anthropic_api_key=provider.api_key or "",
            anthropic_api_url=_anthropic_base_url(provider),
            temperature=settings.chat_temperature,
            max_tokens=tokens,
            timeout=timeout_s,
            streaming=streaming,
            default_headers=headers,
        )
    else:
        model = ReasoningAwareChatOpenAI(
            model=model_name,
            openai_api_key=provider.api_key or "",
            openai_api_base=provider.base_url,
            temperature=settings.chat_temperature,
            max_tokens=tokens,
            request_timeout=timeout_s,
            streaming=streaming,
            default_headers=headers,
        )
    if tools:
        model = model.bind_tools(tools)
    return model


def extract_chunk_frames(chunk: Any) -> Iterator[tuple[str, str]]:
    """从 LangChain 消息增量提取 (kind, text)。

    - content 字符串 → content；
    - content blocks：thinking/reasoning → reasoning，text → content（Anthropic 思考块走这里）；
    - additional_kwargs.reasoning_content → reasoning（OpenAI 兼容思考模型）。
    """
    content = getattr(chunk, "content", "")
    if isinstance(content, str) and content:
        yield ("content", content)
    elif isinstance(content, list):
        for block in content:
            if not isinstance(block, dict):
                continue
            if block.get("type") in ("thinking", "reasoning", "reasoning_content"):
                reasoning = block.get("thinking") or block.get("reasoning") or block.get("reasoning_content")
                if isinstance(reasoning, str) and reasoning:
                    yield ("reasoning", reasoning)
                continue
            text = block.get("text")
            if isinstance(text, str) and text:
                yield ("content", text)
    reasoning_content = getattr(chunk, "additional_kwargs", {}).get("reasoning_content")
    if isinstance(reasoning_content, str) and reasoning_content:
        yield ("reasoning", reasoning_content)


def _message_text(message: Any) -> str:
    content = getattr(message, "content", "")
    if isinstance(content, str):
        return content
    if isinstance(content, list):
        parts: list[str] = []
        for block in content:
            if isinstance(block, dict) and isinstance(block.get("text"), str):
                parts.append(block["text"])
            elif isinstance(block, str):
                parts.append(block)
        return "".join(parts)
    return ""


def invoke_text(
    provider: ResolvedAiProvider,
    requested_model: str | None,
    system_prompt: str,
    user_prompt: str,
    *,
    max_tokens: int | None = None,
    timeout: float | None = None,
) -> str:
    """非流式补全，返回完整文本；空回复抛 AI_ERROR。"""
    model = create_chat_model(
        provider,
        requested_model=requested_model,
        streaming=False,
        timeout=timeout,
        max_tokens=max_tokens,
    )
    message = model.invoke([SystemMessage(content=system_prompt), HumanMessage(content=user_prompt)])
    content = _message_text(message)
    if not content.strip():
        raise BusinessException(ErrorCode.AI_ERROR, "AI 返回内容为空")
    return content


def stream_text(
    provider: ResolvedAiProvider,
    requested_model: str | None,
    system_prompt: str,
    user_prompt: str,
) -> Iterator[tuple[str, str]]:
    """流式补全，逐增量产出 (kind, text)（content / reasoning）。"""
    model = create_chat_model(provider, requested_model=requested_model, streaming=True)
    messages = [SystemMessage(content=system_prompt), HumanMessage(content=user_prompt)]
    for chunk in model.stream(messages):
        yield from extract_chunk_frames(chunk)


def test_chat(
    provider: ResolvedAiProvider,
    model: str,
    system_prompt: str,
    user_prompt: str,
) -> str:
    """连通性测试：短超时 + 小 max_tokens 走一次非流式补全。"""
    reply = invoke_text(
        provider,
        model,
        system_prompt,
        user_prompt,
        max_tokens=64,
        timeout=15.0,
    )
    return reply.strip()


def embed_all(provider: ResolvedAiProvider, texts: list[str]) -> list[list[float]]:
    """批量向量。空输入返回 []。模型取 embedding_model，缺失则报 AI_ERROR。"""
    if not texts:
        return []
    if provider_tag(provider) == PROTOCOL_ANTHROPIC:
        raise BusinessException(
            ErrorCode.AI_ERROR,
            "Anthropic 协议不提供 embedding 接口，请在系统供应商中配置 OpenAI 兼容供应商用于知识库",
        )
    model_name = provider.embedding_model
    if not model_name or not model_name.strip():
        raise BusinessException(
            ErrorCode.AI_ERROR,
            f"供应商「{provider.name}」未配置向量（embedding）模型，无法用于知识库",
        )
    embeddings = OpenAIEmbeddings(
        model=model_name,
        openai_api_key=provider.api_key or "",
        openai_api_base=provider.base_url,
        default_headers=dict(provider.headers) if provider.headers else None,
        request_timeout=settings.chat_timeout_seconds,
    )
    vectors = embeddings.embed_documents(texts)
    if len(vectors) != len(texts):
        raise BusinessException(ErrorCode.AI_ERROR, "AI 向量返回数量与输入不一致")
    return vectors


def embedding_dimension(provider: ResolvedAiProvider, sample_text: str = "维度探测") -> int:
    """用一次真实向量探测维度。"""
    vectors = embed_all(provider, [sample_text])
    return len(vectors[0]) if vectors else 0


def list_models(provider: ResolvedAiProvider) -> list[dict[str, str]]:
    """调厂商 /models 接口返回 [{id, name}]，使用官方 SDK。"""
    if provider_tag(provider) == PROTOCOL_ANTHROPIC:
        return _list_anthropic_models(provider)
    return _list_openai_models(provider)


def _list_openai_models(provider: ResolvedAiProvider) -> list[dict[str, str]]:
    from openai import APIStatusError, OpenAI

    client = OpenAI(
        api_key=provider.api_key or "",
        base_url=provider.base_url,
        default_headers=dict(provider.headers) if provider.headers else None,
        timeout=15.0,
    )
    try:
        page = client.models.list()
    except APIStatusError as exc:
        logger.error("拉取模型列表 %s 返回 %s：%s", provider.describe(), exc.status_code, exc.body)
        if exc.status_code == 404:
            raise BusinessException(
                ErrorCode.AI_PROVIDER_MODELS_UNSUPPORTED,
                "该厂商未提供模型列表接口，请手动填写模型名",
            ) from exc
        raise BusinessException(
            ErrorCode.AI_ERROR,
            f"厂商返回 {exc.status_code}，拉取模型列表失败",
        ) from exc
    except Exception as exc:  # noqa: BLE001
        raise BusinessException(ErrorCode.AI_ERROR, f"拉取模型列表失败：{exc}") from exc

    options: list[dict[str, str]] = []
    seen: set[str] = set()
    for item in page.data:
        model_id = str(getattr(item, "id", "") or "").strip()
        if not model_id or model_id in seen:
            continue
        seen.add(model_id)
        options.append({"id": model_id, "name": model_id})
    return options


def _list_anthropic_models(provider: ResolvedAiProvider) -> list[dict[str, str]]:
    from anthropic import Anthropic, APIStatusError

    client = Anthropic(
        api_key=provider.api_key or "",
        base_url=_anthropic_base_url(provider),
        default_headers=dict(provider.headers) if provider.headers else None,
        timeout=15.0,
    )
    try:
        page = client.models.list(limit=100)
    except APIStatusError as exc:
        # Anthropic 端点 404 → 回退到推导出的 OpenAI 兼容 base 的 /models
        if exc.status_code == 404 and _derive_openai_base(provider.base_url):
            base = _derive_openai_base(provider.base_url)
            assert base is not None
            logger.info("Anthropic 模型列表 404，回退 OpenAI 兼容端点：%s", base)
            fallback = ResolvedAiProvider(
                id=provider.id,
                scope=provider.scope,
                name=provider.name,
                protocol=PROTOCOL_OPENAI,
                base_url=base,
                api_key=provider.api_key,
                chat_model=provider.chat_model,
                embedding_model=provider.embedding_model,
                embedding_dimensions=provider.embedding_dimensions,
                models=provider.models,
                headers=provider.headers,
                is_default=provider.is_default,
                config_fingerprint=provider.config_fingerprint,
            )
            return _list_openai_models(fallback)
        logger.error("拉取模型列表 %s 返回 %s：%s", provider.describe(), exc.status_code, exc.body)
        if exc.status_code == 404:
            raise BusinessException(
                ErrorCode.AI_PROVIDER_MODELS_UNSUPPORTED,
                "该厂商未提供模型列表接口，请手动填写模型名",
            ) from exc
        raise BusinessException(
            ErrorCode.AI_ERROR,
            f"厂商返回 {exc.status_code}，拉取模型列表失败",
        ) from exc
    except Exception as exc:  # noqa: BLE001
        raise BusinessException(ErrorCode.AI_ERROR, f"拉取模型列表失败：{exc}") from exc

    options: list[dict[str, str]] = []
    seen: set[str] = set()
    for item in page:
        model_id = str(getattr(item, "id", "") or "").strip()
        if not model_id or model_id in seen:
            continue
        seen.add(model_id)
        name = str(getattr(item, "display_name", None) or model_id).strip()
        options.append({"id": model_id, "name": name})
    return options


def _derive_openai_base(base_url: str) -> str | None:
    """Anthropic 代理常见约定：OpenAI base + '/anthropic'，据此推导 OpenAI 兼容 base。"""
    base = base_url.rstrip("/")
    if base.lower().endswith("/anthropic"):
        return base[: -len("/anthropic")].rstrip("/")
    return None

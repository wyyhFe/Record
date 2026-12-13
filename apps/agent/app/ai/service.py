"""AI 域服务编排 —— 对齐 Java AiServiceImpl（chat/rewrite SSE + 会话 CRUD）。

关键设计：
- 供应商/模型解析在进入 SSE 之前完成（resolve_for_request 返回 (provider, model)），
  未绑定时抛 BusinessException → 全局 handler 转 JSON 错误信封，保证前端拿到明确 JSON 而不是半截 SSE。
- SSE 生成器是同步函数：Starlette 用线程池迭代，与 Java 的阻塞模型一致。
- provider / model / conversation_id 显式传参（不往 pydantic 请求对象上挂属性）。
"""

from __future__ import annotations

import json
import logging
import time
from collections.abc import Iterator
from typing import Any

from app.ai import call_log as call_log_mod
from app.ai import prompts_loader
from app.ai.conversation_store import get_store
from app.ai.gateway import AiGateway, get_gateway
from app.ai.provider_registry import AiProviderRegistry, ResolvedAiProvider
from app.common.response import BusinessException, ErrorCode
from app.config import settings

logger = logging.getLogger("record.ai.service")

ROLE_USER = "user"
ROLE_ASSISTANT = "assistant"


def format_sse(event: str, data: str) -> str:
    """Spring ServerSentEvent 序列化等价：data 每行一个 data: 前缀，块尾空行。"""
    data_part = "\n".join(f"data: {line}" for line in data.split("\n"))
    return f"event: {event}\n{data_part}\n\n"


def _describe_stream_error(error: Exception) -> str:
    message = str(error) if str(error).strip() else "未知错误"
    if len(message) > 200:
        message = message[:200] + "..."
    return f"AI 服务异常：{message}"


def resolve_for_request(
    registry: AiProviderRegistry,
    gateway: AiGateway,
    account_id: int,
    provider_id: int | None,
    model: str | None,
) -> tuple[ResolvedAiProvider, str]:
    """在进入 SSE 前解析 provider+model；未绑定/未配置时抛 JSON 错误。"""
    provider = registry.resolve_chat_provider(account_id, provider_id)
    resolved_model = gateway.require_chat_model(provider, model)
    return provider, resolved_model


def stream_chat(
    account_id: int,
    provider: ResolvedAiProvider,
    model: str,
    message: str,
    conversation_id: str,
    request_model: str | None,
) -> Iterator[str]:
    """聊天 SSE 生成器。对齐 Java streamChat：先存用户轮，流式吐 message，收尾 done/error。

    Batch 1 起：settings.graph_chat_enabled=True 时走 LangGraph 图路径（行为对齐旧直连：
    同样的 message/reasoning/error/done 帧序列）；False 时保留 gateway 直连旧路径。
    """
    store = get_store()
    session_factory = _session_factory()

    start = time.monotonic()
    # provider_tag：图路径不依赖 gateway，直接按协议推导（与 gateway.provider_tag 语义一致）
    provider_tag = (provider.protocol or "").lower() or "unknown"
    history_text = store.load_chat_history(account_id, conversation_id, message)

    store.save_turn(account_id, conversation_id, ROLE_USER, message)

    reply_parts: list[str] = []
    reasoning_parts: list[str] = []
    ai_card_payloads: list[dict[str, Any]] = []
    try:
        prompt = _build_chat_prompt(message, history_text)
        if settings.graph_chat_enabled and (provider.protocol or "").lower() != "anthropic":
            frames = _stream_graph_frames(
                provider,
                request_model,
                prompts_loader.get_chat_system_prompt(),
                prompt,
                account_id=account_id,
                conversation_id=conversation_id,
                session_factory=session_factory,
            )
        else:
            frames = get_gateway().chat_stream(provider, request_model, prompts_loader.get_chat_system_prompt(), prompt)
        for kind, text in frames:
            if kind == "content":
                reply_parts.append(text)
                yield format_sse("message", text)
            elif kind in ("tool_call", "tool_result"):
                # 工具执行过程帧（契约 6.1.1）：原样下发，不计入回复内容
                yield format_sse(kind, text)
            elif kind == "ai_card":
                # 解析型工具的结构化确认卡载荷（契约 6.1.2 两段式）：原样下发，
                # 同时随 assistant 轮持久化（刷新后前端回显卡片入口条）
                yield format_sse(kind, text)
                try:
                    card = json.loads(text)
                    if isinstance(card, dict) and card.get("kind") == "diary":
                        ai_card_payloads.append(card)
                except json.JSONDecodeError:
                    logger.warning("ai_card 帧载荷非法，跳过持久化: %s", text[:200])
            else:
                # 思考型模型的 reasoning 增量：单独事件下发，前端可展示"思考中"过程
                reasoning_parts.append(text)
                yield format_sse("reasoning", text)
    except Exception as exc:  # noqa: BLE001 - 上游异常显式下发 error 事件
        call_log_mod.save_chat_call_log(
            session_factory,
            user_id=account_id,
            provider_tag=provider_tag,
            model=model,
            conversation_id=conversation_id,
            success=False,
            duration_ms=_elapsed_ms(start),
            error_message=str(exc),
        )
        yield format_sse("error", _describe_stream_error(exc))
        return

    reply = "".join(reply_parts).strip()
    if not reply:
        call_log_mod.save_chat_call_log(
            session_factory,
            user_id=account_id,
            provider_tag=provider_tag,
            model=model,
            conversation_id=conversation_id,
            success=False,
            duration_ms=_elapsed_ms(start),
            error_message="AI 返回内容为空",
        )
        # 思考型模型推理耗光配额时正文为空：给出更明确的提示
        yield format_sse("error", "模型思考过程过长，未生成正文内容，请重试或换个问法")
        return

    store.save_turn(
        account_id,
        conversation_id,
        ROLE_ASSISTANT,
        reply,
        reasoning="".join(reasoning_parts).strip(),
        ai_cards=ai_card_payloads or None,
    )
    call_log_mod.save_chat_call_log(
        session_factory,
        user_id=account_id,
        provider_tag=provider_tag,
        model=model,
        conversation_id=conversation_id,
        success=True,
        duration_ms=_elapsed_ms(start),
        error_message=None,
    )
    yield format_sse("done", "DONE")


def stream_rewrite(
    account_id: int,
    provider: ResolvedAiProvider,
    model: str,
    text: str,
    mode: str,
    request_model: str | None,
) -> Iterator[str]:
    """润写 SSE 生成器（不写会话，只写调用日志）。"""
    gateway = get_gateway()
    session_factory = _session_factory()

    start = time.monotonic()
    provider_tag = gateway.provider_tag(provider)
    normalized_mode = prompts_loader.normalize_rewrite_mode(mode)

    reply_parts: list[str] = []
    try:
        prompt = prompts_loader.build_rewrite_prompt(text.strip(), normalized_mode)
        system_prompt = prompts_loader.get_rewrite_system_prompt()
        for kind, text in gateway.chat_stream(provider, request_model, system_prompt, prompt):
            if kind == "content":
                reply_parts.append(text)
                yield format_sse("message", text)
            else:
                yield format_sse("reasoning", text)
    except Exception as exc:  # noqa: BLE001
        call_log_mod.save_rewrite_call_log(
            session_factory,
            user_id=account_id,
            provider_tag=provider_tag,
            model=model,
            success=False,
            duration_ms=_elapsed_ms(start),
            error_message=str(exc),
        )
        yield format_sse("error", _describe_stream_error(exc))
        return

    reply = "".join(reply_parts).strip()
    if not reply:
        call_log_mod.save_rewrite_call_log(
            session_factory,
            user_id=account_id,
            provider_tag=provider_tag,
            model=model,
            success=False,
            duration_ms=_elapsed_ms(start),
            error_message="AI 返回内容为空",
        )
        yield format_sse("error", "AI 返回内容为空，请稍后重试")
        return

    call_log_mod.save_rewrite_call_log(
        session_factory,
        user_id=account_id,
        provider_tag=provider_tag,
        model=model,
        success=True,
        duration_ms=_elapsed_ms(start),
        error_message=None,
    )
    yield format_sse("done", "DONE")


def _build_chat_prompt(message: str, history_text: str) -> str:
    if not history_text.strip():
        return message
    return f"以下是最近的会话上下文，请参考这些内容继续回答。\n{history_text}\n\n当前用户消息：\n{message}"


# ── LangGraph 图执行桥接（Batch 1）──
def _extract_graph_frame_kind(chunk: Any) -> Iterator[tuple[str, str]]:
    """从 AIMessageChunk 提取 (kind, text) 增量。

    - content 字符串 → content 帧；
    - content blocks（思考型模型）type=thinking/reasoning → reasoning 帧，text 块 → content 帧；
    - additional_kwargs.reasoning_content → reasoning 帧（OpenAI 兼容思考模型常见字段）。
    """
    content = chunk.content
    if isinstance(content, str) and content:
        yield ("content", content)
    elif isinstance(content, list):
        for block in content:
            if not isinstance(block, dict):
                continue
            if block.get("type") in ("thinking", "reasoning") and isinstance(block.get("thinking"), str):
                yield ("reasoning", block["thinking"])
            elif isinstance(block.get("text"), str) and block["text"]:
                yield ("content", block["text"])
    reasoning = getattr(chunk, "additional_kwargs", {}).get("reasoning_content")
    if isinstance(reasoning, str) and reasoning:
        yield ("reasoning", reasoning)


def _stream_graph_frames(
    provider: ResolvedAiProvider,
    request_model: str | None,
    system_prompt: str,
    user_prompt: str,
    account_id: int,
    conversation_id: str,
    session_factory: Any,
) -> Iterator[tuple[str, str]]:
    """跑 LangGraph 聊天图，把增量桥接成 (kind, text) 二元组流。

    - kind="content"/"reasoning"/"tool_call"/"tool_result"，与 gateway.chat_stream
      及契约 6.1.1 的帧序列一致；stream_chat 的帧下发/空回复兜底/call_log 复用不变。
    - provider 经 configurable.graph_provider 注入节点（模型对象不能烧进编译单例）；
      session_factory 经 configurable.graph_session_factory 注入 tool 节点写 AGENT_TOOL 日志。
    - system prompt 作为 SystemMessage 放进消息流头部；历史上下文拼在 user_prompt 里
      （与旧路径 _build_chat_prompt 的产物相同，保证多轮行为一致）。
    - 双流模式（messages + updates）：messages 通道吐 AIMessageChunk 增量，
      updates 通道在 tool 节点后吐 state 差量，从中取 pending_tool_frames 透传
      （tool 帧按契约已单行组装，tool_call 在 tool_result 前，顺序保真）。
    """
    from langchain_core.messages import AIMessageChunk, SystemMessage
    from langchain_core.runnables import RunnableConfig

    from app.ai.graph.builder import get_graph
    from app.ai.graph.state import initial_state

    state = initial_state(
        account_id=account_id,
        conversation_id=conversation_id,
        user_message=user_prompt,
        request_model=request_model,
    )
    state["messages"].insert(0, SystemMessage(content=system_prompt))
    config: RunnableConfig = {
        "configurable": {
            "graph_provider": provider,
            "graph_request_model": request_model,
            "graph_session_factory": session_factory,
        }
    }
    for mode, payload in get_graph().stream(state, config=config, stream_mode=["messages", "updates"]):
        if mode == "messages" and isinstance(payload[0], AIMessageChunk):
            yield from _extract_graph_frame_kind(payload[0])
        elif mode == "updates" and isinstance(payload, dict):
            for node_output in payload.values():
                for frame in node_output.get("pending_tool_frames") or []:
                    yield _parse_tool_frame(frame)


def _parse_tool_frame(frame: str) -> tuple[str, str]:
    """把图侧组装好的 SSE 帧还原为 (kind, data_text)，复用 stream_chat 统一 format_sse 下发。

    data 可能是多行（content 帧的多行 markdown 正文），需收集全部 data: 行再按行还原，
    不能逐行覆盖（否则只剩最后一行）。
    """
    event = "tool_call"
    data_lines: list[str] = []
    for line in frame.split("\n"):
        if line.startswith("event: "):
            event = line[len("event: ") :].strip()
        elif line.startswith("data: "):
            data_lines.append(line[len("data: ") :])
    return event, "\n".join(data_lines)


# ── AI 推荐标签 ──
def suggest_tags(
    account_id: int,
    provider: ResolvedAiProvider,
    model: str,
    module_type: int,
    existing_tags: list[str],
    context: str | None,
    request_model: str | None,
) -> list[str]:
    """按模块（1=日记）生成推荐标签，排除用户已有标签。非流式，返回标签名列表。"""
    gateway = get_gateway()
    session_factory = _session_factory()
    start = time.monotonic()
    provider_tag = gateway.provider_tag(provider)

    system_prompt = prompts_loader.get_tag_suggest_system_prompt()
    user_prompt = prompts_loader.build_tag_suggest_prompt(
        module_type, settings.tag_suggest_count, existing_tags, context
    )

    success = True
    error_message: str | None = None
    tags: list[str] = []
    try:
        reply = gateway.chat_text(provider, request_model, system_prompt, user_prompt)
        tags = _parse_tag_list(reply, existing_tags)
    except Exception as exc:  # noqa: BLE001
        success = False
        error_message = str(exc) if str(exc).strip() else "未知错误"
        raise
    finally:
        call_log_mod.save_tag_suggest_call_log(
            session_factory,
            user_id=account_id,
            provider_tag=provider_tag,
            model=model,
            success=success,
            duration_ms=_elapsed_ms(start),
            error_message=error_message,
        )
    return tags


def _parse_tag_list(reply: str, existing_tags: list[str]) -> list[str]:
    """从 AI 回复中解析标签名列表。容忍 Markdown 代码块/前后缀，只取 JSON 数组。"""
    import json

    text = reply.strip()
    # 去掉可能的 ```json ... ``` 包裹
    if text.startswith("```"):
        text = text.strip("`")
        if text.lower().startswith("json"):
            text = text[4:]
        text = text.strip()
    # 取第一个 [ 到最后一个 ] 之间的内容
    begin = text.find("[")
    end = text.rfind("]")
    if begin >= 0 and end > begin:
        text = text[begin : end + 1]
    try:
        data = json.loads(text)
    except (json.JSONDecodeError, ValueError) as exc:
        raise BusinessException(ErrorCode.AI_ERROR, "AI 返回的标签格式无法解析，请重试") from exc

    existing = {t.strip() for t in existing_tags if t.strip()}
    result: list[str] = []
    if isinstance(data, list):
        for item in data:
            if not isinstance(item, str):
                continue
            name = item.strip()
            if not name or name in existing or name in result:
                continue
            # 限制单个标签长度，避免异常长串
            if len(name) > 12:
                name = name[:12]
            result.append(name)
    return result


def _elapsed_ms(start: float) -> int:
    return int((time.monotonic() - start) * 1000)


# ── 会话 CRUD（对齐 Java listConversations/createConversation/...）──
def list_conversations(account_id: int) -> list[dict[str, Any]]:
    return get_store().list_conversations(account_id)


def create_conversation(account_id: int, title: str | None) -> dict[str, Any]:
    return get_store().create_conversation(account_id, title)


def list_conversation_messages(account_id: int, conversation_id: str) -> list[dict[str, Any]]:
    return get_store().list_messages(account_id, conversation_id)


def delete_conversation(account_id: int, conversation_id: str) -> bool:
    store = get_store()
    summary = store.get_conversation(account_id, conversation_id)
    if summary is None:
        raise BusinessException(ErrorCode.NOT_FOUND, "会话不存在")
    store.delete_conversation(account_id, conversation_id)
    return True


def rename_conversation(account_id: int, conversation_id: str, title: str) -> dict[str, Any]:
    summary = get_store().rename_conversation(account_id, conversation_id, title)
    if summary is None:
        raise BusinessException(ErrorCode.NOT_FOUND, "会话不存在")
    return summary


_session_factory_ref: Any = None


def set_session_factory(factory: Any) -> None:
    global _session_factory_ref
    _session_factory_ref = factory


def _session_factory() -> Any:
    if _session_factory_ref is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "数据库会话工厂未初始化")
    return _session_factory_ref
